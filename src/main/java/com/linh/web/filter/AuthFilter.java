package com.linh.web.filter;

import com.linh.web.dto.response.UserResponse;
import com.linh.web.model.Role;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

@WebFilter("/*")
public class AuthFilter implements Filter {

	@Override
	public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
			throws IOException, ServletException {
		HttpServletRequest req = (HttpServletRequest) request;
		HttpServletResponse res = (HttpServletResponse) response;
		String uri = req.getRequestURI();
		String contextPath = req.getContextPath();
		String path = uri.substring(contextPath.length());

		// Truy cập gốc (http://localhost:8080/) -> vào trang chủ thay vì trang đăng nhập
		if (path.isEmpty() || path.equals("/")) {
			res.sendRedirect(contextPath + "/home");
			return;
		}

		// Có filter riêng (AdminChatbotFilter) trả lỗi quyền dạng JSON thay vì trang HTML.
		if (AdminChatbotFilter.PATH.equals(req.getServletPath())) {
			chain.doFilter(request, response);
			return;
		}

		boolean isPublicPage = path.startsWith("/login") ||
				path.startsWith("/register") ||
				path.startsWith("/home") ||
				path.startsWith("/shop") ||
				path.startsWith("/products") ||
				path.equals("/chatbot") ||
				path.startsWith("/api/chatbot") ||
				path.startsWith("/assets") ||
				path.contains("403-page.jsp") ||
				path.contains("404-page.jsp") ||
				path.contains("500-page.jsp");

		// Bắt trình duyệt hỏi lại server (ETag -> 304) trước khi dùng JS/CSS trong cache,
		// nếu không sau khi cập nhật code người dùng vẫn chạy file cũ.
		if (path.startsWith("/assets/") && (path.endsWith(".js") || path.endsWith(".css"))) {
			res.setHeader("Cache-Control", "no-cache");
		}

		if (isPublicPage) {
			chain.doFilter(request, response);
			return;
		}
		HttpSession session = req.getSession(false);
		UserResponse account = (session != null) ? (UserResponse) session.getAttribute("account") : null;

		boolean isAdminArea = path.startsWith("/admin");

		if (isAdminArea) {
			if (account == null || account.getRole() != Role.ADMIN) {
				req.getRequestDispatcher("/views/pages/403-page.jsp").forward(req, res);
				return;
			}
		}

		if (account == null) {
			if (path.startsWith("/api/")) {
				res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
				res.getWriter().write("{\"error\": \"Unauthorized\"}");
			} else {
				res.sendRedirect(contextPath + "/login");
			}
			return;
		}

		res.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
		res.setHeader("Pragma", "no-cache");
		res.setDateHeader("Expires", 0);
		chain.doFilter(request, response);
	}
}