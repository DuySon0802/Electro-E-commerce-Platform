(function () {
    "use strict";

    var root = document.getElementById("admin-chatbot");
    if (!root) {
        return;
    }

    // Số liệu kinh doanh chỉ giữ trong tab hiện tại (sessionStorage) và tách theo từng tài khoản.
    var STORAGE_KEY = "electro_admin_chatbot_v1_" + (root.getAttribute("data-user-id") || "");
    var OPEN_STATE_KEY = "electro_admin_chatbot_open_v1";
    var MAX_STORED_MESSAGES = 30;
    var MAX_HISTORY_FOR_API = 8;
    var WELCOME_MESSAGE = "Xin chào! Mình là trợ lý quản trị. Bạn có thể hỏi doanh thu, đơn chờ xử lý, hàng sắp hết, sản phẩm bán chạy, hoặc nhờ viết nháp mô tả sản phẩm.";

    var apiUrl = root.getAttribute("data-api-url");
    var toggleBtn = byId("toggle");
    var panel = byId("panel");
    var resetBtn = byId("reset");
    var messagesEl = byId("messages");
    var suggestionsEl = byId("suggestions");
    var inputEl = byId("input");
    var sendBtn = byId("send");
    var conversation = load();
    var isSending = false;

    function byId(name) {
        return document.getElementById("admin-chatbot-" + name);
    }

    function el(tag, className, text) {
        var node = document.createElement(tag);
        if (className) {
            node.className = className;
        }
        if (text != null) {
            node.textContent = text;
        }
        return node;
    }

    function welcome() {
        return [{ role: "assistant", content: WELCOME_MESSAGE, isWelcome: true }];
    }

    function load() {
        try {
            var saved = JSON.parse(sessionStorage.getItem(STORAGE_KEY));
            return Array.isArray(saved) && saved.length > 0 ? saved : welcome();
        } catch (e) {
            return welcome();
        }
    }

    function store(key, value) {
        try {
            sessionStorage.setItem(key, value);
        } catch (e) {
            // Trình duyệt chặn hoặc hết dung lượng: vẫn chat được, chỉ không nhớ khi chuyển trang.
        }
    }

    function save() {
        store(STORAGE_KEY, JSON.stringify(conversation.slice(-MAX_STORED_MESSAGES)));
    }

    // Chỉ nhận đường dẫn nội bộ do server trả về, ví dụ "admin/orders?status=PENDING".
    function link(label, url, className) {
        var a = el("a", className, label);
        if (typeof url === "string" && /^admin(?:[\/?]|$)/.test(url)) {
            a.href = url;
        }
        return a;
    }

    function buildStats(stats) {
        var box = el("div", "admin-chatbot-stats");
        stats.forEach(function (stat) {
            var item = el("div", "admin-chatbot-stat");
            item.appendChild(el("span", "", stat.label));
            item.appendChild(el("strong", "", stat.value));
            box.appendChild(item);
        });
        return box;
    }

    function buildTable(table) {
        var wrap = el("div", "admin-chatbot-table-wrap");
        var tableEl = el("table", "admin-chatbot-table");
        var headRow = el("tr");
        table.columns.forEach(function (column) {
            headRow.appendChild(el("th", "", column));
        });
        var head = el("thead");
        head.appendChild(headRow);
        var body = el("tbody");
        table.rows.forEach(function (row) {
            var tr = el("tr");
            row.cells.forEach(function (cell, index) {
                var td = el("td");
                if (index === 0 && row.url) {
                    td.appendChild(link(cell, row.url));
                } else {
                    td.textContent = cell;
                }
                tr.appendChild(td);
            });
            body.appendChild(tr);
        });
        tableEl.appendChild(head);
        tableEl.appendChild(body);
        wrap.appendChild(tableEl);
        return wrap;
    }

    function buildDraftBlock(title, text) {
        var block = el("div", "admin-chatbot-draft");
        var head = el("div", "admin-chatbot-draft-head");
        var copyBtn = el("button", "admin-chatbot-copy", "Chép");
        var textEl = el("div", "admin-chatbot-draft-text", text);
        copyBtn.type = "button";
        copyBtn.addEventListener("click", function () {
            copyText(text, textEl).then(function (copied) {
                copyBtn.textContent = copied ? "Đã chép" : "Nhấn Ctrl+C";
                setTimeout(function () {
                    copyBtn.textContent = "Chép";
                }, 2000);
            });
        });
        head.appendChild(el("span", "", title));
        head.appendChild(copyBtn);
        block.appendChild(head);
        block.appendChild(textEl);
        return block;
    }

    /** Clipboard API chỉ có trên localhost / HTTPS; nếu không dùng được thì bôi đen sẵn đoạn văn. */
    function copyText(text, textEl) {
        var attempt = navigator.clipboard ? navigator.clipboard.writeText(text) : Promise.reject();
        return attempt.then(function () {
            return true;
        }, function () {
            window.getSelection().selectAllChildren(textEl);
            return false;
        });
    }

    function appendMessage(entry) {
        var wrapper = el("div", "electro-chatbot-msg " + (entry.role === "user" ? "is-user" : "is-assistant"));
        wrapper.appendChild(el("div", "electro-chatbot-bubble", entry.content));
        if (entry.stats) {
            wrapper.appendChild(buildStats(entry.stats));
        }
        if (entry.table) {
            wrapper.appendChild(buildTable(entry.table));
        }
        if (entry.draft) {
            if (entry.draft.summary) {
                wrapper.appendChild(buildDraftBlock("Tóm tắt", entry.draft.summary));
            }
            wrapper.appendChild(buildDraftBlock("Mô tả", entry.draft.description));
        }
        if (entry.links && entry.links.length > 0) {
            var links = el("div", "electro-chatbot-links");
            entry.links.forEach(function (item) {
                links.appendChild(link(item.label, item.url, "electro-chatbot-detail-btn"));
            });
            wrapper.appendChild(links);
        }
        messagesEl.appendChild(wrapper);
        return wrapper;
    }

    function render() {
        messagesEl.innerHTML = "";
        conversation.forEach(appendMessage);
        messagesEl.scrollTop = messagesEl.scrollHeight;
    }

    function push(entry) {
        conversation.push(entry);
        save();
        var node = appendMessage(entry);
        // Câu trả lời dài (bảng, bản nháp) thì cuộn tới đầu câu trả lời thay vì cuối.
        messagesEl.scrollTop = entry.role === "user"
            ? messagesEl.scrollHeight
            : node.offsetTop - messagesEl.offsetTop - 12;
    }

    // Bản nháp được gửi kèm để có thể yêu cầu "viết ngắn hơn"; số liệu trong bảng thì không gửi sang AI.
    function historyForApi() {
        return conversation
            .filter(function (item) {
                return !item.isWelcome && !item.isError;
            })
            .slice(-MAX_HISTORY_FOR_API)
            .map(function (item) {
                return { role: item.role, content: item.draft ? item.draft.description : item.content };
            });
    }

    function showTyping() {
        var wrapper = el("div", "electro-chatbot-msg is-assistant");
        var bubble = el("div", "electro-chatbot-bubble electro-chatbot-typing");
        for (var i = 0; i < 3; i++) {
            bubble.appendChild(el("span"));
        }
        wrapper.appendChild(bubble);
        messagesEl.appendChild(wrapper);
        messagesEl.scrollTop = messagesEl.scrollHeight;
        return wrapper;
    }

    function setSending(sending) {
        isSending = sending;
        inputEl.disabled = sending;
        sendBtn.disabled = sending;
    }

    function send(rawText) {
        var text = (rawText || "").trim();
        if (isSending || !text) {
            return;
        }
        var history = historyForApi();
        push({ role: "user", content: text });
        inputEl.value = "";
        setSending(true);
        var typing = showTyping();

        fetch(apiUrl, {
            method: "POST",
            headers: { "Content-Type": "application/json; charset=UTF-8" },
            body: JSON.stringify({ message: text, history: history })
        })
            .then(function (res) {
                return res.json();
            })
            .then(function (data) {
                return data.reply
                    ? {
                        role: "assistant",
                        content: data.reply,
                        stats: data.stats,
                        table: data.table,
                        draft: data.draft,
                        links: data.links
                    }
                    : { role: "assistant", content: data.error || "Chưa có câu trả lời. Vui lòng thử lại.", isError: true };
            })
            .catch(function () {
                return { role: "assistant", content: "Không kết nối được tới máy chủ. Vui lòng thử lại.", isError: true };
            })
            .then(function (entry) {
                typing.remove();
                push(entry);
                setSending(false);
                inputEl.focus({ preventScroll: true });
            });
    }

    function setOpen(isOpen) {
        root.classList.toggle("is-open", isOpen);
        toggleBtn.setAttribute("aria-expanded", String(isOpen));
        panel.setAttribute("aria-hidden", String(!isOpen));
        store(OPEN_STATE_KEY, isOpen ? "1" : "0");
        if (isOpen) {
            messagesEl.scrollTop = messagesEl.scrollHeight;
        }
    }

    toggleBtn.addEventListener("click", function () {
        setOpen(!root.classList.contains("is-open"));
        inputEl.focus();
    });
    byId("close").addEventListener("click", function () {
        setOpen(false);
        toggleBtn.focus();
    });
    resetBtn.addEventListener("click", function () {
        if (!isSending) {
            conversation = welcome();
            save();
            render();
            inputEl.focus();
        }
    });
    suggestionsEl.addEventListener("click", function (event) {
        var chip = event.target.closest(".electro-chatbot-chip");
        if (!chip) {
            return;
        }
        if (chip.dataset.fill) {
            inputEl.value = chip.dataset.fill;
            inputEl.focus();
        } else {
            send(chip.dataset.prompt);
        }
    });
    byId("form").addEventListener("submit", function (event) {
        event.preventDefault();
        send(inputEl.value);
    });

    render();
    try {
        if (sessionStorage.getItem(OPEN_STATE_KEY) === "1") {
            setOpen(true);
        }
    } catch (e) {
        // Không đọc được sessionStorage thì để khung chat đóng.
    }
})();
