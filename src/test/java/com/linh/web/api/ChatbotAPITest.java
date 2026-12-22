package com.linh.web.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.linh.web.dto.request.ChatbotRequest;
import com.linh.web.dto.response.ChatbotProductCardResponse;
import com.linh.web.dto.response.ChatbotResponse;
import com.linh.web.service.ChatbotService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

class ChatbotAPITest {

    private ChatbotAPI servlet;
    private ChatbotService chatbotService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() throws Exception {
        servlet = new ChatbotAPI();
        chatbotService = mock(ChatbotService.class);
        Field field = ChatbotAPI.class.getDeclaredField("chatbotService");
        field.setAccessible(true);
        field.set(servlet, chatbotService);
    }

    @Test
    void doPostShouldReturnOkJsonWithProductsWhenRequestIsValid() throws Exception {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        StringWriter bodyWriter = new StringWriter();

        String jsonBody = """
                {
                  "message": "Tư vấn laptop dưới 20 triệu",
                  "history": [
                    {"role": "user", "content": "Xin chào"},
                    {"role": "assistant", "content": "Chào bạn!"}
                  ]
                }
                """;

        when(request.getReader()).thenReturn(new BufferedReader(new StringReader(jsonBody)));
        when(response.getWriter()).thenReturn(new PrintWriter(bodyWriter));
        when(chatbotService.chat(any(ChatbotRequest.class), isNull())).thenReturn(ChatbotResponse.builder()
                .reply("Dưới đây là laptop phù hợp cho bạn.")
                .products(List.of(ChatbotProductCardResponse.builder()
                        .id(7L)
                        .name("Dell Inspiron 16")
                        .price(20000000.0)
                        .promotion(10L)
                        .finalPrice(18000000.0)
                        .imageUrl("https://cdn.example.com/dell.png")
                        .detailUrl("products?id=7")
                        .build()))
                .build());

        servlet.doPost(request, response);

        verify(request).setCharacterEncoding("UTF-8");
        verify(response).setContentType("application/json; charset=UTF-8");
        verify(response).setCharacterEncoding("UTF-8");
        verify(response).setStatus(HttpServletResponse.SC_OK);

        JsonNode json = objectMapper.readTree(bodyWriter.toString());
        assertEquals("Dưới đây là laptop phù hợp cho bạn.", json.get("reply").asText());
        assertEquals(1, json.get("products").size());
        assertEquals("products?id=7", json.get("products").get(0).get("detailUrl").asText());
    }

    @Test
    void doPostShouldReturnBadRequestWhenMessageIsBlank() throws Exception {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        StringWriter bodyWriter = new StringWriter();

        when(request.getReader()).thenReturn(new BufferedReader(new StringReader("{\"message\":\"   \"}")));
        when(response.getWriter()).thenReturn(new PrintWriter(bodyWriter));

        servlet.doPost(request, response);

        verify(response).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        verifyNoInteractions(chatbotService);
        JsonNode json = objectMapper.readTree(bodyWriter.toString());
        assertTrue(json.has("error"));
    }

    @Test
    void doPostShouldReturnBadRequestWhenMessageExceeds500Chars() throws Exception {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        StringWriter bodyWriter = new StringWriter();

        String longMessage = "a".repeat(501);
        when(request.getReader()).thenReturn(new BufferedReader(
                new StringReader("{\"message\":\"" + longMessage + "\"}")));
        when(response.getWriter()).thenReturn(new PrintWriter(bodyWriter));

        servlet.doPost(request, response);

        verify(response).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        verifyNoInteractions(chatbotService);
    }

    @Test
    void doPostShouldReturnBadRequestWhenJsonIsMalformed() throws Exception {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        StringWriter bodyWriter = new StringWriter();

        when(request.getReader()).thenReturn(new BufferedReader(new StringReader("{bad-json")));
        when(response.getWriter()).thenReturn(new PrintWriter(bodyWriter));

        servlet.doPost(request, response);

        verify(response).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        verifyNoInteractions(chatbotService);
    }
}
