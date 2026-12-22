package com.linh.web.api;

import com.linh.web.dto.request.ChatbotRequest;
import com.linh.web.dto.response.UserResponse;
import com.linh.web.service.ChatbotService;
import jakarta.servlet.annotation.WebServlet;

/** Chatbot tư vấn mua hàng cho khách. "/api/chatbot" là đường dẫn cũ, giữ lại cho trang còn trong cache trình duyệt. */
@WebServlet(name = "ChatbotAPI", value = {"/chatbot", "/api/chatbot"})
public class ChatbotAPI extends BaseChatbotServlet {

    private ChatbotService chatbotService = new ChatbotService();

    @Override
    protected Object answer(ChatbotRequest chatbotRequest, UserResponse account) {
        // Mã người dùng chỉ lấy từ session, không bao giờ lấy từ nội dung request.
        return chatbotService.chat(chatbotRequest, account == null ? null : account.getId());
    }
}
