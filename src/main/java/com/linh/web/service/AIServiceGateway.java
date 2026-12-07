package com.linh.web.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AIServiceGateway {

    private static final String DEFAULT_MODEL = "gemini-3.5-flash";
    private static final String GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(25);

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String explicitApiKey;
    private final String explicitModel;

    public AIServiceGateway() {
        this(HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build(), new ObjectMapper(), null, null);
    }

    public AIServiceGateway(HttpClient httpClient, ObjectMapper objectMapper, String apiKey, String model) {
        this.httpClient = httpClient != null ? httpClient
                : HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
        this.explicitApiKey = apiKey;
        this.explicitModel = model;
    }

    public String generateJsonContent(String systemInstruction,
            List<GeminiContent> contents,
            double temperature) throws AIServiceException {
        String apiKey = resolveApiKey();
        String model = resolveModel();

        // Khóa dạng "AQ." do AI Studio cấp là khóa Gemini bình thường:
        // luôn gọi endpoint generativelanguage và gửi khóa trong header, không đưa lên
        // URL.
        String endpoint = GEMINI_BASE_URL
                + URLEncoder.encode(model, StandardCharsets.UTF_8)
                + ":generateContent";

        Map<String, Object> payload = new LinkedHashMap<>();
        if (systemInstruction != null && !systemInstruction.isBlank()) {
            payload.put("systemInstruction", Map.of(
                    "parts", List.of(Map.of("text", systemInstruction))));
        }

        List<Map<String, Object>> serializedContents = new ArrayList<>();
        if (contents != null) {
            for (GeminiContent content : contents) {
                if (content != null && content.text() != null && !content.text().isBlank()) {
                    serializedContents.add(Map.of(
                            "role", normalizeRole(content.role()),
                            "parts", List.of(Map.of("text", content.text()))));
                }
            }
        }
        payload.put("contents", serializedContents);
        payload.put("generationConfig", Map.of(
                "temperature", temperature,
                "responseMimeType", "application/json"));

        try {
            String requestBody = objectMapper.writeValueAsString(payload);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(REQUEST_TIMEOUT)
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                System.err.println("[AIServiceGateway] Gemini API error. model=" + model
                        + ", endpoint=" + endpoint
                        + ", status=" + response.statusCode()
                        + ", body=" + response.body());
                throw new AIServiceException("Gemini API returned HTTP status " + response.statusCode());
            }

            return extractCandidateText(response.body());
        } catch (AIServiceException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("[AIServiceGateway] Gemini API call interrupted: " + e.getMessage());
            e.printStackTrace(System.err);
            throw new AIServiceException("Gemini API call interrupted", e);
        } catch (IOException e) {
            System.err
                    .println("[AIServiceGateway] IOException calling Gemini API (" + endpoint + "): " + e.getMessage());
            e.printStackTrace(System.err);
            throw new AIServiceException("Failed to call Gemini API", e);
        }
    }

    /** Gemini chỉ nhận role "user" hoặc "model". */
    private String normalizeRole(String role) {
        if (role == null || role.isBlank()) {
            return "user";
        }
        String r = role.trim().toLowerCase();
        return (r.equals("model") || r.equals("assistant") || r.equals("bot")) ? "model" : "user";
    }

    private String extractCandidateText(String responseBody) throws AIServiceException {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode parts = root.path("candidates")
                    .path(0)
                    .path("content")
                    .path("parts");

            StringBuilder combined = new StringBuilder();
            if (parts.isArray()) {
                for (JsonNode part : parts) {
                    if (part.path("thought").asBoolean(false)) {
                        continue;
                    }
                    String partText = part.path("text").asText("");
                    if (!partText.isBlank()) {
                        combined.append(partText);
                    }
                }
                if (combined.isEmpty()) {
                    for (JsonNode part : parts) {
                        String partText = part.path("text").asText("");
                        if (!partText.isBlank()) {
                            combined.append(partText);
                        }
                    }
                }
            }

            if (combined.isEmpty()) {
                System.err.println(
                        "[AIServiceGateway] Gemini API returned empty candidate text. rawBody=" + responseBody);
                throw new AIServiceException("Gemini API returned empty content");
            }
            return stripMarkdownJsonFence(combined.toString());
        } catch (AIServiceException e) {
            throw e;
        } catch (Exception e) {
            System.err.println("[AIServiceGateway] Failed to parse Gemini API response: " + e.getMessage()
                    + ", rawBody=" + responseBody);
            e.printStackTrace(System.err);
            throw new AIServiceException("Failed to parse Gemini API response", e);
        }
    }

    static String stripMarkdownJsonFence(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        int fenceStart = trimmed.indexOf("```");
        if (fenceStart >= 0) {
            int afterFirstNewline = trimmed.indexOf('\n', fenceStart);
            int fenceEnd = trimmed.lastIndexOf("```");
            if (afterFirstNewline >= 0 && fenceEnd > afterFirstNewline) {
                trimmed = trimmed.substring(afterFirstNewline + 1, fenceEnd).trim();
            } else if (afterFirstNewline >= 0) {
                trimmed = trimmed.substring(afterFirstNewline + 1).trim();
            } else {
                trimmed = trimmed.replace("```json", "").replace("```", "").trim();
            }
        }
        if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) {
            int firstBrace = trimmed.indexOf('{');
            int lastBrace = trimmed.lastIndexOf('}');
            if (firstBrace >= 0 && lastBrace > firstBrace) {
                trimmed = trimmed.substring(firstBrace, lastBrace + 1).trim();
            }
        }
        return trimmed;
    }

    private String resolveApiKey() throws AIServiceException {
        String value = explicitApiKey != null && !explicitApiKey.isBlank()
                ? explicitApiKey.trim()
                : getConfig("GEMINI_API_KEY");
        if (value == null || value.isBlank()) {
            System.err.println(
                    "[AIServiceGateway] Missing GEMINI_API_KEY (env var, -DGEMINI_API_KEY, or application.properties on the classpath).");
            throw new AIServiceException("Missing GEMINI_API_KEY configuration");
        }
        return value;
    }

    private String resolveModel() {
        String value = explicitModel != null && !explicitModel.isBlank()
                ? explicitModel.trim()
                : getConfig("GEMINI_MODEL");
        if (value == null || value.isBlank()) {
            return DEFAULT_MODEL;
        }
        // Chấp nhận cả dạng "models/gemini-..." lấy từ danh sách model.
        return value.startsWith("models/") ? value.substring("models/".length()) : value;
    }

    /**
     * Thứ tự đọc cấu hình: biến môi trường -> System property (-DKEY=...) ->
     * file classpath "application.properties" (src/main/resources, đã được gitignore).
     */
    protected String getConfig(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) {
            value = System.getProperty(key);
        }
        if (value == null || value.isBlank()) {
            value = fileProperties().getProperty(key);
        }
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static java.util.Properties fileProperties() {
        java.util.Properties props = new java.util.Properties();
        try (java.io.InputStream in = AIServiceGateway.class.getClassLoader()
                .getResourceAsStream("application.properties")) {
            if (in != null) {
                props.load(new java.io.InputStreamReader(in, StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            System.err.println("[AIServiceGateway] Cannot read application.properties: " + e.getMessage());
        }
        return props;
    }

    public record GeminiContent(String role, String text) {
    }

    public static class AIServiceException extends Exception {
        public AIServiceException(String message) {
            super(message);
        }

        public AIServiceException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}