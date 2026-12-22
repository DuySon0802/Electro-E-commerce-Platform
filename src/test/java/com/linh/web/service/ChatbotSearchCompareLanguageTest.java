package com.linh.web.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.linh.web.dto.request.ChatbotRequest;
import com.linh.web.dto.request.ChatbotSearchCriteria;
import com.linh.web.dto.response.ChatbotProductCardResponse;
import com.linh.web.dto.response.ChatbotResponse;
import com.linh.web.repository.ChatbotProductRepository;
import com.linh.web.repository.ChatbotProductRepository.ChatbotProductItem;
import com.linh.web.service.AIServiceGateway.AIServiceException;
import com.linh.web.service.AIServiceGateway.GeminiContent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Tìm kiếm nới lỏng, so sánh sản phẩm và xử lý ngôn ngữ của ChatbotService. */
class ChatbotSearchCompareLanguageTest {

    private ChatbotProductRepository repository;
    private AIServiceGateway gateway;
    private ChatbotService service;

    @BeforeEach
    void setUp() {
        repository = mock(ChatbotProductRepository.class);
        gateway = mock(AIServiceGateway.class);
        service = new ChatbotService(repository, gateway, new ObjectMapper());
    }

    private static ChatbotProductItem item(long id, String name, String detail) {
        return ChatbotProductItem.builder()
                .card(ChatbotProductCardResponse.builder()
                        .id(id).name(name).category("Máy Tính").brand("ASUS")
                        .price(10_000_000d).promotion(0L).finalPrice(10_000_000d)
                        .quantity(5L).imageUrl("x.png").detailUrl("products?id=" + id).build())
                .detail(detail)
                .build();
    }

    private void intentReturns(String intentJson, String... answers) throws AIServiceException {
        var stub = when(gateway.generateJsonContent(anyString(), anyList(), anyDouble(), any())).thenReturn(intentJson);
        for (String answer : answers) {
            stub = stub.thenReturn(answer);
        }
    }

    // ---------------- Giá thay đổi giữa hai lượt hỏi ----------------

    private static ChatbotProductItem priced(long id, String name, double finalPrice) {
        ChatbotProductItem item = item(id, name, "RAM 16GB");
        item.getCard().setFinalPrice(finalPrice);
        return item;
    }

    private List<GeminiContent> askAgainAfterPriceChange(String message) throws Exception {
        lastResponse = service.chat(ChatbotRequest.builder().message(message).history(List.of(
                new ChatbotRequest.ChatMessage("user", "laptop V16 dưới 20 triệu"),
                new ChatbotRequest.ChatMessage("assistant", "V16 A giá 18.990.000₫, V16 B giá 12 triệu"))).build());
        ArgumentCaptor<List<GeminiContent>> contents = ArgumentCaptor.captor();
        verify(gateway, times(2)).generateJsonContent(anyString(), contents.capture(), anyDouble(), any());
        return contents.getAllValues().get(1);
    }

    private ChatbotResponse lastResponse;

    @Test
    void namedProductNowOverBudgetIsNotOfferedAnymore() throws Exception {
        intentReturns("""
                {"inScope":true,"intentType":"product_info","language":"vi","productNames":["V16 A","V16 B"],
                 "keywords":[],"category":"LAPTOP","maxPrice":20000000}
                """, "{\"reply\":\"V16 B còn trong tầm giá\",\"productIds\":[1,2]}");
        when(repository.searchProducts(any())).thenReturn(
                List.of(priced(1, "V16 A", 27_389_000)), List.of(priced(2, "V16 B", 12_149_500)));

        List<GeminiContent> answerInput = askAgainAfterPriceChange("2 máy đó còn dưới 20 triệu không");

        assertEquals(List.of(2L), lastResponse.getProducts().stream().map(ChatbotProductCardResponse::getId).toList());
        String prompt = answerInput.get(answerInput.size() - 1).text();
        assertTrue(prompt.contains("V16 A (giá hiện tại 27.389.000₫)"));
        assertFalse(prompt.contains("- ID: 1 "));
        assertEquals("V16 A giá [giá cũ], V16 B giá [giá cũ]", answerInput.get(1).text());
    }

    @Test
    void generalSearchDoesNotSendOldAnswerToAi() throws Exception {
        intentReturns("""
                {"inScope":true,"intentType":"search","language":"vi","productNames":[],
                 "keywords":[],"category":"LAPTOP","maxPrice":20000000}
                """, "{\"reply\":\"Có V16 B\",\"productIds\":[2]}");
        when(repository.searchProducts(any())).thenReturn(List.of(priced(2, "V16 B", 12_149_500)));

        List<GeminiContent> answerInput = askAgainAfterPriceChange("laptop dưới 20 triệu");

        assertTrue(answerInput.stream().noneMatch(c -> c.text().contains("V16 A")));
    }

    // ---------------- Tìm kiếm ----------------

    @Test
    void genericKeywordsAreDroppedSoCategoryAndPriceDecide() throws Exception {
        intentReturns("""
                {"inScope":true,"intentType":"search","language":"en","productNames":[],
                 "keywords":["smartphone","Phone","5G"],"category":"DIEN_THOAI","maxPrice":10000000}
                """, "{\"reply\":\"Here are some phones\",\"productIds\":[1]}");
        when(repository.searchProducts(any())).thenReturn(List.of(item(1, "Galaxy A56", "5G")));

        service.chat(ChatbotRequest.builder().message("recommend a 5G phone under 10 million VND").build());

        ArgumentCaptor<ChatbotSearchCriteria> captor = ArgumentCaptor.forClass(ChatbotSearchCriteria.class);
        verify(repository).searchProducts(captor.capture());
        assertEquals(List.of("5G"), captor.getValue().getKeywords());
        assertEquals("DIEN_THOAI", captor.getValue().getCategory());
        assertEquals(10_000_000d, captor.getValue().getMaxPrice());
    }

    @Test
    void emptyKeywordSearchIsRelaxedKeepingHardFiltersAndAiIsTold() throws Exception {
        intentReturns("""
                {"inScope":true,"intentType":"search","language":"vi","productNames":[],
                 "keywords":["mỏng nhẹ"],"category":"LAPTOP","brand":"Asus"}
                """, "{\"reply\":\"Chưa có mẫu ghi rõ mỏng nhẹ, đây là lựa chọn gần nhất\",\"productIds\":[55]}");
        when(repository.searchProducts(any()))
                .thenReturn(List.of())
                .thenReturn(List.of(item(55, "Laptop ASUS Vivobook S14", "1.4kg")));

        ChatbotResponse response = service.chat(ChatbotRequest.builder().message("laptop Asus mỏng nhẹ").build());

        ArgumentCaptor<ChatbotSearchCriteria> captor = ArgumentCaptor.forClass(ChatbotSearchCriteria.class);
        verify(repository, times(2)).searchProducts(captor.capture());
        ChatbotSearchCriteria relaxed = captor.getAllValues().get(1);
        assertTrue(relaxed.getKeywords().isEmpty());
        assertEquals("LAPTOP", relaxed.getCategory());
        assertEquals("Asus", relaxed.getBrand());

        assertEquals(1, response.getProducts().size());
        assertTrue(lastUserContent(2).contains("Kết quả gần đúng"));
    }

    @Test
    void noRelaxationWithoutHardFilter() throws Exception {
        intentReturns("""
                {"inScope":true,"intentType":"search","keywords":["xyz"],"category":null}
                """);
        when(repository.searchProducts(any())).thenReturn(List.of());

        ChatbotResponse response = service.chat(ChatbotRequest.builder().message("tìm xyz").build());

        assertEquals(ChatbotService.NO_PRODUCT_FOUND_REPLY, response.getReply());
        verify(repository, times(1)).searchProducts(any());
    }

    // ---------------- So sánh ----------------

    @Test
    void compareSearchesEachProductSeparatelyAndUsesComparePrompt() throws Exception {
        intentReturns("""
                {"inScope":true,"intentType":"compare","language":"vi",
                 "productNames":["Vivobook S14","Vivobook 14"],"keywords":["so sánh","Vivobook S14"],
                 "category":"LAPTOP","brand":"ASUS"}
                """, "{\"reply\":\"- Giá: S14 (ID 56) đắt hơn\",\"productIds\":[56,117]}");
        when(repository.searchProducts(argThat(c -> c != null && c.getKeywords().contains("Vivobook S14"))))
                .thenReturn(List.of(item(56, "Laptop ASUS Vivobook S14", "Core i5 13500H, RAM 16GB, pin 70Wh " + "x".repeat(800))));
        when(repository.searchProducts(argThat(c -> c != null && c.getKeywords().contains("Vivobook 14"))))
                .thenReturn(List.of(item(117, "Laptop ASUS Vivobook 14", "Core i3, RAM 8GB")));

        ChatbotResponse response = service.chat(
                ChatbotRequest.builder().message("so sánh Vivobook S14 và Vivobook 14").build());

        ArgumentCaptor<ChatbotSearchCriteria> captor = ArgumentCaptor.forClass(ChatbotSearchCriteria.class);
        verify(repository, times(2)).searchProducts(captor.capture());
        for (ChatbotSearchCriteria c : captor.getAllValues()) {
            assertEquals(1, c.getKeywords().size());
            assertNull(c.getBrand(), "So sánh không khóa theo một hãng");
            assertEquals(ChatbotService.MAX_MATCHES_PER_TARGET, c.getLimit());
        }

        ArgumentCaptor<String> system = ArgumentCaptor.forClass(String.class);
        verify(gateway, times(2)).generateJsonContent(system.capture(), anyList(), anyDouble(), any());
        assertTrue(system.getAllValues().get(1).contains("chuyên gia so sánh"));
        assertTrue(lastUserContent(2).length() > 1000, "Thông số khi so sánh không bị cắt còn 420 ký tự");

        assertEquals(List.of(56L, 117L), response.getProducts().stream().map(ChatbotProductCardResponse::getId).toList());
        assertFalse(response.getReply().contains("ID"), "Mã ID nội bộ phải bị loại khỏi câu trả lời");
    }

    @Test
    void compareTellsAiWhichProductIsMissing() throws Exception {
        intentReturns("""
                {"inScope":true,"intentType":"compare","productNames":["iPhone 15","Galaxy S24"],"category":"DIEN_THOAI"}
                """, "{\"reply\":\"Cửa hàng không có Galaxy S24\",\"productIds\":[9]}");
        when(repository.searchProducts(argThat(c -> c != null && c.getKeywords().contains("iPhone 15"))))
                .thenReturn(List.of(item(9, "iPhone 15 128GB", "A16")));
        when(repository.searchProducts(argThat(c -> c != null && c.getKeywords().contains("Galaxy S24"))))
                .thenReturn(List.of());

        service.chat(ChatbotRequest.builder().message("so sánh iPhone 15 và Galaxy S24").build());

        String prompt = lastUserContent(2);
        assertTrue(prompt.contains("KHÔNG có trong kho"));
        assertTrue(prompt.contains("Galaxy S24"));
        // Galaxy S24: thử theo danh mục rồi thử lại không danh mục
        verify(repository, times(3)).searchProducts(any());
    }

    @Test
    void compareIgnoresAccessoriesEvenWhenAiGivesNoCategory() throws Exception {
        intentReturns("""
                {"inScope":true,"intentType":"compare","productNames":["iPhone 15","Galaxy S24"],"category":null}
                """);
        when(repository.searchProducts(argThat(c -> c != null && c.getKeywords().contains("iPhone 15"))))
                .thenReturn(List.of(item(258, "Ốp lưng iPhone 15 Likgus PU Clear", "TPU")));

        ChatbotResponse response = service.chat(ChatbotRequest.builder().message("so sánh iPhone 15 và Galaxy S24").build());

        assertEquals(String.format(ChatbotService.COMPARE_NOT_FOUND_REPLY, "iPhone 15, Galaxy S24"), response.getReply());
    }

    @Test
    void accessoriesAreKeptWhenCustomerComparesAccessories() throws Exception {
        intentReturns("""
                {"inScope":true,"intentType":"compare","productNames":["Ốp lưng iPhone 15 Likgus","Ốp lưng iPhone 15 Araree"],"category":"PHU_KIEN"}
                """, "{\"reply\":\"So sánh hai ốp lưng\",\"productIds\":[258,21]}");
        when(repository.searchProducts(argThat(c -> c != null && c.getKeywords().contains("Ốp lưng iPhone 15 Likgus"))))
                .thenReturn(List.of(item(258, "Ốp lưng iPhone 15 Likgus PU Clear", "TPU")));
        when(repository.searchProducts(argThat(c -> c != null && c.getKeywords().contains("Ốp lưng iPhone 15 Araree"))))
                .thenReturn(List.of(item(21, "Ốp lưng iPhone 15 Pro Araree Nukin Clear", "PC")));

        ChatbotResponse response = service.chat(ChatbotRequest.builder().message("so sánh 2 ốp lưng").build());

        assertEquals(2, response.getProducts().size());
    }

    @Test
    void compareIgnoresAccessoriesWhenCustomerAsksForDevices() throws Exception {
        intentReturns("""
                {"inScope":true,"intentType":"compare","productNames":["iPhone 15","Galaxy S24"],"category":"DIEN_THOAI"}
                """);
        // Dữ liệu chỉ có ốp lưng mang tên "iPhone 15", không có máy iPhone 15 thật.
        when(repository.searchProducts(argThat(c -> c != null && c.getKeywords().contains("iPhone 15"))))
                .thenReturn(List.of(item(258, "Ốp lưng iPhone 15 Likgus PU Clear", "TPU")));

        ChatbotResponse response = service.chat(ChatbotRequest.builder().message("so sánh iPhone 15 và Galaxy S24").build());

        assertEquals(String.format(ChatbotService.COMPARE_NOT_FOUND_REPLY, "iPhone 15, Galaxy S24"), response.getReply());
        assertTrue(response.getProducts().isEmpty());
        verify(gateway, times(1)).generateJsonContent(anyString(), anyList(), anyDouble(), any());
    }

    @Test
    void compareWithNothingFoundRepliesWithoutCallingAiAgain() throws Exception {
        intentReturns("""
                {"inScope":true,"intentType":"compare","language":"en","productNames":["Pixel 9","Nothing Phone 3"]}
                """);
        when(repository.searchProducts(any())).thenReturn(List.of());

        ChatbotResponse response = service.chat(ChatbotRequest.builder().message("compare Pixel 9 vs Nothing Phone 3").build());

        assertTrue(response.getReply().startsWith("We don't have"));
        assertTrue(response.getReply().contains("Pixel 9, Nothing Phone 3"));
        verify(gateway, times(1)).generateJsonContent(anyString(), anyList(), anyDouble(), any());
    }

    @Test
    void productInfoForMissingProductFallsBackToSimilarProducts() throws Exception {
        intentReturns("""
                {"inScope":true,"intentType":"product_info","productNames":["iPhone 99"],"category":"DIEN_THOAI"}
                """, "{\"reply\":\"Không có iPhone 99, bạn tham khảo mẫu khác\",\"productIds\":[3]}");
        when(repository.searchProducts(argThat(c -> c != null && c.getKeywords() != null && c.getKeywords().contains("iPhone 99"))))
                .thenReturn(List.of());
        when(repository.searchProducts(argThat(c -> c != null && (c.getKeywords() == null || c.getKeywords().isEmpty()))))
                .thenReturn(List.of(item(3, "iPhone 16", "A18")));

        ChatbotResponse response = service.chat(ChatbotRequest.builder().message("iPhone 99 giá bao nhiêu").build());

        assertEquals(1, response.getProducts().size());
        assertTrue(lastUserContent(2).contains("iPhone 99"));
    }

    // ---------------- Ngôn ngữ & ý định không cần sản phẩm ----------------

    @Test
    void thanksAndPolicyDoNotSearchProducts() throws Exception {
        intentReturns("{\"inScope\":true,\"intentType\":\"thanks\",\"language\":\"vi\"}");
        assertEquals(ChatbotService.THANKS_REPLY, service.chat(ChatbotRequest.builder().message("cảm ơn").build()).getReply());

        reset(gateway);
        intentReturns("{\"inScope\":true,\"intentType\":\"policy\",\"language\":\"vi\"}");
        assertEquals(ChatbotService.POLICY_REPLY,
                service.chat(ChatbotRequest.builder().message("chính sách đổi trả thế nào?").build()).getReply());

        verifyNoInteractions(repository);
    }

    @Test
    void fixedRepliesFollowEnglish() throws Exception {
        intentReturns("{\"inScope\":true,\"intentType\":\"greeting\",\"isGreetingOnly\":true,\"language\":\"en\"}");
        assertEquals(ChatbotService.GREETING_REPLY_EN, service.chat(ChatbotRequest.builder().message("hello").build()).getReply());

        reset(gateway);
        intentReturns("{\"inScope\":false,\"language\":\"en\"}");
        assertEquals(ChatbotService.OUT_OF_SCOPE_REPLY_EN,
                service.chat(ChatbotRequest.builder().message("how to cook pho").build()).getReply());

        reset(gateway);
        intentReturns("{\"inScope\":true,\"intentType\":\"search\",\"language\":\"en\",\"category\":\"LAPTOP\"}");
        when(repository.searchProducts(any())).thenReturn(List.of());
        assertEquals(ChatbotService.NO_PRODUCT_FOUND_REPLY_EN,
                service.chat(ChatbotRequest.builder().message("laptop under 1 million").build()).getReply());
    }

    @Test
    void answerPromptCarriesRequestedLanguage() throws Exception {
        intentReturns("""
                {"inScope":true,"intentType":"search","language":"en","category":"DIEN_THOAI","maxPrice":10000000}
                """, "{\"reply\":\"Here you go\",\"productIds\":[1]}");
        when(repository.searchProducts(any())).thenReturn(List.of(item(1, "Galaxy A56", "5G")));

        service.chat(ChatbotRequest.builder().message("recommend a phone under 10 million VND").build());

        assertTrue(lastUserContent(2).contains("NGÔN NGỮ TRẢ LỜI: English"));
    }

    @Test
    void aiFailureUsesHeuristicLanguage() throws Exception {
        when(gateway.generateJsonContent(anyString(), anyList(), anyDouble(), any()))
                .thenThrow(new AIServiceException("429"));
        assertEquals(ChatbotService.AI_ERROR_REPLY_EN,
                service.chat(ChatbotRequest.builder().message("recommend a phone under 10 million VND").build()).getReply());
        assertEquals(ChatbotService.AI_ERROR_REPLY,
                service.chat(ChatbotRequest.builder().message("tư vấn điện thoại").build()).getReply());
    }

    @Test
    void malformedIntentJsonIsRetriedOnce() throws Exception {
        // Lỗi thật đã gặp: thiếu tên khóa "keywords" trước mảng.
        String broken = "{\"inScope\": true, \"intentType\": \"compare\", \"productNames\": [\"A\"], [\"chụp ảnh\"], \"category\": null}";
        intentReturns(broken, "{\"inScope\":true,\"intentType\":\"thanks\",\"language\":\"vi\"}");

        ChatbotResponse response = service.chat(ChatbotRequest.builder().message("cảm ơn").build());

        assertEquals(ChatbotService.THANKS_REPLY, response.getReply());
        verify(gateway, times(2)).generateJsonContent(anyString(), anyList(), anyDouble(), any());
    }

    @Test
    void malformedIntentJsonTwiceGivesFriendlyError() throws Exception {
        intentReturns("không phải json", "[1,2]");
        assertEquals(ChatbotService.AI_ERROR_REPLY,
                service.chat(ChatbotRequest.builder().message("tư vấn laptop").build()).getReply());
        verifyNoInteractions(repository);
    }

    @Test
    void detectLanguageHeuristic() {
        assertEquals("en", ChatbotService.detectLanguage("recommend a phone under 10 million VND"));
        assertEquals("vi", ChatbotService.detectLanguage("điện thoại dưới 5 triệu"));
        assertEquals("vi", ChatbotService.detectLanguage("dien thoai duoi 5 trieu"));
        assertEquals("vi", ChatbotService.detectLanguage("???"));
    }

    @Test
    void cleanReplyRemovesInternalIds() {
        assertEquals("MSI Gaming Thin 15: giá 6.044.500₫, ASUS mẫu hoặc mẫu.",
                ChatbotService.cleanReply("MSI Gaming Thin 15 (ID 73): giá 6.044.500₫, ASUS mẫu ID 56 hoặc mẫu ID: 400."));
        assertEquals("**Giá** tốt".replace("**", ""), ChatbotService.cleanReply("**Giá** tốt"));
    }

    @Test
    void genericKeywordDetection() {
        assertTrue(ChatbotService.isGenericKeyword("Smartphone"));
        assertTrue(ChatbotService.isGenericKeyword("học sinh"));
        assertFalse(ChatbotService.isGenericKeyword("gaming"));
    }

    @SuppressWarnings("unchecked")
    private String lastUserContent(int expectedCalls) throws AIServiceException {
        ArgumentCaptor<List<GeminiContent>> contents = ArgumentCaptor.forClass(List.class);
        verify(gateway, times(expectedCalls)).generateJsonContent(anyString(), contents.capture(), anyDouble(), any());
        List<GeminiContent> last = contents.getAllValues().get(expectedCalls - 1);
        return last.get(last.size() - 1).text();
    }
}
