package com.linh.web.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.linh.web.dto.request.ChatbotRequest;
import com.linh.web.dto.response.ChatbotResponse;
import com.linh.web.service.ChatbotService;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.BufferedReader;
import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** TC127, TC128, TC131, TC133, TC145 ở tầng servlet /api/chatbot (mock request/response). */
class ChatbotAPISpecTest {

    private ChatbotAPI servlet;
    private ChatbotService chatbotService;
    private final ObjectMapper mapper = new ObjectMapper();

    private HttpServletResponse response;
    private StringWriter body;

    @BeforeEach
    void setUp() throws Exception {
        servlet = new ChatbotAPI();
        chatbotService = mock(ChatbotService.class);
        Field f = ChatbotAPI.class.getDeclaredField("chatbotService");
        f.setAccessible(true);
        f.set(servlet, chatbotService);
        response = mock(HttpServletResponse.class);
        body = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(body));
    }

    private void post(String json) throws Exception {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getReader()).thenReturn(new BufferedReader(new StringReader(json)));
        servlet.doPost(request, response);
    }

    private String json(String message) throws Exception {
        return mapper.writeValueAsString(java.util.Map.of("message", message));
    }

    @Test
    @DisplayName("Endpoint thực tế là /api/chatbot (đặc tả TC132 ghi /api/chat)")
    void endpointIsApiChatbot() {
        assertEquals("/api/chatbot", ChatbotAPI.class.getAnnotation(WebServlet.class).value()[0]);
    }

    @Test
    @DisplayName("TC127 - Tin nhắn rỗng / khoảng trắng / thiếu field / body null: 400, không gọi service")
    void tc127_blankMessages() throws Exception {
        for (String payload : List.of(json(""), json("   "), json("\t\n"), "{}", "{\"message\":null}", "null")) {
            reset(response);
            body = new StringWriter();
            when(response.getWriter()).thenReturn(new PrintWriter(body));
            post(payload);
            verify(response).setStatus(HttpServletResponse.SC_BAD_REQUEST);
            assertTrue(mapper.readTree(body.toString()).has("error"), payload);
        }
        verifyNoInteractions(chatbotService);
    }

    @Test
    @DisplayName("TC128 - Tin nhắn 5000 ký tự: bị từ chối 400 có thông báo giới hạn 500, không 500, không gọi AI")
    void tc128_5000Chars() throws Exception {
        post(json("a".repeat(5000)));

        verify(response).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        verify(response, never()).setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        assertTrue(mapper.readTree(body.toString()).get("error").asText().contains("500"));
        verifyNoInteractions(chatbotService);
    }

    @Test
    @DisplayName("TC128 - Biên: đúng 500 ký tự được chấp nhận, 501 bị từ chối")
    void tc128_boundary() throws Exception {
        when(chatbotService.chat(any())).thenReturn(ChatbotResponse.builder().reply("ok").products(List.of()).build());
        post(json("a".repeat(500)));
        verify(response).setStatus(HttpServletResponse.SC_OK);

        reset(response);
        when(response.getWriter()).thenReturn(new PrintWriter(new StringWriter()));
        post(json("a".repeat(501)));
        verify(response).setStatus(HttpServletResponse.SC_BAD_REQUEST);
    }

    @Test
    @DisplayName("TC131 - Service ném lỗi bất ngờ: 500 với thông báo thân thiện, không lộ stacktrace")
    void tc131_unexpectedErrorIsFriendly() throws Exception {
        when(chatbotService.chat(any())).thenThrow(new RuntimeException("NullPointer at com.linh..."));
        post(json("laptop"));

        verify(response).setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        String error = mapper.readTree(body.toString()).get("error").asText();
        assertFalse(error.contains("NullPointer"));
        assertFalse(error.contains("com.linh"));
    }

    @Test
    @DisplayName("TC133 - Payload XSS: API trả JSON (application/json), không echo tin nhắn vào HTML")
    void tc133_xssPayloadHandledAsPlainJson() throws Exception {
        String xss = "<img src=x onerror=alert(1)>";
        when(chatbotService.chat(any())).thenReturn(ChatbotResponse.builder()
                .reply("Mình chỉ tư vấn sản phẩm").products(List.of()).build());
        post(json(xss));

        verify(response).setContentType("application/json; charset=UTF-8");
        ArgumentCaptor<ChatbotRequest> captor = ArgumentCaptor.forClass(ChatbotRequest.class);
        verify(chatbotService).chat(captor.capture());
        assertEquals(xss, captor.getValue().getMessage(), "Dữ liệu được giữ nguyên dạng text, escape thực hiện ở trình duyệt");
        JsonNode out = mapper.readTree(body.toString());
        assertFalse(out.toString().contains("onerror"));
    }

    @Test
    @DisplayName("TC145 - Chỉ có ký tự đặc biệt/emoji hợp lệ: được chuyển tới service, trả 200")
    void tc145_symbolsAndEmojiAccepted() throws Exception {
        when(chatbotService.chat(any())).thenReturn(ChatbotResponse.builder().reply("làm rõ").products(List.of()).build());
        for (String msg : List.of("???", "😀😀")) {
            reset(response);
            body = new StringWriter();
            when(response.getWriter()).thenReturn(new PrintWriter(body));
            post(json(msg));
            verify(response).setStatus(HttpServletResponse.SC_OK);
            assertEquals("làm rõ", mapper.readTree(body.toString()).get("reply").asText());
        }
    }
}
