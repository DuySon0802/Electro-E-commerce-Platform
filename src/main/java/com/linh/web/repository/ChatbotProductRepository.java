package com.linh.web.repository;

import com.linh.web.dto.request.ChatbotSearchCriteria;
import com.linh.web.dto.response.ChatbotProductCardResponse;
import com.linh.web.model.Category;
import com.linh.web.util.JDBCUtils;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class ChatbotProductRepository {

    public static final int MAX_LIMIT = 8;
    private static final String FALLBACK_IMAGE_URL = "assets/img/fallback_product_img.jpg";
    private static final String EFFECTIVE_PRICE_EXPR = "(p.price * (100 - COALESCE(p.promotion, 0)) / 100.0)";

    private static final Map<String, List<String>> CATEGORY_ALIASES = Map.of(
            "DIEN_THOAI", List.of("dien_thoai", "điện thoại", "dien thoai", "phone"),
            "LAPTOP", List.of("laptop", "máy tính", "may tinh", "máy tính xách tay", "may tinh xach tay"),
            "TABLET", List.of("tablet", "máy tính bảng", "may tinh bang"),
            "PHU_KIEN", List.of("phu_kien", "phụ kiện", "phu kien"),
            "KHAC", List.of("khac", "khác")
    );

    /**
     * Tiền tố tên phụ kiện (có dấu cách ở cuối để không khớp nhầm như "OPPO" với "ốp" khi collation bỏ dấu).
     * Dữ liệu hiện có ốp lưng/cáp... nằm trong danh mục điện thoại nên cần đẩy xuống khi khách hỏi thiết bị.
     */
    static final List<String> ACCESSORY_NAME_PREFIXES = List.of(
            "ốp lưng ", "ốp ", "bao da ", "miếng dán ", "dán màn hình ", "kính cường lực ", "cáp ",
            "củ sạc ", "sạc ", "adapter ", "giá đỡ ", "dây đeo ", "bút ", "túi ", "balo ");

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatbotProductItem {
        private ChatbotProductCardResponse card;
        private String summary;
        private String description;
        private String detail;
    }

    public List<ChatbotProductItem> searchProducts(ChatbotSearchCriteria criteria) throws SQLException {
        ChatbotSearchCriteria effective = criteria != null ? criteria : new ChatbotSearchCriteria();
        List<String> keywords = normalizeKeywords(effective.getKeywords());
        int limit = normalizeLimit(effective.getLimit());

        List<ChatbotProductItem> strictMatches = executeSearch(effective, keywords, true, limit);
        if (!strictMatches.isEmpty() || keywords.size() <= 1) {
            return strictMatches;
        }

        // Fallback to OR across keywords when multi-word AND yields no results, keeping all hard filters intact.
        return executeSearch(effective, keywords, false, limit);
    }

    private List<ChatbotProductItem> executeSearch(ChatbotSearchCriteria criteria,
                                                   List<String> keywords,
                                                   boolean matchAllKeywords,
                                                   int limit) throws SQLException {
        StringBuilder sql = new StringBuilder("""
                SELECT p.id, p.name, p.category, p.brand, p.price, p.promotion, p.quantity,
                       p.summary, p.description, p.detail,
                       %s AS final_price,
                       (SELECT pi.image_url
                        FROM product_images pi
                        WHERE pi.product_id = p.id
                        ORDER BY pi.id ASC
                        LIMIT 1) AS primary_image_url
                FROM products p
                WHERE p.deleted = 0 AND p.quantity > 0
                """.formatted(EFFECTIVE_PRICE_EXPR));

        List<Object> params = new ArrayList<>();
        appendCategoryFilter(sql, params, criteria.getCategory());
        appendBrandFilter(sql, params, criteria.getBrand());
        appendPriceAndPromotionFilters(sql, params, criteria);
        appendKeywordFilter(sql, params, keywords, matchAllKeywords);
        appendOrderByClause(sql, params, criteria.getSortBy(), keywords, criteria.getCategory());

        sql.append(" LIMIT ?");
        params.add(limit);

        List<ChatbotProductItem> results = new ArrayList<>();
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                statement.setObject(i + 1, params.get(i));
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    results.add(mapRow(resultSet));
                }
            }
        }
        return results;
    }

    protected Connection openConnection() throws SQLException {
        try {
            return JDBCUtils.getConnection();
        } catch (RuntimeException ex) {
            if (ex.getCause() instanceof SQLException sqlEx) {
                throw sqlEx;
            }
            throw new SQLException("Không thể mở kết nối cơ sở dữ liệu sản phẩm.", ex);
        }
    }

    private void appendCategoryFilter(StringBuilder sql, List<Object> params, String rawCategory) {
        if (rawCategory == null || rawCategory.isBlank()) {
            return;
        }
        List<String> candidates = resolveCategoryCandidates(rawCategory);
        if (candidates.isEmpty()) {
            return;
        }
        String placeholders = String.join(", ", Collections.nCopies(candidates.size(), "?"));
        sql.append(" AND LOWER(TRIM(p.category)) IN (").append(placeholders).append(")");
        params.addAll(candidates);
    }

    private void appendBrandFilter(StringBuilder sql, List<Object> params, String brand) {
        if (brand == null || brand.isBlank()) {
            return;
        }
        String likePattern = "%" + escapeLike(brand.trim().toLowerCase(Locale.ROOT)) + "%";
        sql.append(" AND LOWER(TRIM(COALESCE(p.brand, ''))) LIKE ? ESCAPE '!'");
        params.add(likePattern);
    }

    private void appendPriceAndPromotionFilters(StringBuilder sql,
                                                List<Object> params,
                                                ChatbotSearchCriteria criteria) {
        if (Boolean.TRUE.equals(criteria.getHasPromotion())) {
            sql.append(" AND COALESCE(p.promotion, 0) > 0");
        }
        if (criteria.getMinPrice() != null) {
            sql.append(" AND p.price IS NOT NULL AND ").append(EFFECTIVE_PRICE_EXPR).append(" >= ?");
            params.add(criteria.getMinPrice());
        }
        if (criteria.getMaxPrice() != null) {
            sql.append(" AND p.price IS NOT NULL AND ").append(EFFECTIVE_PRICE_EXPR).append(" <= ?");
            params.add(criteria.getMaxPrice());
        }
    }

    private void appendKeywordFilter(StringBuilder sql,
                                     List<Object> params,
                                     List<String> keywords,
                                     boolean matchAllKeywords) {
        if (keywords.isEmpty()) {
            return;
        }
        String joiner = matchAllKeywords ? " AND " : " OR ";
        sql.append(" AND (");
        for (int i = 0; i < keywords.size(); i++) {
            if (i > 0) {
                sql.append(joiner);
            }
            String likePattern = "%" + escapeLike(keywords.get(i)) + "%";
            sql.append("(LOWER(COALESCE(p.name, '')) LIKE ? ESCAPE '!'")
               .append(" OR LOWER(COALESCE(p.brand, '')) LIKE ? ESCAPE '!'")
               .append(" OR LOWER(COALESCE(p.summary, '')) LIKE ? ESCAPE '!'")
               .append(" OR LOWER(COALESCE(p.description, '')) LIKE ? ESCAPE '!'")
               .append(" OR LOWER(COALESCE(p.detail, '')) LIKE ? ESCAPE '!')");
            for (int j = 0; j < 5; j++) {
                params.add(likePattern);
            }
        }
        sql.append(")");
    }

    /**
     * Thứ tự ưu tiên: (1) từ khóa nằm trong TÊN sản phẩm trước khớp ở mô tả; (2) với danh mục thiết bị,
     * đẩy phụ kiện bị xếp nhầm danh mục (ốp lưng, cáp, sạc...) xuống cuối; (3) tiêu chí sắp xếp khách yêu cầu.
     */
    private void appendOrderByClause(StringBuilder sql,
                                     List<Object> params,
                                     String sortBy,
                                     List<String> keywords,
                                     String rawCategory) {
        List<String> orderParts = new ArrayList<>();
        if (!keywords.isEmpty()) {
            StringBuilder nameMatch = new StringBuilder("CASE WHEN ");
            for (int i = 0; i < keywords.size(); i++) {
                if (i > 0) {
                    nameMatch.append(" OR ");
                }
                nameMatch.append("LOWER(COALESCE(p.name, '')) LIKE ? ESCAPE '!'");
                params.add("%" + escapeLike(keywords.get(i)) + "%");
            }
            nameMatch.append(" THEN 0 ELSE 1 END");
            orderParts.add(nameMatch.toString());
        }
        if (isDeviceCategory(rawCategory)) {
            StringBuilder accessoryLast = new StringBuilder("CASE WHEN ");
            for (int i = 0; i < ACCESSORY_NAME_PREFIXES.size(); i++) {
                if (i > 0) {
                    accessoryLast.append(" OR ");
                }
                accessoryLast.append("LOWER(COALESCE(p.name, '')) LIKE ?");
                params.add(ACCESSORY_NAME_PREFIXES.get(i) + "%");
            }
            accessoryLast.append(" THEN 1 ELSE 0 END");
            orderParts.add(accessoryLast.toString());
        }

        String normalized = sortBy == null ? "" : sortBy.trim().toLowerCase(Locale.ROOT);
        switch (normalized) {
            case "price_asc" -> orderParts.add(EFFECTIVE_PRICE_EXPR + " ASC, p.created_at DESC");
            case "price_desc" -> orderParts.add(EFFECTIVE_PRICE_EXPR + " DESC, p.created_at DESC");
            case "promotion_desc" -> orderParts.add("COALESCE(p.promotion, 0) DESC, p.created_at DESC");
            default -> orderParts.add("COALESCE(p.promotion, 0) DESC, p.created_at DESC, p.id DESC");
        }
        sql.append(" ORDER BY ").append(String.join(", ", orderParts));
    }

    /** Tên sản phẩm có phải phụ kiện (ốp lưng, cáp, sạc...) không, dựa trên tiền tố tên. */
    public static boolean looksLikeAccessory(String productName) {
        if (productName == null) {
            return false;
        }
        String lower = productName.trim().toLowerCase(Locale.ROOT) + " ";
        for (String prefix : ACCESSORY_NAME_PREFIXES) {
            if (lower.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isAccessoryCategory(String rawCategory) {
        return rawCategory != null && !rawCategory.isBlank()
                && resolveCategoryCandidates(rawCategory).equals(CATEGORY_ALIASES.get("PHU_KIEN"));
    }

    public static boolean isDeviceCategory(String rawCategory) {
        if (rawCategory == null || rawCategory.isBlank()) {
            return false;
        }
        List<String> candidates = resolveCategoryCandidates(rawCategory);
        return candidates.equals(CATEGORY_ALIASES.get("DIEN_THOAI"))
                || candidates.equals(CATEGORY_ALIASES.get("LAPTOP"))
                || candidates.equals(CATEGORY_ALIASES.get("TABLET"));
    }

    private ChatbotProductItem mapRow(ResultSet resultSet) throws SQLException {
        Long id = resultSet.getLong("id");
        Double price = getNullableDouble(resultSet, "price");
        Long promotion = resultSet.getLong("promotion");
        if (resultSet.wasNull()) {
            promotion = 0L;
        }
        Double finalPrice = getNullableDouble(resultSet, "final_price");
        if (finalPrice == null && price != null) {
            finalPrice = price * (100.0 - promotion) / 100.0;
        }

        String rawImageUrl = resultSet.getString("primary_image_url");
        String imageUrl = (rawImageUrl != null && !rawImageUrl.isBlank()) ? rawImageUrl.trim() : FALLBACK_IMAGE_URL;
        String rawCategory = resultSet.getString("category");

        ChatbotProductCardResponse card = ChatbotProductCardResponse.builder()
                .id(id)
                .name(resultSet.getString("name"))
                .category(Category.getNameByCode(rawCategory))
                .brand(resultSet.getString("brand"))
                .price(price)
                .promotion(promotion)
                .finalPrice(finalPrice)
                .quantity(resultSet.getLong("quantity"))
                .imageUrl(imageUrl)
                .detailUrl("products?id=" + id)
                .build();

        return ChatbotProductItem.builder()
                .card(card)
                .summary(resultSet.getString("summary"))
                .description(resultSet.getString("description"))
                .detail(resultSet.getString("detail"))
                .build();
    }

    private Double getNullableDouble(ResultSet rs, String column) throws SQLException {
        double value = rs.getDouble(column);
        return rs.wasNull() ? null : value;
    }

    private int normalizeLimit(Integer requestedLimit) {
        if (requestedLimit == null || requestedLimit <= 0) {
            return MAX_LIMIT;
        }
        return Math.min(requestedLimit, MAX_LIMIT);
    }

    private List<String> normalizeKeywords(List<String> rawKeywords) {
        if (rawKeywords == null || rawKeywords.isEmpty()) {
            return List.of();
        }
        Set<String> unique = new LinkedHashSet<>();
        for (String keyword : rawKeywords) {
            if (keyword != null) {
                String trimmed = keyword.trim().toLowerCase(Locale.ROOT);
                if (!trimmed.isEmpty() && unique.size() < 6) {
                    unique.add(trimmed);
                }
            }
        }
        return new ArrayList<>(unique);
    }

    static List<String> resolveCategoryCandidates(String rawCategory) {
        String normalized = rawCategory.trim().toLowerCase(Locale.ROOT);
        for (Map.Entry<String, List<String>> entry : CATEGORY_ALIASES.entrySet()) {
            if (entry.getKey().toLowerCase(Locale.ROOT).equals(normalized)
                    || entry.getValue().contains(normalized)) {
                return entry.getValue();
            }
        }
        return List.of(normalized);
    }

    static String escapeLike(String value) {
        return value
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
    }
}
