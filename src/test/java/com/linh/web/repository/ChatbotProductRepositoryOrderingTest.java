package com.linh.web.repository;

import com.linh.web.dto.request.ChatbotSearchCriteria;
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

/** Thứ tự kết quả: ưu tiên khớp tên, đẩy phụ kiện xếp nhầm danh mục xuống cuối. */
class ChatbotProductRepositoryOrderingTest {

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
                    int index = inv.getArgument(0);
                    while (current.size() < index) {
                        current.add(null);
                    }
                    current.set(index - 1, inv.getArgument(1));
                    return null;
                }).when(statement).setObject(anyInt(), any());
                ResultSet rs = mock(ResultSet.class);
                when(statement.executeQuery()).thenReturn(rs);
                return statement;
            });
            return connection;
        }
    }

    private static long placeholders(String sql) {
        return sql.chars().filter(ch -> ch == '?').count();
    }

    @Test
    void nameMatchesComeFirstAndAccessoriesLastForDeviceCategory() throws Exception {
        RecordingRepository repo = new RecordingRepository();
        repo.searchProducts(ChatbotSearchCriteria.builder()
                .keywords(List.of("iPhone 15")).category("DIEN_THOAI").sortBy("price_asc").build());

        String sql = repo.sqls.get(0).replaceAll("\\s+", " ");
        // Bỏ qua ORDER BY của truy vấn con lấy ảnh, lấy ORDER BY chính ở cuối câu.
        String orderBy = sql.substring(sql.lastIndexOf("ORDER BY"));
        assertTrue(orderBy.startsWith("ORDER BY CASE WHEN LOWER(COALESCE(p.name, '')) LIKE ? ESCAPE '!' THEN 0 ELSE 1 END"));
        assertTrue(orderBy.contains("THEN 1 ELSE 0 END"));
        assertTrue(orderBy.indexOf("THEN 1 ELSE 0 END") < orderBy.indexOf("ASC"));

        List<Object> params = repo.params.get(0);
        assertEquals(placeholders(sql), params.size(), "Số tham số phải khớp số dấu ?");
        assertTrue(params.contains("ốp lưng %"));
        assertEquals(8, params.get(params.size() - 1));
    }

    @Test
    void noAccessoryPenaltyForAccessoryCategoryOrNoCategory() throws Exception {
        RecordingRepository repo = new RecordingRepository();
        repo.searchProducts(ChatbotSearchCriteria.builder().keywords(List.of("ốp lưng")).category("PHU_KIEN").build());
        repo.searchProducts(ChatbotSearchCriteria.builder().build());

        for (int i = 0; i < 2; i++) {
            String sql = repo.sqls.get(i);
            assertFalse(sql.contains("THEN 1 ELSE 0 END"), sql);
            assertEquals(placeholders(sql), repo.params.get(i).size());
        }
        assertTrue(repo.sqls.get(1).replaceAll("\\s+", " ").contains("ORDER BY COALESCE(p.promotion, 0) DESC"));
    }

    @Test
    void accessoryNameDetection() {
        assertTrue(ChatbotProductRepository.looksLikeAccessory("Ốp lưng iPhone 15 Likgus PU Clear"));
        assertTrue(ChatbotProductRepository.looksLikeAccessory("Cáp sạc USB-C"));
        assertFalse(ChatbotProductRepository.looksLikeAccessory("OPPO Find X9 12GB 256GB"));
        assertFalse(ChatbotProductRepository.looksLikeAccessory("iPhone 15 128GB"));
        assertFalse(ChatbotProductRepository.looksLikeAccessory(null));
    }

    @Test
    void deviceCategoryDetection() {
        assertTrue(ChatbotProductRepository.isDeviceCategory("DIEN_THOAI"));
        assertTrue(ChatbotProductRepository.isDeviceCategory("Laptop"));
        assertTrue(ChatbotProductRepository.isDeviceCategory("TABLET"));
        assertFalse(ChatbotProductRepository.isDeviceCategory("PHU_KIEN"));
        assertFalse(ChatbotProductRepository.isDeviceCategory(null));
    }
}
