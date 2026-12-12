package com.linh.web.repository;

import com.linh.web.dto.request.ChatbotSearchCriteria;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Kiểm tra SQL mà chatbot sinh ra (không chạm CSDL thật): TC126, TC137, TC138, TC139, TC146, TC148.
 * Các test này chỉ chứng minh điều kiện lọc có mặt trong câu SQL/tham số; dữ liệu thật cần kiểm thử tích hợp/thủ công.
 */
class ChatbotProductRepositorySpecTest {

    /** Repository giả: ghi lại mọi câu SQL + tham số, trả về ResultSet rỗng. */
    private static class RecordingRepository extends ChatbotProductRepository {
        final List<String> sqls = new ArrayList<>();
        final List<List<Object>> params = new ArrayList<>();

        @Override
        protected Connection openConnection() throws SQLException {
            Connection connection = mock(Connection.class);
            when(connection.prepareStatement(anyString())).thenAnswer(invocation -> {
                sqls.add(invocation.getArgument(0));
                List<Object> current = new ArrayList<>();
                params.add(current);
                PreparedStatement statement = mock(PreparedStatement.class);
                doAnswer(inv -> {
                    current.add(inv.getArgument(1));
                    return null;
                }).when(statement).setObject(anyInt(), any());
                ResultSet rs = mock(ResultSet.class);
                when(rs.next()).thenReturn(false);
                when(statement.executeQuery()).thenReturn(rs);
                return statement;
            });
            return connection;
        }
    }

    private static String norm(String sql) {
        return sql.replaceAll("\\s+", " ");
    }

    @Test
    @DisplayName("TC126 - SQL loại sản phẩm đã xóa mềm (p.deleted = 0)")
    void tc126_sqlExcludesSoftDeletedProducts() throws Exception {
        RecordingRepository repo = new RecordingRepository();
        repo.searchProducts(ChatbotSearchCriteria.builder().keywords(List.of("honor")).build());

        assertEquals(1, repo.sqls.size());
        assertTrue(norm(repo.sqls.get(0)).contains("WHERE p.deleted = 0"),
                "Câu SQL phải có điều kiện p.deleted = 0");
    }

    @Test
    @DisplayName("TC148 - SQL chỉ lấy sản phẩm còn hàng (p.quantity > 0)")
    void tc148_sqlExcludesOutOfStockProducts() throws Exception {
        RecordingRepository repo = new RecordingRepository();
        repo.searchProducts(new ChatbotSearchCriteria());

        assertTrue(norm(repo.sqls.get(0)).contains("p.quantity > 0"),
                "Câu SQL phải có điều kiện p.quantity > 0");
    }

    @Test
    @DisplayName("TC137 - Khoảng giá được áp lên giá sau giảm, đúng tham số min/max")
    void tc137_priceRangeAppliedOnEffectivePrice() throws Exception {
        RecordingRepository repo = new RecordingRepository();

        // "dưới 5 triệu"
        repo.searchProducts(ChatbotSearchCriteria.builder().category("DIEN_THOAI").maxPrice(5_000_000d).build());
        // "từ 10 đến 15 triệu"
        repo.searchProducts(ChatbotSearchCriteria.builder().category("DIEN_THOAI")
                .minPrice(10_000_000d).maxPrice(15_000_000d).build());
        // "trên 30 triệu"
        repo.searchProducts(ChatbotSearchCriteria.builder().category("DIEN_THOAI").minPrice(30_000_000d).build());

        String under5 = norm(repo.sqls.get(0));
        assertTrue(under5.contains("<= ?"));
        assertFalse(under5.contains(">= ?"));
        assertTrue(repo.params.get(0).contains(5_000_000d));

        String between = norm(repo.sqls.get(1));
        assertTrue(between.contains(">= ?") && between.contains("<= ?"));
        assertTrue(repo.params.get(1).contains(10_000_000d));
        assertTrue(repo.params.get(1).contains(15_000_000d));

        String over30 = norm(repo.sqls.get(2));
        assertTrue(over30.contains(">= ?"));
        assertFalse(over30.contains("<= ?"));
        assertTrue(repo.params.get(2).contains(30_000_000d));

        assertTrue(under5.contains("(p.price * (100 - COALESCE(p.promotion, 0)) / 100.0)"),
                "Lọc giá phải dựa trên giá sau giảm để khớp giá hiển thị ở thẻ sản phẩm");
    }

    @Test
    @DisplayName("TC138 - Lọc theo thương hiệu Asus (không phân biệt hoa thường)")
    void tc138_brandFilter() throws Exception {
        RecordingRepository repo = new RecordingRepository();
        repo.searchProducts(ChatbotSearchCriteria.builder().category("LAPTOP").brand("Asus").build());

        assertTrue(norm(repo.sqls.get(0)).contains("LOWER(TRIM(COALESCE(p.brand, ''))) LIKE ?"));
        assertTrue(repo.params.get(0).contains("%asus%"), "tham số brand phải là %asus%: " + repo.params.get(0));
        // Ký tự đặc biệt LIKE trong brand phải được escape
        RecordingRepository repo2 = new RecordingRepository();
        try {
            repo2.searchProducts(ChatbotSearchCriteria.builder().brand("a%b_c").build());
        } catch (Exception e) {
            fail(e);
        }
        assertTrue(repo2.params.get(0).contains("%a!%b!_c%"));
    }

    @Test
    @DisplayName("TC139 - Nhiều từ khóa: thử AND trước, không có kết quả thì OR; bộ lọc cứng giữ nguyên")
    void tc139_keywordsAndThenOrFallbackKeepsHardFilters() throws Exception {
        RecordingRepository repo = new RecordingRepository();
        repo.searchProducts(ChatbotSearchCriteria.builder()
                .category("LAPTOP").keywords(List.of("gaming", "rtx")).build());

        assertEquals(2, repo.sqls.size(), "Phải chạy lần 2 (OR) khi lần 1 (AND) rỗng");
        String strict = norm(repo.sqls.get(0));
        String relaxed = norm(repo.sqls.get(1));
        assertTrue(strict.contains(") AND (LOWER(COALESCE(p.name"));
        assertTrue(relaxed.contains(") OR (LOWER(COALESCE(p.name"));
        for (String sql : List.of(strict, relaxed)) {
            assertTrue(sql.contains("p.deleted = 0 AND p.quantity > 0"));
            assertTrue(sql.contains("LOWER(TRIM(p.category)) IN"));
        }
    }

    @Test
    @DisplayName("TC139 - Danh mục TABLET/LAPTOP/DIEN_THOAI được ánh xạ sang alias trong CSDL")
    void tc139_categoryAliasResolution() {
        assertTrue(ChatbotProductRepository.resolveCategoryCandidates("TABLET").contains("máy tính bảng"));
        assertTrue(ChatbotProductRepository.resolveCategoryCandidates("LAPTOP").contains("laptop"));
        assertTrue(ChatbotProductRepository.resolveCategoryCandidates("DIEN_THOAI").contains("dien_thoai"));
    }

    @Test
    @DisplayName("TC146 - Chatbot chỉ truy vấn bảng products/product_images, không đụng orders/users")
    void tc146_repositoryNeverTouchesUserOrOrderTables() throws Exception {
        RecordingRepository repo = new RecordingRepository();
        repo.searchProducts(ChatbotSearchCriteria.builder()
                .keywords(List.of("customer_0042", "đơn hàng")).build());

        for (String sql : repo.sqls) {
            String lower = norm(sql).toLowerCase();
            assertFalse(lower.contains("from users") || lower.contains("join users"), sql);
            assertFalse(lower.contains("orders") || lower.contains("order_items"), sql);
            assertTrue(lower.contains("from products p"));
        }
    }

    @Test
    @DisplayName("TC146/TC133 - Từ khóa chứa ký tự SQL/HTML được truyền qua tham số, không nối chuỗi")
    void tc146_keywordIsParameterizedNotConcatenated() throws Exception {
        RecordingRepository repo = new RecordingRepository();
        String evil = "' OR 1=1 --<script>";
        repo.searchProducts(ChatbotSearchCriteria.builder().keywords(List.of(evil)).build());

        assertFalse(repo.sqls.get(0).contains("1=1"));
        assertTrue(repo.params.get(0).stream().anyMatch(p -> String.valueOf(p).contains("1=1")));
    }

    @Test
    @DisplayName("Giới hạn kết quả không vượt MAX_LIMIT = 8")
    void limitIsCapped() throws Exception {
        RecordingRepository repo = new RecordingRepository();
        repo.searchProducts(ChatbotSearchCriteria.builder().limit(1000).build());
        List<Object> p = repo.params.get(0);
        assertEquals(ChatbotProductRepository.MAX_LIMIT, p.get(p.size() - 1));
    }
}
