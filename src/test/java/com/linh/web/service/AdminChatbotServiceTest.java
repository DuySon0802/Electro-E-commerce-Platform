package com.linh.web.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.linh.web.dto.request.ChatbotRequest;
import com.linh.web.dto.response.AdminChatbotResponse;
import com.linh.web.repository.AdminChatbotRepository;
import com.linh.web.repository.AdminChatbotRepository.*;
import com.linh.web.service.AIServiceGateway.AIServiceException;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AdminChatbotServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 22); // thứ Ba

    private final AdminChatbotRepository repository = mock(AdminChatbotRepository.class);
    private final AIServiceGateway gateway = mock(AIServiceGateway.class);
    private final AdminChatbotService service = new AdminChatbotService(repository, gateway, new ObjectMapper(),
            Clock.fixed(TODAY.atTime(10, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC));

    private AdminChatbotResponse ask(String message) {
        return service.chat(ChatbotRequest.builder().message(message).build());
    }

    private void aiReturns(String first, String... more) throws Exception {
        when(gateway.generateJsonContent(anyString(), anyList(), anyDouble(), any())).thenReturn(first, more);
    }

    @Test
    void revenueUsesDatabaseNumbersAndComparesWithPreviousPeriod() throws Exception {
        aiReturns("{\"intentType\":\"revenue\",\"period\":\"last_week\"}");
        when(repository.sumRevenue(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 20)))
                .thenReturn(new RevenueTotals(3, 15_000_000, 6));
        when(repository.sumRevenue(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 13)))
                .thenReturn(new RevenueTotals(1, 10_000_000, 1));

        AdminChatbotResponse response = ask("doanh thu tuần trước");

        assertTrue(response.getReply().contains("15.000.000₫ từ 3 đơn"), response.getReply());
        assertTrue(response.getReply().contains("Tăng 50%"), response.getReply());
        assertEquals("5.000.000₫", response.getStats().get(3).value());
        // Số liệu không được gửi sang AI: chỉ có đúng một lần gọi để hiểu câu hỏi.
        verify(gateway, times(1)).generateJsonContent(anyString(), anyList(), anyDouble(), any());
    }

    @Test
    void customPeriodIsSwappedWhenReversed() throws Exception {
        aiReturns("{\"intentType\":\"revenue\",\"period\":\"custom\",\"fromDate\":\"2026-11-10\",\"toDate\":\"2026-11-01\"}");
        when(repository.sumRevenue(any(), any())).thenReturn(new RevenueTotals(0, 0, 0));

        ask("doanh thu từ 10/11 về 1/11");

        verify(repository).sumRevenue(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 10));
    }

    @Test
    void pendingOrdersShowWaitingTimeAndLinks() throws Exception {
        aiReturns("{\"intentType\":\"pending_orders\"}");
        when(repository.totalsByStatus()).thenReturn(Map.of("PENDING", new StatusTotals(8, 9_000_000)));
        when(repository.findPendingOrders(AdminChatbotService.DEFAULT_LIMIT)).thenReturn(List.of(
                new PendingOrder(29, LocalDateTime.of(2026, 12, 19, 13, 49), 500_000, 2)));

        AdminChatbotResponse response = ask("đơn chờ xử lý");

        assertTrue(response.getReply().startsWith("Có 8 đơn chờ xử lý"));
        assertEquals(List.of("#29", "19/12/2026", "3 ngày", "2", "500.000₫"), response.getTable().rows().get(0).cells());
        assertEquals("admin/orders?keyword=29", response.getTable().rows().get(0).url());
    }

    @Test
    void limitAndThresholdFromAiAreClamped() throws Exception {
        aiReturns("{\"intentType\":\"low_stock\",\"limit\":9999,\"stockThreshold\":-3}");
        when(repository.countStock(0)).thenReturn(new StockCounts(0, 0));

        ask("hàng hết");

        verify(repository).findLowStock(0, AdminChatbotService.MAX_LIMIT);
    }

    @Test
    void statisticsStillWorkByKeywordWhenAiIsDown() throws Exception {
        when(gateway.generateJsonContent(anyString(), anyList(), anyDouble(), any())).thenThrow(new AIServiceException("503"));
        when(repository.findTopProducts(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), 5))
                .thenReturn(List.of(new TopProduct(5, "iPhone 15", 12, 100)));

        assertTrue(ask("Sản phẩm bán chạy tháng trước").getReply().contains("iPhone 15"));
        assertEquals(AdminChatbotService.AI_ERROR_REPLY, ask("câu hỏi khó hiểu").getReply());
    }

    @Test
    void databaseErrorIsNotReportedAsZeroRevenue() throws Exception {
        aiReturns("{\"intentType\":\"revenue\"}");
        when(repository.sumRevenue(any(), any())).thenThrow(new SQLException("down"));

        assertEquals(AdminChatbotService.DB_ERROR_REPLY, ask("doanh thu").getReply());
    }

    @Test
    void draftIsReturnedForReviewWithinColumnLimits() throws Exception {
        aiReturns("{\"intentType\":\"draft_description\",\"productName\":\"iPhone 15\"}",
                "{\"summary\":\"" + "a".repeat(400) + "\",\"description\":\"**Màn hình** 6.1 inch\"}");
        when(repository.findProductByName("iPhone 15")).thenReturn(
                new ProductInfo(5, "iPhone 15 128GB", "DIEN_THOAI", "Apple", null, null, "Màn hình 6.1 inch"));

        AdminChatbotResponse response = ask("Viết mô tả cho iPhone 15");

        assertEquals(AdminChatbotService.MAX_SUMMARY_LENGTH, response.getDraft().summary().length());
        assertEquals("Màn hình 6.1 inch", response.getDraft().description());
        assertEquals("admin/products/form?id=5", response.getLinks().get(0).getUrl());
    }

    @Test
    void draftAsksBackWhenOnlyAnAccessoryMatchesTheDeviceName() throws Exception {
        aiReturns("{\"intentType\":\"draft_description\",\"productName\":\"iPhone 15\"}");
        when(repository.findProductByName("iPhone 15")).thenReturn(
                new ProductInfo(88, "Ốp lưng iPhone 15 Pro", "PHU_KIEN", "TGVIS", null, null, null));

        AdminChatbotResponse response = ask("Viết mô tả cho iPhone 15");

        assertNull(response.getDraft());
        assertTrue(response.getReply().contains("mã 88"));
    }

    @Test
    void draftWithoutProductAsksWhichOne() throws Exception {
        aiReturns("{\"intentType\":\"draft_description\"}");

        assertEquals(AdminChatbotService.DRAFT_NEED_PRODUCT_REPLY, ask("viết mô tả").getReply());
        verifyNoInteractions(repository);
    }
}
