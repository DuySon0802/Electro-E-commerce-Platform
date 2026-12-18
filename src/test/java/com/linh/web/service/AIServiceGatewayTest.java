package com.linh.web.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.linh.web.service.AIServiceGateway.AIServiceException;
import com.linh.web.service.AIServiceGateway.GeminiContent;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Flow;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AIServiceGatewayTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void stripMarkdownJsonFenceShouldHandleFencesAndSurroundingText() {
        String fenced = """
                Đây là kết quả JSON:
                ```json
                {
                  "inScope": true,
                  "keywords": ["laptop"]
                }
                ```
                """;

        String stripped = AIServiceGateway.stripMarkdownJsonFence(fenced);
        assertEquals("{\n  \"inScope\": true,\n  \"keywords\": [\"laptop\"]\n}", stripped);
    }

    @Test
    @SuppressWarnings("unchecked")
    void generateJsonContentShouldUseGenerativeLanguageEndpointForStandardKeys() throws Exception {
        HttpClient httpClient = mock(HttpClient.class);
        HttpResponse<String> httpResponse = mock(HttpResponse.class);

        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn("""
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {"thought": true, "text": "suy nghĩ nội bộ"},
                          {"text": "```json\\n{\\"inScope\\": true}\\n```"}
                        ]
                      }
                    }
                  ]
                }
                """);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(httpResponse);

        AIServiceGateway gateway = new AIServiceGateway(httpClient, objectMapper, "AIza-standard-key", "gemini-2.5-flash");
        String result = gateway.generateJsonContent(
                "sys",
                List.of(
                        new GeminiContent("user", "hi"),
                        new GeminiContent("model", "hello")
                ),
                0.1
        );

        assertEquals("{\"inScope\": true}", result);

        ArgumentCaptor<HttpRequest> requestCaptor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient).send(requestCaptor.capture(), any(HttpResponse.BodyHandler.class));
        HttpRequest sentRequest = requestCaptor.getValue();

        assertEquals("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent",
                sentRequest.uri().toString());
        assertEquals("AIza-standard-key", sentRequest.headers().firstValue("x-goog-api-key").orElse(null));

        JsonNode bodyJson = objectMapper.readTree(readRequestBody(sentRequest));
        assertEquals("user", bodyJson.path("contents").get(0).path("role").asText());
        assertEquals("model", bodyJson.path("contents").get(1).path("role").asText());
    }

    @Test
    @SuppressWarnings("unchecked")
    void generateJsonContentShouldUseGeminiEndpointWithHeaderKeyForAqKeys() throws Exception {
        HttpClient httpClient = mock(HttpClient.class);
        HttpResponse<String> httpResponse = mock(HttpResponse.class);

        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn("""
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {"text": "{\\"inScope\\": true}"}
                        ]
                      }
                    }
                  ]
                }
                """);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(httpResponse);

        AIServiceGateway gateway = new AIServiceGateway(httpClient, objectMapper, "AQ.Ab8RN6TestKey", "gemini-2.5-flash");
        String result = gateway.generateJsonContent(
                "sys",
                List.of(
                        new GeminiContent("user", "tư vấn laptop"),
                        new GeminiContent("model", "bạn muốn tầm giá nào?"),
                        new GeminiContent(null, "dưới 20 triệu")
                ),
                0.2
        );

        assertEquals("{\"inScope\": true}", result);

        ArgumentCaptor<HttpRequest> requestCaptor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient).send(requestCaptor.capture(), any(HttpResponse.BodyHandler.class));
        HttpRequest sentRequest = requestCaptor.getValue();

        assertEquals("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent",
                sentRequest.uri().toString());
        assertEquals("AQ.Ab8RN6TestKey", sentRequest.headers().firstValue("x-goog-api-key").orElse(null));

        JsonNode bodyJson = objectMapper.readTree(readRequestBody(sentRequest));
        JsonNode contentsNode = bodyJson.path("contents");
        assertEquals(3, contentsNode.size());
        assertEquals("user", contentsNode.get(0).path("role").asText());
        assertEquals("model", contentsNode.get(1).path("role").asText());
        assertEquals("user", contentsNode.get(2).path("role").asText());
    }

    @Test
    @SuppressWarnings("unchecked")
    void generateJsonContentShouldRetryThenFallBackToSecondModelOn503() throws Exception {
        HttpClient httpClient = mock(HttpClient.class);
        HttpResponse<String> overloaded = mock(HttpResponse.class);
        HttpResponse<String> ok = mock(HttpResponse.class);
        when(overloaded.statusCode()).thenReturn(503);
        when(overloaded.body()).thenReturn("{\"error\":{\"code\":503}}");
        when(ok.statusCode()).thenReturn(200);
        when(ok.body()).thenReturn("{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"{\\\"inScope\\\": true}\"}]}}]}");
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(overloaded, overloaded, ok);

        AIServiceGateway gateway = new AIServiceGateway(httpClient, objectMapper, "key", "gemini-3.5-flash-lite");
        String result = gateway.generateJsonContent("sys", List.of(new GeminiContent("user", "hi")), 0.1);

        assertEquals("{\"inScope\": true}", result);
        ArgumentCaptor<HttpRequest> captor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient, org.mockito.Mockito.times(3)).send(captor.capture(), any(HttpResponse.BodyHandler.class));
        assertTrue(captor.getAllValues().get(0).uri().toString().contains("gemini-3.5-flash-lite:"));
        assertTrue(captor.getAllValues().get(2).uri().toString().contains("gemini-3.5-flash:"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void generateJsonContentShouldSendResponseSchemaWhenProvided() throws Exception {
        HttpClient httpClient = mock(HttpClient.class);
        HttpResponse<String> ok = mock(HttpResponse.class);
        when(ok.statusCode()).thenReturn(200);
        when(ok.body()).thenReturn("{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"{\\\"a\\\":1}\"}]}}]}");
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(ok);

        AIServiceGateway gateway = new AIServiceGateway(httpClient, objectMapper, "key", "gemini-3.5-flash");
        gateway.generateJsonContent("sys", List.of(new GeminiContent("user", "hi")), 0.1,
                ChatbotService.INTENT_RESPONSE_SCHEMA);
        gateway.generateJsonContent("sys", List.of(new GeminiContent("user", "hi")), 0.1);

        ArgumentCaptor<HttpRequest> captor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient, times(2)).send(captor.capture(), any(HttpResponse.BodyHandler.class));
        JsonNode withSchema = objectMapper.readTree(readRequestBody(captor.getAllValues().get(0)));
        JsonNode schema = withSchema.path("generationConfig").path("responseSchema");
        assertEquals("OBJECT", schema.path("type").asText());
        assertEquals("ARRAY", schema.path("properties").path("keywords").path("type").asText());
        assertEquals("application/json", withSchema.path("generationConfig").path("responseMimeType").asText());

        JsonNode withoutSchema = objectMapper.readTree(readRequestBody(captor.getAllValues().get(1)));
        assertTrue(withoutSchema.path("generationConfig").path("responseSchema").isMissingNode());
    }

    @Test
    void generateJsonContentShouldThrowWhenApiKeyMissing() {
        AIServiceGateway gateway = new AIServiceGateway(mock(HttpClient.class), objectMapper, null, null) {
            @Override
            protected String getConfig(String key) {
                return null;
            }
        };

        AIServiceException ex = assertThrows(AIServiceException.class,
                () -> gateway.generateJsonContent("sys", List.of(new GeminiContent("user", "hi")), 0.1));
        assertTrue(ex.getMessage().contains("GEMINI_API_KEY"));
    }

    private String readRequestBody(HttpRequest request) {
        StringBuilder sb = new StringBuilder();
        request.bodyPublisher().orElseThrow().subscribe(new Flow.Subscriber<>() {
            @Override
            public void onSubscribe(Flow.Subscription subscription) {
                subscription.request(Long.MAX_VALUE);
            }

            @Override
            public void onNext(ByteBuffer item) {
                sb.append(StandardCharsets.UTF_8.decode(item));
            }

            @Override
            public void onError(Throwable throwable) {
                throw new RuntimeException(throwable);
            }

            @Override
            public void onComplete() {
            }
        });
        return sb.toString();
    }
}
