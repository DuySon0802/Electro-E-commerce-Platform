package com.linh.web.repository;

import com.linh.web.util.JDBCUtils;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tra đơn hàng cho chatbot khách hàng. Mọi truy vấn đều bắt buộc có user_id của người đang đăng nhập.
 * Khác OrderRepository: ném SQLException để chatbot phân biệt được "không có đơn" với "lỗi database".
 */
public class ChatbotOrderRepository {

    public record OrderSummary(Long id, String status, Double totalPrice, LocalDateTime createdAt, List<String> items) {
    }

    /**
     * @param orderId null = lấy các đơn gần nhất
     * @param status  null = mọi trạng thái
     */
    public List<OrderSummary> findOrders(long userId, Long orderId, String status, int limit) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT id, status, total_price, created_at FROM orders WHERE user_id = ?");
        List<Object> params = new ArrayList<>();
        params.add(userId);
        if (orderId != null) {
            sql.append(" AND id = ?");
            params.add(orderId);
        }
        if (status != null) {
            sql.append(" AND status = ?");
            params.add(status);
        }
        sql.append(" ORDER BY created_at DESC, id DESC LIMIT ?");
        params.add(Math.max(limit, 1));

        Map<Long, OrderSummary> orders = new LinkedHashMap<>();
        try (Connection connection = openConnection()) {
            try (PreparedStatement statement = connection.prepareStatement(sql.toString())) {
                bind(statement, params);
                try (ResultSet rs = statement.executeQuery()) {
                    while (rs.next()) {
                        long id = rs.getLong("id");
                        orders.put(id, new OrderSummary(id, rs.getString("status"), rs.getDouble("total_price"),
                                rs.getObject("created_at", LocalDateTime.class), new ArrayList<>()));
                    }
                }
            }
            if (!orders.isEmpty()) {
                loadItems(connection, orders);
            }
        }
        return new ArrayList<>(orders.values());
    }

    private void loadItems(Connection connection, Map<Long, OrderSummary> orders) throws SQLException {
        String placeholders = String.join(",", java.util.Collections.nCopies(orders.size(), "?"));
        String sql = "SELECT oi.order_id, oi.quantity, p.name FROM order_items oi JOIN products p ON p.id = oi.product_id"
                + " WHERE oi.order_id IN (" + placeholders + ") ORDER BY oi.id ASC";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, new ArrayList<>(orders.keySet()));
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    orders.get(rs.getLong("order_id")).items()
                            .add(rs.getString("name") + " x" + rs.getLong("quantity"));
                }
            }
        }
    }

    private static void bind(PreparedStatement statement, List<?> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            statement.setObject(i + 1, params.get(i));
        }
    }

    private static Connection openConnection() throws SQLException {
        try {
            return JDBCUtils.getConnection();
        } catch (RuntimeException e) {
            throw e.getCause() instanceof SQLException sql ? sql : new SQLException("Cannot open connection", e);
        }
    }
}
