package com.linh.web.api;

import com.linh.web.dto.request.ChatbotRequest;
import com.linh.web.dto.response.UserResponse;
import com.linh.web.filter.AdminChatbotFilter;
import com.linh.web.service.AdminChatbotService;
import jakarta.servlet.annotation.WebServlet;

/** Trợ lý quản trị. Quyền ADMIN được kiểm tra ở {@link AdminChatbotFilter}. */
@WebServlet(name = "AdminChatbotAPI", value = AdminChatbotFilter.PATH)
public class AdminChatbotAPI extends BaseChatbotServlet {

    private final AdminChatbotService adminChatbotService = new AdminChatbotService();

    @Override
    protected Object answer(ChatbotRequest chatbotRequest, UserResponse account) {
        return adminChatbotService.chat(chatbotRequest);
    }
}
