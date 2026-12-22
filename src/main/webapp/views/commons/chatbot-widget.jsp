<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<div id="electro-chatbot" class="electro-chatbot" data-api-url="${pageContext.request.contextPath}/chatbot"
     data-user-id="${sessionScope.account.id}">
    <button type="button"
            id="electro-chatbot-toggle"
            class="electro-chatbot-toggle"
            aria-label="Mở trợ lý tư vấn Electro"
            aria-expanded="false"
            aria-controls="electro-chatbot-panel">
        <i class="fa fa-comments" aria-hidden="true"></i>
        <span class="electro-chatbot-toggle-label">Tư vấn AI</span>
    </button>

    <div id="electro-chatbot-panel"
         class="electro-chatbot-panel"
         role="dialog"
         aria-label="Trợ lý AI Electro"
         aria-hidden="true">
        <div class="electro-chatbot-header">
            <div class="electro-chatbot-title-wrap">
                <div class="electro-chatbot-avatar">
                    <i class="fa fa-android" aria-hidden="true"></i>
                </div>
                <div>
                    <h4 class="electro-chatbot-title">Trợ Lý AI Electro</h4>
                    <span class="electro-chatbot-subtitle">Tư vấn sản phẩm 24/7</span>
                </div>
            </div>
            <div class="electro-chatbot-actions">
                <button type="button"
                        id="electro-chatbot-reset"
                        class="electro-chatbot-icon-btn"
                        title="Làm mới hội thoại"
                        aria-label="Làm mới hội thoại">
                    <i class="fa fa-refresh" aria-hidden="true"></i>
                    <span>Làm mới</span>
                </button>
                <button type="button"
                        id="electro-chatbot-close"
                        class="electro-chatbot-icon-btn electro-chatbot-close-btn"
                        title="Đóng khung chat"
                        aria-label="Đóng khung chat">
                    <i class="fa fa-times" aria-hidden="true"></i>
                </button>
            </div>
        </div>

        <div id="electro-chatbot-messages" class="electro-chatbot-messages" aria-live="polite"></div>

        <div id="electro-chatbot-suggestions" class="electro-chatbot-suggestions">
            <button type="button" class="electro-chatbot-chip" data-prompt="Tư vấn laptop dưới 20 triệu">Laptop dưới 20tr</button>
            <button type="button" class="electro-chatbot-chip" data-prompt="Điện thoại nào đang giảm giá?">Điện thoại giảm giá</button>
            <button type="button" class="electro-chatbot-chip" data-prompt="Gợi ý phụ kiện nổi bật">Phụ kiện nổi bật</button>
            <button type="button" class="electro-chatbot-chip" data-prompt="Đơn hàng của tôi">Đơn hàng của tôi</button>
        </div>

        <form id="electro-chatbot-form" class="electro-chatbot-form" autocomplete="off">
            <input type="text"
                   id="electro-chatbot-input"
                   class="electro-chatbot-input"
                   maxlength="500"
                   placeholder="Hỏi về sản phẩm, giá bán, đơn hàng..."
                   aria-label="Nhập câu hỏi cho trợ lý AI"/>
            <button type="submit"
                    id="electro-chatbot-send"
                    class="electro-chatbot-send"
                    aria-label="Gửi tin nhắn">
                <i class="fa fa-paper-plane" aria-hidden="true"></i>
            </button>
        </form>
    </div>
</div>
