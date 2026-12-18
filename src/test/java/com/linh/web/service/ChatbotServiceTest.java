package com.linh.web.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.linh.web.dto.request.ChatbotRequest;
import com.linh.web.dto.request.ChatbotRequest.ChatMessage;
import com.linh.web.dto.request.ChatbotSearchCriteria;
import com.linh.web.dto.response.ChatbotProductCardResponse;
import com.linh.web.dto.response.ChatbotResponse;
import com.linh.web.repository.ChatbotProductRepository;
import com.linh.web.repository.ChatbotProductRepository.ChatbotProductItem;
import com.linh.web.service.AIServiceGateway.AIServiceException;
import com.linh.web.service.AIServiceGateway.GeminiContent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatbotServiceTest {

    @Mock
    private ChatbotProductRepository productRepository;

    @Mock
    private AIServiceGateway aiGateway;

    private ChatbotService chatbotService;

    @BeforeEach
    void setUp() {
        chatbotService = new ChatbotService(productRepository, aiGateway, new ObjectMapper());
    }

    @Test
    void chatShouldRejectOutOfScopeWithoutQueryingDatabase() throws Exception {
        when(aiGateway.generateJsonContent(anyString(), anyList(), anyDouble(), any()))
                .thenReturn("""
                        {
                          "inScope": false,
                          "isGreetingOnly": false,
                          "keywords": [],
                          "category": null,
                          "brand": null,
                          "minPrice": null,
                          "maxPrice": null,
                          "hasPromotion": null,
                          "sortBy": null
                        }
                        """);

        ChatbotResponse response = chatbotService.chat(ChatbotRequest.builder()
                .message("Chỉ mình cách nấu phở bò")
                .build());

        assertEquals(ChatbotService.OUT_OF_SCOPE_REPLY, response.getReply());
        assertTrue(response.getProducts().isEmpty());
        verifyNoInteractions(productRepository);
        verify(aiGateway, times(1)).generateJsonContent(anyString(), anyList(), anyDouble(), any());
    }

    @Test
    void chatShouldReturnGreetingWhenOnlyGreeting() throws Exception {
        when(aiGateway.generateJsonContent(anyString(), anyList(), anyDouble(), any()))
                .thenReturn("""
                        {
                          "inScope": true,
                          "isGreetingOnly": true,
                          "keywords": [],
                          "category": null,
                          "brand": null,
                          "minPrice": null,
                          "maxPrice": null,
                          "hasPromotion": null,
                          "sortBy": null
                        }
                        """);

        ChatbotResponse response = chatbotService.chat(ChatbotRequest.builder()
                .message("Xin chào shop")
                .build());

        assertEquals(ChatbotService.GREETING_REPLY, response.getReply());
        assertTrue(response.getProducts().isEmpty());
        verifyNoInteractions(productRepository);
    }

    @Test
    void chatShouldQueryDatabaseAndWhitelistProductIdsFromGemini() throws Exception {
        when(aiGateway.generateJsonContent(anyString(), anyList(), anyDouble(), any()))
                .thenReturn("""
                        {
                          "inScope": true,
                          "isGreetingOnly": false,
                          "keywords": ["gaming"],
                          "category": "LAPTOP",
                          "brand": "ASUS",
                          "minPrice": null,
                          "maxPrice": 20000000,
                          "hasPromotion": true,
                          "sortBy": "price_asc"
                        }
                        """)
                .thenReturn("""
                        {
                          "reply": "Mình gợi ý bạn mẫu ASUS TUF đang giảm giá rất tốt trong tầm dưới 20 triệu.",
                          "productIds": [10, 999, 20, 10]
                        }
                        """);

        ChatbotProductItem item10 = ChatbotProductItem.builder()
                .card(ChatbotProductCardResponse.builder()
                        .id(10L)
                        .name("ASUS TUF Gaming F15")
                        .category("Máy Tính")
                        .brand("ASUS")
                        .price(21000000.0)
                        .promotion(10L)
                        .finalPrice(18900000.0)
                        .quantity(5L)
                        .imageUrl("https://cdn.example.com/tuf.png")
                        .detailUrl("products?id=10")
                        .build())
                .detail("Core i5, RTX 3050, RAM 16GB")
                .build();

        ChatbotProductItem item20 = ChatbotProductItem.builder()
                .card(ChatbotProductCardResponse.builder()
                        .id(20L)
                        .name("ASUS Vivobook 15")
                        .category("Máy Tính")
                        .brand("ASUS")
                        .price(15000000.0)
                        .promotion(5L)
                        .finalPrice(14250000.0)
                        .quantity(8L)
                        .imageUrl("https://cdn.example.com/vivo.png")
                        .detailUrl("products?id=20")
                        .build())
                .detail("Core i5, RAM 8GB, SSD 512GB")
                .build();

        when(productRepository.searchProducts(any(ChatbotSearchCriteria.class)))
                .thenReturn(List.of(item10, item20));

        ChatbotResponse response = chatbotService.chat(ChatbotRequest.builder()
                .message("Tư vấn máy tính xách tay ASUS gaming dưới 20 củ đang giảm giá")
                .build());

        ArgumentCaptor<ChatbotSearchCriteria> criteriaCaptor = ArgumentCaptor.forClass(ChatbotSearchCriteria.class);
        verify(productRepository).searchProducts(criteriaCaptor.capture());
        ChatbotSearchCriteria captured = criteriaCaptor.getValue();
        assertEquals("LAPTOP", captured.getCategory());
        assertEquals("ASUS", captured.getBrand());
        assertEquals(20000000.0, captured.getMaxPrice());
        assertEquals(Boolean.TRUE, captured.getHasPromotion());
        assertEquals(List.of("gaming"), captured.getKeywords());

        assertTrue(response.getReply().contains("ASUS TUF"));
        assertEquals(2, response.getProducts().size());
        assertEquals(10L, response.getProducts().get(0).getId());
        assertEquals("products?id=10", response.getProducts().get(0).getDetailUrl());
        assertEquals(20L, response.getProducts().get(1).getId());
    }

    @Test
    void chatShouldReturnNoProductFoundReplyWhenDbReturnsEmpty() throws Exception {
        when(aiGateway.generateJsonContent(anyString(), anyList(), anyDouble(), any()))
                .thenReturn("""
                        {
                          "inScope": true,
                          "isGreetingOnly": false,
                          "keywords": ["khongtontai"],
                          "category": "DIEN_THOAI",
                          "brand": null,
                          "minPrice": null,
                          "maxPrice": 100000,
                          "hasPromotion": null,
                          "sortBy": null
                        }
                        """);
        when(productRepository.searchProducts(any())).thenReturn(List.of());

        ChatbotResponse response = chatbotService.chat(ChatbotRequest.builder()
                .message("Tìm điện thoại dưới 100k")
                .build());

        assertEquals(ChatbotService.NO_PRODUCT_FOUND_REPLY, response.getReply());
        assertTrue(response.getProducts().isEmpty());
        verify(aiGateway, times(1)).generateJsonContent(anyString(), anyList(), anyDouble(), any());
    }

    @Test
    void chatShouldReturnFriendlyMessageOnSqlException() throws Exception {
        when(aiGateway.generateJsonContent(anyString(), anyList(), anyDouble(), any()))
                .thenReturn("""
                        {
                          "inScope": true,
                          "isGreetingOnly": false,
                          "keywords": ["iphone"],
                          "category": "DIEN_THOAI",
                          "brand": "Apple",
                          "minPrice": null,
                          "maxPrice": null,
                          "hasPromotion": null,
                          "sortBy": null
                        }
                        """);
        when(productRepository.searchProducts(any())).thenThrow(new SQLException("Connection refused"));

        ChatbotResponse response = chatbotService.chat(ChatbotRequest.builder()
                .message("Tư vấn iPhone")
                .build());

        assertEquals(ChatbotService.DB_ERROR_REPLY, response.getReply());
        assertTrue(response.getProducts().isEmpty());
    }

    @Test
    void chatShouldReturnFriendlyMessageWhenGeminiFailsOrMissingKey() throws Exception {
        when(aiGateway.generateJsonContent(anyString(), anyList(), anyDouble(), any()))
                .thenThrow(new AIServiceException("Missing GEMINI_API_KEY configuration"));

        ChatbotResponse response = chatbotService.chat(ChatbotRequest.builder()
                .message("Tư vấn laptop văn phòng")
                .build());

        assertEquals(ChatbotService.AI_ERROR_REPLY, response.getReply());
        assertFalse(response.getReply().contains("GEMINI_API_KEY"));
        assertTrue(response.getProducts().isEmpty());
    }

    @Test
    @SuppressWarnings("unchecked")
    void chatShouldNormalizeAndLimitConversationHistory() throws Exception {
        when(aiGateway.generateJsonContent(anyString(), anyList(), anyDouble(), any()))
                .thenReturn("""
                        {
                          "inScope": true,
                          "isGreetingOnly": true,
                          "keywords": [],
                          "category": null,
                          "brand": null,
                          "minPrice": null,
                          "maxPrice": null,
                          "hasPromotion": null,
                          "sortBy": null
                        }
                        """);

        List<ChatMessage> history = List.of(
                new ChatMessage("assistant", "Tin chào đầu nên bỏ qua nếu ở đầu"),
                new ChatMessage("user", "Mình cần mua laptop"),
                new ChatMessage("assistant", "Bạn cần tầm giá nào?")
        );

        chatbotService.chat(ChatbotRequest.builder()
                .message("Chào bạn")
                .history(history)
                .build());

        ArgumentCaptor<List<GeminiContent>> contentsCaptor = ArgumentCaptor.forClass(List.class);
        verify(aiGateway).generateJsonContent(anyString(), contentsCaptor.capture(), anyDouble(), any());
        List<GeminiContent> sent = contentsCaptor.getValue();
        assertEquals(3, sent.size());
        assertEquals("user", sent.get(0).role());
        assertEquals("Mình cần mua laptop", sent.get(0).text());
        assertEquals("model", sent.get(1).role());
        assertEquals("Bạn cần tầm giá nào?", sent.get(1).text());
        assertEquals("user", sent.get(2).role());
    }
}
