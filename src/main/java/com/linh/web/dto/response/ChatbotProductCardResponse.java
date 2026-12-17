package com.linh.web.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatbotProductCardResponse {
    private Long id;
    private String name;
    private String category;
    private String brand;
    private Double price;
    private Long promotion;
    private Double finalPrice;
    private Long quantity;
    private String imageUrl;
    private String detailUrl;
}
