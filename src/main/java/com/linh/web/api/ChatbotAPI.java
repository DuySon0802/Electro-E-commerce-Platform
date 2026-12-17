package com.linh.web.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.linh.web.dto.request.ChatbotRequest;
import com.linh.web.dto.response.ChatbotResponse;
import com.linh.web.service.ChatbotService;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.Map;

@WebServlet(name = "ChatbotAPI", value = "/api/chatbot")
public class ChatbotAPI extends HttpServlet {

    private ChatbotService chatbotService = new ChatbotService();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        response.setContentType("application/json; charset=UTF-8");
        response.setCharacterEncoding("UTF-8");

        PrintWriter out = response.getWriter();

        ChatbotRequest chatbotRequest;
        try {
            chatbotRequest = objectMapper.readValue(request.getReader(), ChatbotRequest.class);
        } catch (JsonProcessingException e) {
            writeError(response, out, HttpServletResponse.SC_BAD_REQUEST, "Dữ liệu yêu cầu không hợp lệ.");
            return;
        }

        String message = chatbotRequest != null && chatbotRequest.getMessage() != null
                ? chatbotRequest.getMessage().trim()
                : "";
        if (message.isEmpty()) {
            writeError(response, out, HttpServletResponse.SC_BAD_REQUEST, "Vui lòng nhập nội dung câu hỏi.");
            return;
        }
        if (message.length() > ChatbotService.MAX_MESSAGE_LENGTH) {
            writeError(response, out, HttpServletResponse.SC_BAD_REQUEST,
                    "Tin nhắn không được vượt quá " + ChatbotService.MAX_MESSAGE_LENGTH + " ký tự.");
            return;
        }

        chatbotRequest.setMessage(message);

        try {
            ChatbotResponse chatbotResponse = chatbotService.chat(chatbotRequest);
            response.setStatus(HttpServletResponse.SC_OK);
            out.write(objectMapper.writeValueAsString(chatbotResponse));
        } catch (Exception e) {
            System.err.println("[ChatbotAPI] Unexpected error handling /api/chatbot: " + e.getMessage());
            e.printStackTrace(System.err);
            writeError(response, out, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Đã xảy ra lỗi hệ thống. Vui lòng thử lại sau.");
        }
    }

    private void writeError(HttpServletResponse response,
                            PrintWriter out,
                            int statusCode,
                            String message) throws IOException {
        response.setStatus(statusCode);
        out.write(objectMapper.writeValueAsString(Map.of("error", message)));
    }
}
