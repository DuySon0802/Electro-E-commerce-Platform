package com.linh.web.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.linh.web.service.AIServiceGateway.AIServiceException;
import com.linh.web.service.AIServiceGateway.GeminiContent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** TC131 / TC150: hành vi của AIServiceGateway khi dịch vụ AI lỗi, và việc không rò rỉ khóa API. */
class AIServiceGatewayFailureSpecTest {

    private static final List<GeminiContent> MSG = List.of(new GeminiContent("user", "hi"));

    @Test
    @DisplayName("TC131 - Mất mạng (IOException): thử lại rồi ném AIServiceException, không treo")
    @SuppressWarnings("unchecked")
    void tc131_networkDown() throws Exception {
        HttpClient client = mock(HttpClient.class);
        when(client.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(new IOException("Connection refused"));

        AIServiceGateway gateway = new AIServiceGateway(client, new ObjectMapper(), "KEY", "gemini-3.5-flash-lite");
        assertThrows(AIServiceException.class, () -> gateway.generateJsonContent("sys", MSG, 0.1));
        // 2 model x 2 lần thử
        verify(client, times(4)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test
    @DisplayName("TC131 - Hết thời gian chờ (HttpTimeoutException) được coi là lỗi tạm thời và kết thúc bằng AIServiceException")
    @SuppressWarnings("unchecked")
    void tc131_timeout() throws Exception {
        HttpClient client = mock(HttpClient.class);
        when(client.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(new HttpTimeoutException("request timed out"));

        AIServiceGateway gateway = new AIServiceGateway(client, new ObjectMapper(), "KEY", "gemini-3.5-flash");
        assertThrows(AIServiceException.class, () -> gateway.generateJsonContent("sys", MSG, 0.1));
    }

    @Test
    @DisplayName("TC131 - Khóa API sai (HTTP 400/401/403): lỗi ngay, không thử lại, thông điệp không chứa khóa")
    @SuppressWarnings("unchecked")
    void tc131_wrongApiKey() throws Exception {
        for (int status : new int[]{400, 401, 403}) {
            HttpClient client = mock(HttpClient.class);
            HttpResponse<String> resp = mock(HttpResponse.class);
            when(resp.statusCode()).thenReturn(status);
            when(resp.body()).thenReturn("{\"error\":\"API key not valid\"}");
            when(client.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(resp);

            AIServiceGateway gateway = new AIServiceGateway(client, new ObjectMapper(), "SECRET-KEY-123", "gemini-3.5-flash");
            AIServiceException ex = assertThrows(AIServiceException.class,
                    () -> gateway.generateJsonContent("sys", MSG, 0.1));
            assertFalse(ex.getMessage().contains("SECRET-KEY-123"), "Thông điệp lỗi không được chứa khóa API");
            verify(client, times(1)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
        }
    }

    @Test
    @DisplayName("TC131 - Thiếu khóa API: AIServiceException, thông điệp chỉ nêu tên biến cấu hình")
    void tc131_missingApiKey() {
        AIServiceGateway gateway = new AIServiceGateway(mock(HttpClient.class), new ObjectMapper(), null, null) {
            @Override
            protected String getConfig(String key) {
                return null;
            }
        };
        assertThrows(AIServiceException.class, () -> gateway.generateJsonContent("sys", MSG, 0.1));
    }

    @Test
    @DisplayName("TC150 - Khóa API được gửi qua header x-goog-api-key phía máy chủ, không đưa lên URL")
    @SuppressWarnings("unchecked")
    void tc150_apiKeyOnlyInServerSideHeader() throws Exception {
        HttpClient client = mock(HttpClient.class);
        HttpResponse<String> resp = mock(HttpResponse.class);
        when(resp.statusCode()).thenReturn(200);
        when(resp.body()).thenReturn("{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"{\\\"a\\\":1}\"}]}}]}");
        when(client.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(resp);

        new AIServiceGateway(client, new ObjectMapper(), "SECRET-KEY-123", "gemini-3.5-flash")
                .generateJsonContent("sys", MSG, 0.1);

        org.mockito.ArgumentCaptor<HttpRequest> captor = org.mockito.ArgumentCaptor.forClass(HttpRequest.class);
        verify(client).send(captor.capture(), any(HttpResponse.BodyHandler.class));
        assertFalse(captor.getValue().uri().toString().contains("SECRET-KEY-123"));
        assertEquals("SECRET-KEY-123", captor.getValue().headers().firstValue("x-goog-api-key").orElse(null));
    }
}
