package com.linh.web.filter;

import com.linh.web.dto.response.UserResponse;
import com.linh.web.model.Role;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/** Chỉ cho tài khoản ADMIN gọi chatbot quản trị; trả lỗi JSON để giao diện chat hiển thị được. */
@WebFilter(AdminChatbotFilter.PATH)
public class AdminChatbotFilter implements Filter {

    public static final String PATH = "/admin/chatbot";

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpSession session = ((HttpServletRequest) request).getSession(false);
        UserResponse account = session == null ? null : (UserResponse) session.getAttribute("account");

        if (account == null) {
            deny((HttpServletResponse) response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Phiên đăng nhập đã hết. Vui lòng đăng nhập lại.");
            return;
        }
        if (account.getRole() != Role.ADMIN) {
            deny((HttpServletResponse) response, HttpServletResponse.SC_FORBIDDEN,
                    "Bạn không có quyền sử dụng trợ lý quản trị.");
            return;
        }
        chain.doFilter(request, response);
    }

    private static void deny(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json; charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.getWriter().write("{\"error\":\"" + message + "\"}");
    }
}
