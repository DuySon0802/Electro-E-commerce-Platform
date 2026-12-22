package com.linh.web.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Thẻ đơn hàng hiển thị trong chatbot khách hàng. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatbotOrderResponse {
    private Long id;
    private String status;
    private String statusLabel;
    private String createdDate;
    private Double totalPrice;
    private String itemSummary;
    private String detailUrl;
}
