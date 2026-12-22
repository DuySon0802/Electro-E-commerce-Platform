package com.linh.web.repository;

import com.linh.web.util.JDBCUtils;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Số liệu cho trợ lý quản trị (chỉ đọc). Ném SQLException thay vì trả 0 / danh sách rỗng
 * để trợ lý không báo nhầm "doanh thu 0đ" khi database lỗi.
 */
public class AdminChatbotRepository {

    /** Đơn được tính doanh thu, giống trang Thống kê (DashboardRepository). */
    private static final String REVENUE_STATUSES = "('PAID','SHIPPED','COMPLETED')";

    public record RevenueTotals(long orderCount, double revenue, long productsSold) {
    }

    public record RevenueRow(String period, long orderCount, double revenue) {
    }

    public record StatusTotals(long orderCount, double totalAmount) {
    }

    public record PendingOrder(long id, LocalDateTime createdAt, double totalPrice, long productCount) {
    }

    public record StockCounts(long outOfStock, long lowStock) {
    }

    public record StockRow(long id, String name, long quantity) {
    }

    public record TopProduct(long id, String name, long quantitySold, double revenue) {
    }

    public record ProductInfo(long id, String name, String category, String brand,
                              String summary, String description, String detail) {
    }

    /** from / to = null nghĩa là không giới hạn; to tính cả ngày cuối. */
    public RevenueTotals sumRevenue(LocalDate from, LocalDate to) throws SQLException {
        List<Object> params = new ArrayList<>();
        String sql = """
                SELECT COUNT(*) AS order_count,
                       COALESCE(SUM(o.total_price), 0) AS revenue,
                       COALESCE(SUM((SELECT SUM(oi.quantity) FROM order_items oi WHERE oi.order_id = o.id)), 0) AS products_sold
                FROM orders o
                WHERE o.status IN\s""" + REVENUE_STATUSES + dateFilter(from, to, params);
        return query(sql, params, rs -> new RevenueTotals(
                rs.getLong("order_count"), rs.getDouble("revenue"), rs.getLong("products_sold"))).get(0);
    }

    /** Doanh thu theo ngày hoặc theo tháng, kỳ mới nhất trước; chỉ gồm các kỳ có đơn. */
    public List<RevenueRow> findRevenueRows(LocalDate from, LocalDate to, boolean byMonth, int limit) throws SQLException {
        List<Object> params = new ArrayList<>();
        String sql = "SELECT DATE_FORMAT(o.created_at, '" + (byMonth ? "%m/%Y" : "%d/%m/%Y") + "') AS period,"
                + " COUNT(*) AS order_count, COALESCE(SUM(o.total_price), 0) AS revenue"
                + " FROM orders o WHERE o.status IN " + REVENUE_STATUSES + dateFilter(from, to, params)
                + " GROUP BY period ORDER BY MAX(o.created_at) DESC LIMIT ?";
        params.add(limit);
        return query(sql, params, rs -> new RevenueRow(
                rs.getString("period"), rs.getLong("order_count"), rs.getDouble("revenue")));
    }

    public Map<String, StatusTotals> totalsByStatus() throws SQLException {
        Map<String, StatusTotals> totals = new LinkedHashMap<>();
        query("SELECT status, COUNT(*) AS order_count, COALESCE(SUM(total_price), 0) AS amount FROM orders GROUP BY status",
                List.of(), rs -> totals.put(rs.getString("status"),
                        new StatusTotals(rs.getLong("order_count"), rs.getDouble("amount"))));
        return totals;
    }

    /** Đơn PENDING, đơn chờ lâu nhất trước. */
    public List<PendingOrder> findPendingOrders(int limit) throws SQLException {
        return query("""
                SELECT o.id, o.created_at, o.total_price,
                       COALESCE((SELECT SUM(oi.quantity) FROM order_items oi WHERE oi.order_id = o.id), 0) AS product_count
                FROM orders o
                WHERE o.status = 'PENDING'
                ORDER BY o.created_at ASC, o.id ASC
                LIMIT ?
                """, List.of(limit), rs -> new PendingOrder(rs.getLong("id"),
                rs.getObject("created_at", LocalDateTime.class), rs.getDouble("total_price"), rs.getLong("product_count")));
    }

    public StockCounts countStock(int threshold) throws SQLException {
        return query("""
                SELECT COALESCE(SUM(COALESCE(quantity, 0) = 0), 0) AS out_of_stock,
                       COALESCE(SUM(quantity > 0 AND quantity <= ?), 0) AS low_stock
                FROM products
                WHERE deleted = 0
                """, List.of(threshold), rs -> new StockCounts(rs.getLong("out_of_stock"), rs.getLong("low_stock"))).get(0);
    }

    public List<StockRow> findLowStock(int threshold, int limit) throws SQLException {
        return query("""
                SELECT id, name, COALESCE(quantity, 0) AS stock
                FROM products
                WHERE deleted = 0 AND COALESCE(quantity, 0) <= ?
                ORDER BY stock ASC, name ASC
                LIMIT ?
                """, List.of(threshold, limit),
                rs -> new StockRow(rs.getLong("id"), rs.getString("name"), rs.getLong("stock")));
    }

    public List<TopProduct> findTopProducts(LocalDate from, LocalDate to, int limit) throws SQLException {
        List<Object> params = new ArrayList<>();
        String sql = """
                SELECT p.id, p.name, SUM(oi.quantity) AS quantity_sold, SUM(oi.price * oi.quantity) AS revenue
                FROM order_items oi
                JOIN orders o ON o.id = oi.order_id
                JOIN products p ON p.id = oi.product_id
                WHERE o.status IN\s""" + REVENUE_STATUSES + dateFilter(from, to, params)
                + " GROUP BY p.id, p.name ORDER BY quantity_sold DESC, revenue DESC, p.id ASC LIMIT ?";
        params.add(limit);
        return query(sql, params, rs -> new TopProduct(
                rs.getLong("id"), rs.getString("name"), rs.getLong("quantity_sold"), rs.getDouble("revenue")));
    }

    public ProductInfo findProductById(long id) throws SQLException {
        List<ProductInfo> found = query(PRODUCT_SQL + " AND id = ?", List.of(id), AdminChatbotRepository::mapProduct);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Tên phải chứa mọi từ trong {@code name}; ưu tiên cùng loại (thiết bị / phụ kiện) rồi tới tên ngắn nhất. */
    public ProductInfo findProductByName(String name) throws SQLException {
        StringBuilder sql = new StringBuilder(PRODUCT_SQL);
        List<Object> params = new ArrayList<>();
        for (String word : name.trim().split("\\s+")) {
            sql.append(" AND name LIKE ?");
            params.add("%" + word.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%");
        }
        sql.append(" ORDER BY CHAR_LENGTH(name) ASC, id ASC LIMIT 50");
        List<ProductInfo> found = query(sql.toString(), params, AdminChatbotRepository::mapProduct);
        boolean accessory = ChatbotProductRepository.looksLikeAccessory(name);
        return found.stream()
                .filter(p -> ChatbotProductRepository.looksLikeAccessory(p.name()) == accessory)
                .findFirst()
                .orElse(found.isEmpty() ? null : found.get(0));
    }

    private static final String PRODUCT_SQL =
            "SELECT id, name, category, brand, summary, description, detail FROM products WHERE deleted = 0";

    private static ProductInfo mapProduct(ResultSet rs) throws SQLException {
        return new ProductInfo(rs.getLong("id"), rs.getString("name"), rs.getString("category"), rs.getString("brand"),
                rs.getString("summary"), rs.getString("description"), rs.getString("detail"));
    }

    /** Dùng LocalDateTime (không phải Timestamp) để driver không đổi múi giờ, mốc ngày khớp với giờ lưu trong database. */
    private static String dateFilter(LocalDate from, LocalDate to, List<Object> params) {
        String sql = "";
        if (from != null) {
            sql += " AND o.created_at >= ?";
            params.add(from.atStartOfDay());
        }
        if (to != null) {
            sql += " AND o.created_at < ?";
            params.add(to.plusDays(1).atStartOfDay());
        }
        return sql;
    }

    private interface RowMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    private static <T> List<T> query(String sql, List<Object> params, RowMapper<T> mapper) throws SQLException {
        List<T> rows = new ArrayList<>();
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < params.size(); i++) {
                statement.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    rows.add(mapper.map(rs));
                }
            }
        }
        return rows;
    }

    private static Connection openConnection() throws SQLException {
        try {
            return JDBCUtils.getConnection();
        } catch (RuntimeException e) {
            throw e.getCause() instanceof SQLException sql ? sql : new SQLException("Cannot open connection", e);
        }
    }
}
