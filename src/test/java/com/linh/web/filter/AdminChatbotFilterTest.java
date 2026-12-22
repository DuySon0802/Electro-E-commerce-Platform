package com.linh.web.filter;

import com.linh.web.dto.response.UserResponse;
import com.linh.web.model.Role;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class AdminChatbotFilterTest {

    private final HttpServletRequest request = mock(HttpServletRequest.class);
    private final HttpServletResponse response = mock(HttpServletResponse.class);
    private final FilterChain chain = mock(FilterChain.class);
    private final StringWriter body = new StringWriter();

    @BeforeEach
    void setUp() throws Exception {
        when(response.getWriter()).thenReturn(new PrintWriter(body));
    }

    private void loggedInAs(Role role) {
        HttpSession session = mock(HttpSession.class);
        when(session.getAttribute("account")).thenReturn(UserResponse.builder().id(1L).role(role).build());
        when(request.getSession(false)).thenReturn(session);
    }

    @Test
    void anonymousGetsJson401() throws Exception {
        new AdminChatbotFilter().doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        assertTrue(body.toString().startsWith("{\"error\":"));
        verifyNoInteractions(chain);
    }

    @Test
    void customerGetsJson403() throws Exception {
        loggedInAs(Role.CUSTOMER);
        new AdminChatbotFilter().doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verifyNoInteractions(chain);
    }

    @Test
    void adminPassesThrough() throws Exception {
        loggedInAs(Role.ADMIN);
        new AdminChatbotFilter().doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }
}
