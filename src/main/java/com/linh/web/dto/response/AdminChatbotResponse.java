package com.linh.web.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminChatbotResponse {
    private String reply;
    private List<Stat> stats;
    private Table table;
    private Draft draft;
    private List<ChatbotLinkResponse> links;

    public record Stat(String label, String value) {
    }

    public record Table(List<String> columns, List<Row> rows) {
    }

    /** url (có thể null): trang quản lý của dòng này, gắn vào ô đầu tiên. */
    public record Row(List<String> cells, String url) {
    }

    /** Bản nháp mô tả sản phẩm, chưa được lưu vào database. */
    public record Draft(String summary, String description) {
    }
}
