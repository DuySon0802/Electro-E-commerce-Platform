<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%-- Trợ lý quản trị: tách riêng với chatbot tư vấn của khách (chatbot-widget.jsp), chỉ dùng chung khung CSS. --%>
<div id="admin-chatbot" class="electro-chatbot admin-chatbot"
     data-api-url="${pageContext.request.contextPath}/admin/chatbot"
     data-user-id="${sessionScope.account.id}">
    <button type="button"
            id="admin-chatbot-toggle"
            class="electro-chatbot-toggle"
            aria-label="Mở trợ lý quản trị"
            aria-expanded="false"
            aria-controls="admin-chatbot-panel">
        <i class="ti ti-message-chatbot" aria-hidden="true"></i>
        <span class="electro-chatbot-toggle-label">Trợ lý quản trị</span>
    </button>

    <div id="admin-chatbot-panel" class="electro-chatbot-panel" role="dialog" aria-label="Trợ lý quản trị" aria-hidden="true">
        <div class="electro-chatbot-header">
            <div class="electro-chatbot-title-wrap">
                <div class="electro-chatbot-avatar"><i class="ti ti-message-chatbot" aria-hidden="true"></i></div>
                <div>
                    <h4 class="electro-chatbot-title">Trợ lý quản trị</h4>
                    <span class="electro-chatbot-subtitle">Số liệu cửa hàng và viết nháp mô tả</span>
                </div>
            </div>
            <div class="electro-chatbot-actions">
                <button type="button" id="admin-chatbot-reset" class="electro-chatbot-icon-btn">
                    <i class="ti ti-refresh" aria-hidden="true"></i>
                    <span>Làm mới</span>
                </button>
                <button type="button" id="admin-chatbot-close" class="electro-chatbot-icon-btn electro-chatbot-close-btn"
                        aria-label="Đóng khung chat">
                    <i class="ti ti-x" aria-hidden="true"></i>
                </button>
            </div>
        </div>

        <div id="admin-chatbot-messages" class="electro-chatbot-messages" aria-live="polite"></div>

        <div id="admin-chatbot-suggestions" class="electro-chatbot-suggestions">
            <button type="button" class="electro-chatbot-chip" data-prompt="Doanh thu tháng này">Doanh thu tháng này</button>
            <button type="button" class="electro-chatbot-chip" data-prompt="Đơn chờ xử lý">Đơn chờ xử lý</button>
            <button type="button" class="electro-chatbot-chip" data-prompt="Hàng sắp hết">Hàng sắp hết</button>
            <button type="button" class="electro-chatbot-chip" data-prompt="Sản phẩm bán chạy 30 ngày qua">Bán chạy</button>
            <button type="button" class="electro-chatbot-chip" data-fill="Viết mô tả cho ">Viết mô tả</button>
        </div>

        <form id="admin-chatbot-form" class="electro-chatbot-form" autocomplete="off">
            <input type="text" id="admin-chatbot-input" class="electro-chatbot-input" maxlength="500"
                   placeholder="Hỏi về doanh thu, đơn hàng, tồn kho..." aria-label="Nhập câu hỏi cho trợ lý quản trị"/>
            <button type="submit" id="admin-chatbot-send" class="electro-chatbot-send" aria-label="Gửi tin nhắn">
                <i class="ti ti-send" aria-hidden="true"></i>
            </button>
        </form>
    </div>
</div>
<script src="assets/js/admin-chatbot.js?v=20261222" defer></script>
