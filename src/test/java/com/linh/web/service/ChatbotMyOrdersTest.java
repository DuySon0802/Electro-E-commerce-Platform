package com.linh.web.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.linh.web.dto.request.ChatbotRequest;
import com.linh.web.dto.response.ChatbotResponse;
import com.linh.web.repository.ChatbotOrderRepository;
import com.linh.web.repository.ChatbotOrderRepository.OrderSummary;
import com.linh.web.repository.ChatbotProductRepository;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Khách tra đơn hàng của chính mình qua chatbot. */
class ChatbotMyOrdersTest {

    private final ChatbotOrderRepository orders = mock(ChatbotOrderRepository.class);
    private final AIServiceGateway gateway = mock(AIServiceGateway.class);
    private final ChatbotService service = new ChatbotService(
            mock(ChatbotProductRepository.class), orders, gateway, new ObjectMapper());

    private ChatbotResponse ask(String extraIntentFields, Long userId) throws Exception {
        when(gateway.generateJsonContent(anyString(), anyList(), anyDouble(), any())).thenReturn(
                "{\"inScope\":true,\"intentType\":\"my_orders\",\"language\":\"vi\"" + extraIntentFields + "}");
        return service.chat(ChatbotRequest.builder().message("Đơn hàng của tôi").build(), userId);
    }

    @Test
    void guestIsAskedToLogInAndDatabaseIsNotQueried() throws Exception {
        ChatbotResponse response = ask("", null);

        assertEquals(ChatbotService.ORDER_LOGIN_REPLY, response.getReply());
        assertEquals("login", response.getLinks().get(0).getUrl());
        verifyNoInteractions(orders);
    }

    @Test
    void ordersComeFromSessionUserAndAreNotSentToAi() throws Exception {
        when(orders.findOrders(7L, null, "SHIPPED", ChatbotService.MAX_ORDERS)).thenReturn(List.of(
                new OrderSummary(27L, "SHIPPED", 1_500_000d, LocalDateTime.of(2026, 12, 19, 13, 14),
                        List.of("Tai nghe x1", "Sạc x2", "Cáp x1"))));

        ChatbotResponse response = ask(",\"orderStatus\":\"SHIPPED\"", 7L);

        assertEquals(1, response.getOrders().size());
        assertEquals("Đang giao", response.getOrders().get(0).getStatusLabel());
        assertEquals("19/12/2026", response.getOrders().get(0).getCreatedDate());
        assertEquals("Tai nghe x1, Sạc x2 và 1 sản phẩm khác", response.getOrders().get(0).getItemSummary());
        verify(gateway, times(1)).generateJsonContent(anyString(), anyList(), anyDouble(), any());
    }

    @Test
    void orderOfAnotherUserIsReportedAsNotFound() throws Exception {
        when(orders.findOrders(7L, 99L, null, ChatbotService.MAX_ORDERS)).thenReturn(List.of());

        ChatbotResponse response = ask(",\"orderId\":99", 7L);

        assertTrue(response.getReply().contains("không tìm thấy đơn hàng #99"));
        assertTrue(response.getOrders().isEmpty());
    }

    @Test
    void plainOrderQuestionStillWorksWhenAiIsDown() throws Exception {
        when(gateway.generateJsonContent(anyString(), anyList(), anyDouble(), any()))
                .thenThrow(new AIServiceGateway.AIServiceException("503"));
        when(orders.findOrders(7L, null, null, ChatbotService.MAX_ORDERS)).thenReturn(List.of());

        ChatbotRequest request = ChatbotRequest.builder().message("Đơn hàng của tôi").build();

        assertEquals("Bạn chưa có đơn hàng nào.", service.chat(request, 7L).getReply());
    }

    @Test
    void databaseErrorIsNotReportedAsNoOrders() throws Exception {
        when(orders.findOrders(anyLong(), any(), any(), anyInt())).thenThrow(new SQLException("down"));

        assertEquals(ChatbotService.ORDER_DB_ERROR_REPLY, ask("", 7L).getReply());
    }
}
