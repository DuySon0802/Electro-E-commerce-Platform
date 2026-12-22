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
public class ChatbotResponse {
    private String reply;
    private List<ChatbotProductCardResponse> products;
    private List<ChatbotOrderResponse> orders;
    private List<ChatbotLinkResponse> links;
}
