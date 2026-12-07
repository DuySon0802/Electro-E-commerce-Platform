package com.linh.web.dto.request;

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
public class ChatbotSearchCriteria {
    private List<String> keywords;
    private String category;
    private String brand;
    private Double minPrice;
    private Double maxPrice;
    private Boolean hasPromotion;
    private String sortBy;
    private Integer limit;
}
