(function () {
    "use strict";

    var STORAGE_KEY = "electro_chatbot_history_v1";
    var OPEN_STATE_KEY = "electro_chatbot_open_v1";
    var MAX_STORED_MESSAGES = 30;
    var MAX_HISTORY_FOR_API = 8;
    var MAX_MESSAGE_LENGTH = 500;
    var FALLBACK_IMAGE = "assets/img/fallback_product_img.jpg";
    var WELCOME_MESSAGE = "Xin chào! Mình là trợ lý AI của Electro. Bạn đang tìm điện thoại, laptop, máy tính bảng hay phụ kiện trong tầm giá nào để mình tư vấn nhanh nhé?";

    var root = document.getElementById("electro-chatbot");
    if (!root) {
        return;
    }

    var toggleBtn = document.getElementById("electro-chatbot-toggle");
    var closeBtn = document.getElementById("electro-chatbot-close");
    var resetBtn = document.getElementById("electro-chatbot-reset");
    var panel = document.getElementById("electro-chatbot-panel");
    var messagesEl = document.getElementById("electro-chatbot-messages");
    var suggestionsEl = document.getElementById("electro-chatbot-suggestions");
    var form = document.getElementById("electro-chatbot-form");
    var inputEl = document.getElementById("electro-chatbot-input");
    var sendBtn = document.getElementById("electro-chatbot-send");

    var apiUrl = root.getAttribute("data-api-url") || "api/chatbot";
    var conversation = [];
    var isSending = false;

    function formatVnd(amount) {
        if (typeof amount !== "number" || !isFinite(amount)) {
            return "Liên hệ";
        }
        return Math.round(amount).toLocaleString("vi-VN") + "₫";
    }

    function sanitizeUrl(url, fallback) {
        if (typeof url !== "string") {
            return fallback;
        }
        var trimmed = url.trim();
        if (!trimmed) {
            return fallback;
        }
        if (/^https?:\/\//i.test(trimmed) || /^[a-zA-Z0-9_./?=&%-]+$/.test(trimmed)) {
            return trimmed;
        }
        return fallback;
    }

    function loadConversation() {
        try {
            var raw = localStorage.getItem(STORAGE_KEY);
            if (!raw) {
                return createDefaultConversation();
            }
            var parsed = JSON.parse(raw);
            if (!Array.isArray(parsed) || parsed.length === 0) {
                return createDefaultConversation();
            }
            return parsed.filter(function (item) {
                return item && (item.role === "user" || item.role === "assistant") && typeof item.content === "string";
            });
        } catch (e) {
            return createDefaultConversation();
        }
    }

    function createDefaultConversation() {
        return [{ role: "assistant", content: WELCOME_MESSAGE, products: [] }];
    }

    function saveConversation() {
        try {
            var trimmed = conversation.slice(-MAX_STORED_MESSAGES);
            localStorage.setItem(STORAGE_KEY, JSON.stringify(trimmed));
        } catch (e) {
            // Ignore storage quota errors
        }
    }

    function setOpenState(isOpen) {
        root.classList.toggle("is-open", isOpen);
        toggleBtn.setAttribute("aria-expanded", String(isOpen));
        panel.setAttribute("aria-hidden", String(!isOpen));
        try {
            localStorage.setItem(OPEN_STATE_KEY, isOpen ? "1" : "0");
        } catch (e) {
            // Ignore storage errors
        }
        if (isOpen) {
            scrollToBottom();
            inputEl.focus();
        }
    }

    function restoreOpenState() {
        try {
            if (localStorage.getItem(OPEN_STATE_KEY) === "1") {
                setOpenState(true);
            }
        } catch (e) {
            // Ignore storage errors
        }
    }

    function scrollToBottom() {
        messagesEl.scrollTop = messagesEl.scrollHeight;
    }

    function buildProductCard(product) {
        var card = document.createElement("div");
        card.className = "electro-chatbot-product-card";

        var img = document.createElement("img");
        img.className = "electro-chatbot-product-thumb";
        img.src = sanitizeUrl(product.imageUrl, FALLBACK_IMAGE);
        img.alt = product.name || "Sản phẩm Electro";
        img.onerror = function () {
            if (img.getAttribute("src") !== FALLBACK_IMAGE) {
                img.setAttribute("src", FALLBACK_IMAGE);
            }
        };

        var info = document.createElement("div");
        info.className = "electro-chatbot-product-info";

        var nameEl = document.createElement("h5");
        nameEl.className = "electro-chatbot-product-name";
        nameEl.textContent = product.name || "Sản phẩm";

        var pricesEl = document.createElement("div");
        pricesEl.className = "electro-chatbot-product-prices";

        var finalPrice = typeof product.finalPrice === "number" ? product.finalPrice : product.price;
        var finalEl = document.createElement("span");
        finalEl.className = "electro-chatbot-product-final";
        finalEl.textContent = formatVnd(finalPrice);
        pricesEl.appendChild(finalEl);

        var promotion = Number(product.promotion || 0);
        if (promotion > 0 && typeof product.price === "number") {
            var oldEl = document.createElement("span");
            oldEl.className = "electro-chatbot-product-old";
            oldEl.textContent = formatVnd(product.price);
            pricesEl.appendChild(oldEl);

            var promoEl = document.createElement("span");
            promoEl.className = "electro-chatbot-product-promo";
            promoEl.textContent = "-" + promotion + "%";
            pricesEl.appendChild(promoEl);
        }

        var detailHref = sanitizeUrl(product.detailUrl, "products?id=" + encodeURIComponent(String(product.id || "")));
        var detailLink = document.createElement("a");
        detailLink.className = "electro-chatbot-detail-btn";
        detailLink.href = detailHref;
        detailLink.textContent = "Xem chi tiết";

        info.appendChild(nameEl);
        info.appendChild(pricesEl);
        info.appendChild(detailLink);

        card.appendChild(img);
        card.appendChild(info);
        return card;
    }

    function appendMessageElement(entry) {
        var wrapper = document.createElement("div");
        wrapper.className = "electro-chatbot-msg " + (entry.role === "user" ? "is-user" : "is-assistant");

        var bubble = document.createElement("div");
        bubble.className = "electro-chatbot-bubble";
        bubble.textContent = entry.content || "";
        wrapper.appendChild(bubble);

        if (entry.role === "assistant" && Array.isArray(entry.products) && entry.products.length > 0) {
            var productsBox = document.createElement("div");
            productsBox.className = "electro-chatbot-products";
            entry.products.forEach(function (product) {
                if (product && product.id != null) {
                    productsBox.appendChild(buildProductCard(product));
                }
            });
            if (productsBox.childNodes.length > 0) {
                wrapper.appendChild(productsBox);
            }
        }

        messagesEl.appendChild(wrapper);
    }

    function renderConversation() {
        messagesEl.innerHTML = "";
        conversation.forEach(appendMessageElement);
        updateSuggestionsVisibility();
        scrollToBottom();
    }

    function updateSuggestionsVisibility() {
        var hasUserMessages = conversation.some(function (item) {
            return item.role === "user";
        });
        suggestionsEl.style.display = hasUserMessages ? "none" : "flex";
    }

    function showTypingIndicator() {
        var wrapper = document.createElement("div");
        wrapper.id = "electro-chatbot-typing";
        wrapper.className = "electro-chatbot-msg is-assistant";

        var bubble = document.createElement("div");
        bubble.className = "electro-chatbot-bubble electro-chatbot-typing";
        for (var i = 0; i < 3; i++) {
            bubble.appendChild(document.createElement("span"));
        }
        wrapper.appendChild(bubble);
        messagesEl.appendChild(wrapper);
        scrollToBottom();
    }

    function removeTypingIndicator() {
        var typing = document.getElementById("electro-chatbot-typing");
        if (typing && typing.parentNode) {
            typing.parentNode.removeChild(typing);
        }
    }

    function setLoadingState(loading) {
        isSending = loading;
        inputEl.disabled = loading;
        sendBtn.disabled = loading;
    }

    function buildApiHistory(historySource) {
        return historySource
            .filter(function (item) {
                return item && (item.role === "user" || item.role === "assistant") && item.content !== WELCOME_MESSAGE;
            })
            .slice(-MAX_HISTORY_FOR_API)
            .map(function (item) {
                return {
                    role: item.role,
                    content: item.content
                };
            });
    }

    function sendMessage(rawText) {
        if (isSending) {
            return;
        }
        var text = (rawText || "").trim();
        if (!text) {
            return;
        }
        if (text.length > MAX_MESSAGE_LENGTH) {
            text = text.substring(0, MAX_MESSAGE_LENGTH);
        }

        var historyPayload = buildApiHistory(conversation);
        var userEntry = { role: "user", content: text, products: [] };
        conversation.push(userEntry);
        saveConversation();
        appendMessageElement(userEntry);
        updateSuggestionsVisibility();
        inputEl.value = "";
        scrollToBottom();

        setLoadingState(true);
        showTypingIndicator();

        fetch(apiUrl, {
            method: "POST",
            headers: {
                "Content-Type": "application/json; charset=UTF-8"
            },
            body: JSON.stringify({
                message: text,
                history: historyPayload
            })
        })
            .then(function (res) {
                return res.json().then(function (data) {
                    return { ok: res.ok, data: data };
                });
            })
            .then(function (result) {
                removeTypingIndicator();
                var replyText = (result.data && (result.data.reply || result.data.error))
                    || "Xin lỗi, mình chưa thể phản hồi lúc này. Bạn vui lòng thử lại nhé!";
                var products = result.ok && result.data && Array.isArray(result.data.products)
                    ? result.data.products
                    : [];

                var assistantEntry = {
                    role: "assistant",
                    content: replyText,
                    products: products
                };
                conversation.push(assistantEntry);
                saveConversation();
                appendMessageElement(assistantEntry);
                scrollToBottom();
            })
            .catch(function () {
                removeTypingIndicator();
                var errorEntry = {
                    role: "assistant",
                    content: "Không thể kết nối tới máy chủ trợ lý AI. Bạn vui lòng kiểm tra mạng và thử lại nhé!",
                    products: []
                };
                conversation.push(errorEntry);
                saveConversation();
                appendMessageElement(errorEntry);
                scrollToBottom();
            })
            .finally(function () {
                setLoadingState(false);
                inputEl.focus();
            });
    }

    toggleBtn.addEventListener("click", function () {
        setOpenState(!root.classList.contains("is-open"));
    });

    closeBtn.addEventListener("click", function () {
        setOpenState(false);
    });

    resetBtn.addEventListener("click", function () {
        if (isSending) {
            return;
        }
        conversation = createDefaultConversation();
        saveConversation();
        renderConversation();
        inputEl.focus();
    });

    suggestionsEl.addEventListener("click", function (event) {
        var chip = event.target.closest(".electro-chatbot-chip");
        if (!chip) {
            return;
        }
        var prompt = chip.getAttribute("data-prompt");
        if (prompt) {
            sendMessage(prompt);
        }
    });

    form.addEventListener("submit", function (event) {
        event.preventDefault();
        sendMessage(inputEl.value);
    });

    conversation = loadConversation();
    renderConversation();
    restoreOpenState();
})();
