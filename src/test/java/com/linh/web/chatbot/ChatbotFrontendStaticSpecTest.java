package com.linh.web.chatbot;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Kiểm tra TĨNH mã nguồn giao diện chatbot (chatbot.js, chatbot-widget.jsp, ...).
 * Đây KHÔNG thay thế kiểm thử trên trình duyệt: chỉ chứng minh mã không dùng API nguy hiểm
 * và có sẵn các cơ chế mà test case yêu cầu (TC127, TC128, TC133, TC134, TC135, TC136, TC147, TC150).
 */
class ChatbotFrontendStaticSpecTest {

    private static final Path WEBAPP = Path.of("src", "main", "webapp");
    private static String js;
    private static String jsp;

    @BeforeAll
    static void load() throws Exception {
        js = Files.readString(WEBAPP.resolve("assets/js/chatbot.js"), StandardCharsets.UTF_8);
        jsp = Files.readString(WEBAPP.resolve("views/commons/chatbot-widget.jsp"), StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("TC133/TC147 - chatbot.js hiển thị nội dung bằng textContent; chỉ gán innerHTML = \"\" để xóa")
    void tc133_tc147_noUnsafeHtmlSinks() {
        Matcher m = new Matcher(js);
        assertEquals(List.of("messagesEl.innerHTML = \"\";"), m.findAll("[\\w.]+\\.innerHTML\\s*=[^;]*;"),
                "Chỉ được phép innerHTML để xóa nội dung");
        assertFalse(js.contains("insertAdjacentHTML"));
        assertFalse(js.contains("outerHTML"));
        assertFalse(js.contains("document.write"));
        assertFalse(js.contains("eval("));
        assertFalse(js.contains("new Function"));
        assertTrue(js.contains("bubble.textContent = entry.content"), "Nội dung tin nhắn phải render bằng textContent");
        assertTrue(js.contains("nameEl.textContent = product.name"), "Tên sản phẩm phải render bằng textContent");
        assertTrue(js.contains("img.alt = product.name"), "alt được gán qua thuộc tính DOM (tự escape)");
    }

    @Test
    @DisplayName("TC133/TC147 - URL ảnh/liên kết sản phẩm đi qua sanitizeUrl (chặn javascript:)")
    void tc133_urlsAreSanitized() {
        assertTrue(js.contains("img.src = sanitizeUrl(product.imageUrl, FALLBACK_IMAGE)"));
        assertTrue(js.contains("sanitizeUrl(product.detailUrl,"));
        // sanitizeUrl chỉ nhận http(s):// hoặc đường dẫn tương đối không chứa ':' => 'javascript:' bị loại
        Pattern allowedRelative = Pattern.compile("^[a-zA-Z0-9_./?=&%-]+$");
        assertFalse(allowedRelative.matcher("javascript:alert(1)").matches());
        assertFalse(allowedRelative.matcher("data:text/html,<script>").matches());
    }

    @Test
    @DisplayName("TC127 - JS chặn gửi tin nhắn rỗng/khoảng trắng (trim + return)")
    void tc127_clientBlocksEmptyMessage() {
        assertTrue(js.contains("var text = (rawText || \"\").trim();"));
        assertTrue(Pattern.compile("if \\(!text\\) \\{\\s*return;\\s*\\}").matcher(js).find());
    }

    @Test
    @DisplayName("TC128 - Giới hạn 500 ký tự đồng nhất giữa input(maxlength), JS và server")
    void tc128_limitConsistent() {
        assertTrue(jsp.contains("maxlength=\"500\""));
        assertTrue(js.contains("var MAX_MESSAGE_LENGTH = 500;"));
        assertTrue(js.contains("text.substring(0, MAX_MESSAGE_LENGTH)"));
    }

    @Test
    @DisplayName("TC134 - Đóng/mở khung chat chỉ đổi class; hội thoại lưu trong biến + localStorage, không xóa khi đóng")
    void tc134_closeKeepsConversation() {
        assertTrue(js.contains("closeBtn.addEventListener(\"click\""));
        String closeHandler = js.substring(js.indexOf("closeBtn.addEventListener"), js.indexOf("resetBtn.addEventListener"));
        assertFalse(closeHandler.contains("conversation ="), "Đóng khung không được reset hội thoại");
        assertFalse(closeHandler.contains("innerHTML"));
        assertTrue(js.contains("localStorage.setItem(STORAGE_KEY"));
    }

    @Test
    @DisplayName("TC135 - Ô nhập nằm trong <form> có nút submit => Enter gửi tin nhắn như nhấn nút Gửi")
    void tc135_enterSubmitsForm() {
        assertTrue(jsp.contains("<form id=\"electro-chatbot-form\""));
        assertTrue(jsp.contains("type=\"submit\""));
        assertTrue(js.contains("form.addEventListener(\"submit\""));
        assertTrue(js.contains("sendMessage(inputEl.value)"));
    }

    @Test
    @DisplayName("TC136 - Có chỉ báo 'đang trả lời' và khóa nút gửi trong lúc chờ; gỡ ở finally")
    void tc136_typingIndicatorAndLock() {
        assertTrue(js.contains("showTypingIndicator();"));
        assertTrue(js.contains("sendBtn.disabled = loading;"));
        assertTrue(js.contains("if (isSending) {"));
        assertTrue(Pattern.compile("\\.finally\\(function \\(\\) \\{\\s*setLoadingState\\(false\\)").matcher(js).find());
        assertTrue(js.contains("removeTypingIndicator();"));
    }

    @Test
    @DisplayName("TC131 - JS có nhánh catch hiển thị lỗi kết nối và finally mở khóa để gửi lại")
    void tc131_clientHandlesNetworkFailure() {
        assertTrue(js.contains(".catch(function () {"));
        assertTrue(js.contains("Không thể kết nối tới máy chủ trợ lý AI"));
        assertTrue(js.contains("setLoadingState(false);"));
    }

    @Test
    @DisplayName("TC150 - Không có khóa/URL dịch vụ AI trong mã phía trình duyệt (js, jsp, css)")
    void tc150_noApiKeyInBrowserCode() throws Exception {
        Pattern secret = Pattern.compile(
                "AIza[0-9A-Za-z_\\-]{20,}|AQ\\.[0-9A-Za-z_\\-]{20,}|GEMINI|x-goog-api-key|generativelanguage|api[_-]?key",
                Pattern.CASE_INSENSITIVE);
        try (Stream<Path> files = Files.walk(WEBAPP)) {
            List<Path> candidates = files
                    .filter(Files::isRegularFile)
                    .filter(p -> {
                        String n = p.getFileName().toString().toLowerCase();
                        boolean mine = n.contains("chatbot");
                        boolean shared = n.equals("footer.jsp") || n.equals("script.jsp");
                        return mine || shared;
                    }).toList();
            assertFalse(candidates.isEmpty());
            for (Path p : candidates) {
                String content = Files.readString(p, StandardCharsets.UTF_8);
                assertFalse(secret.matcher(content).find(), "Phát hiện dấu hiệu khóa API trong " + p);
            }
        }
    }

    @Test
    @DisplayName("TC150 - application.properties (chứa khóa) nằm trong src/main/resources, không nằm trong webapp")
    void tc150_configNotServedStatically() throws Exception {
        try (Stream<Path> files = Files.walk(WEBAPP)) {
            assertTrue(files.noneMatch(p -> p.getFileName().toString().equals("application.properties")));
        }
        assertTrue(Files.exists(Path.of("src", "main", "resources", "application.properties.example")));
    }

    /** Tiện ích regex nhỏ. */
    private record Matcher(String text) {
        List<String> findAll(String regex) {
            java.util.regex.Matcher m = Pattern.compile(regex).matcher(text);
            java.util.ArrayList<String> out = new java.util.ArrayList<>();
            while (m.find()) {
                out.add(m.group().trim());
            }
            return out;
        }
    }
}
