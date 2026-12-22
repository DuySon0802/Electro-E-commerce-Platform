package com.linh.web.controller;

import com.linh.web.dto.response.UserResponse;
import com.linh.web.model.Role;
import com.linh.web.service.AuthService;
import com.linh.web.service.CartService;
import com.linh.web.service.OrderService;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.List;

import static org.mockito.Mockito.*;

class LoginControllerTest {

    private LoginController controller;
    private AuthService authService;
    private CartService cartService;

    @BeforeEach
    void setUp() throws Exception {
        controller = new LoginController();
        authService = mock(AuthService.class);
        cartService = mock(CartService.class);
        setField(controller, "authService", authService);
        setField(controller, "cartService", cartService);
        setField(controller, "orderService", mock(OrderService.class));
    }

    @Test
    void doPostShouldForwardWithErrorWhenMissingCredentials() throws ServletException, IOException {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(request.getParameter("username")).thenReturn(" ");
        when(request.getParameter("password")).thenReturn("");
        when(request.getParameter("remember")).thenReturn(null);
        when(request.getRequestDispatcher("/views/pages/login.jsp")).thenReturn(dispatcher);

        controller.doPost(request, response);

        verify(request).setAttribute(eq("loginError"), anyString());
        verify(dispatcher).forward(request, response);
        verify(response, never()).sendRedirect(anyString());
    }

    @Test
    void doPostShouldSetSessionAndRedirectWhenLoginSuccess() throws ServletException, IOException {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        HttpSession session = mock(HttpSession.class);

        UserResponse userResponse = UserResponse.builder().id(1L).username("tester").build();

        when(request.getParameter("username")).thenReturn("tester");
        when(request.getParameter("password")).thenReturn("Password@123");
        when(request.getParameter("remember")).thenReturn("on");
        when(authService.login("tester", "Password@123")).thenReturn(userResponse);
        when(cartService.getCartItems(1L)).thenReturn(List.of());
        when(request.getSession(true)).thenReturn(session);
        when(request.isSecure()).thenReturn(false);
        when(request.getContextPath()).thenReturn("");

        controller.doPost(request, response);

        verify(session).setAttribute("account", userResponse);
        verify(response).addCookie(any());
        verify(response).sendRedirect("home");
    }

    @Test
    void adminGoesToDashboardAfterLogin() throws ServletException, IOException {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);

        when(request.getParameter("username")).thenReturn("boss");
        when(request.getParameter("password")).thenReturn("Password@123");
        when(authService.login("boss", "Password@123"))
                .thenReturn(UserResponse.builder().id(2L).username("boss").role(Role.ADMIN).build());
        when(request.getSession(true)).thenReturn(mock(HttpSession.class));

        controller.doPost(request, response);

        verify(response).sendRedirect("admin");
    }

    @Test
    void loginPageSendsSignedInUserToTheirOwnPage() throws ServletException, IOException {
        for (Role role : Role.values()) {
            HttpServletRequest request = mock(HttpServletRequest.class);
            HttpServletResponse response = mock(HttpServletResponse.class);
            HttpSession session = mock(HttpSession.class);
            when(request.getSession(false)).thenReturn(session);
            when(session.getAttribute("account")).thenReturn(UserResponse.builder().id(1L).role(role).build());

            controller.doGet(request, response);

            verify(response).sendRedirect(role == Role.ADMIN ? "admin" : "home");
        }
    }

    private static void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}

