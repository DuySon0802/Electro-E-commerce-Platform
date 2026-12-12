package com.linh.web.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** TC132 - Khách chưa đăng nhập gọi chatbot. */
class AuthFilterChatbotSpecTest {

    private static final String CTX = "/electro";

    private HttpServletResponse run(String path) throws Exception {
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        when(req.getRequestURI()).thenReturn(CTX + path);
        when(req.getContextPath()).thenReturn(CTX);
        when(req.getSession(false)).thenReturn(null);
        when(res.getWriter()).thenReturn(new PrintWriter(new StringWriter()));

        new AuthFilter().doFilter(req, res, chain);

        // lưu kết quả để test đọc
        lastChain = chain;
        return res;
    }

    private FilterChain lastChain;

    @Test
    @DisplayName("TC132 - [THEO ĐẶC TẢ] Khách chưa đăng nhập gọi POST /api/chatbot phải nhận 401 và không tới servlet")
    void tc132_guestCallingChatbotApiShouldGet401() throws Exception {
        HttpServletResponse res = run("/api/chatbot");

        verify(res).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        verify(lastChain, never()).doFilter(any(), any());
    }

    @Test
    @DisplayName("TC132 - Khách chưa đăng nhập vào /chat bị chuyển về /login (lưu ý: trang /chat không tồn tại trong dự án)")
    void tc132_guestOnChatPageIsRedirectedToLogin() throws Exception {
        HttpServletResponse res = run("/chat");

        verify(res).sendRedirect(CTX + "/login");
        verify(lastChain, never()).doFilter(any(), any());
    }

    @Test
    @DisplayName("Đối chứng - API khác (/api/cart) trả 401 cho khách, chứng tỏ cơ chế 401 hoạt động")
    void controlGroup_otherApiReturns401() throws Exception {
        HttpServletResponse res = run("/api/cart");

        verify(res).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        verify(lastChain, never()).doFilter(any(), any());
    }
}
