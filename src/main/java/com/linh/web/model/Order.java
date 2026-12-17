package com.linh.web.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Date;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Order {
    private Long id;
    private Long userId;
    private Double totalPrice;
    private String status;
    private String recipientName;
    private String phone;
    private String address;
    /** COD | MOCK_CARD | BANK_TRANSFER */
    private String paymentMethod;
    /** Mã giao dịch thẻ hoặc nội dung chuyển khoản; null với COD. */
    private String transactionCode;
    private Date createdAt;
    private List<OrderItem> items;

    public static String paymentMethodLabel(String paymentMethod) {
        if (paymentMethod == null || paymentMethod.isBlank()) {
            return "Không xác định";
        }
        return switch (paymentMethod.trim().toUpperCase()) {
            case "COD" -> "Thanh toán khi nhận hàng";
            case "MOCK_CARD" -> "Thẻ thanh toán";
            case "BANK_TRANSFER" -> "Chuyển khoản ngân hàng";
            default -> paymentMethod;
        };
    }

    /** Dùng trong JSP: ${order.paymentMethodLabel} */
    public String getPaymentMethodLabel() {
        return paymentMethodLabel(paymentMethod);
    }
}
