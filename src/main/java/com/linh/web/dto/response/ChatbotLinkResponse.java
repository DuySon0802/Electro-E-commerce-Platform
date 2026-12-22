package com.linh.web.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Nút liên kết dưới câu trả lời của chatbot; url là đường dẫn tương đối theo thẻ base của trang. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ChatbotLinkResponse {
    private String label;
    private String url;
}
