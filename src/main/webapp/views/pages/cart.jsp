<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <c:set var="pageTitle" value="Electro - Giỏ Hàng"/>
    <%@ include file="../commons/head.jsp" %>
</head>
<body id="cart-page">
<fmt:setLocale value="vi_VN"/>
<c:set var="cartItems" value="${sessionScope.cart}"/>
<c:set var="cartCount" value="${empty cartItems ? 0 : cartItems.size()}"/>
<c:url var="fallbackProductImage" value="/assets/img/fallback_product_img.jpg"/>

<%@ include file="../commons/header.jsp" %>

<div id="breadcrumb" class="section">
    <div class="container">
        <div class="row">
            <div class="col-md-12">
                <ul class="breadcrumb-tree">
                    <li><a href="home">Trang chủ</a></li>
                    <li class="active">Giỏ hàng</li>
                </ul>
            </div>
        </div>
    </div>
</div>

<div class="section">
    <div class="cart-container">
        <c:if test="${param.checkoutError == 'emptySelection'}">
            <div class="js-popup-message hidden" data-type="warning" data-message="Vui lòng chọn ít nhất một sản phẩm để đặt hàng."></div>
        </c:if>
        <div class="row">
            <div class="col-md-8">
                <div class="cart-panel">
                    <div class="cart-panel-header clearfix">
                        <h3 class="cart-title">Giỏ Hàng</h3>
                        <span id="cart-count-display" class="cart-count">${cartCount} sản phẩm</span>
                    </div>

                    <div id="cart-items-container">
                    <c:choose>
                        <c:when test="${empty cartItems}">
                            <div class="cart-empty-state text-center">
                                <i class="fa fa-shopping-cart"></i>
                                <h4>Giỏ hàng đang trống</h4>
                                <p>Hãy thêm sản phẩm để tiếp tục mua sắm.</p>
                                <a href="shop" class="primary-btn">Mua sắm ngay</a>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <div class="table-responsive">
                                <table class="table cart-table">
                                    <thead>
                                    <tr>
                                        <th class="text-center cart-select-col">
                                            <input id="toggle-select-all" type="checkbox" class="cart-item-check" aria-label="Chọn tất cả sản phẩm" checked="checked"/>
                                        </th>
                                        <th>Sản phẩm</th>
                                        <th class="text-center">Đơn giá</th>
                                        <th class="text-center">Số lượng</th>
                                        <th class="text-right">Tạm tính</th>
                                        <th class="text-center cart-action-col">Xóa</th>
                                    </tr>
                                    </thead>
                                    <tbody>
                                    <c:set var="subtotal" value="0"/>
                                    <c:forEach var="item" items="${cartItems}">
                                        <c:set var="lineTotal" value="${item.product.price * item.quantity}"/>
                                        <c:set var="subtotal" value="${subtotal + lineTotal}"/>

                                        <tr class="cart-row" data-product-id="${item.product.id}" data-unit-price="${item.product.price}">
                                            <td class="text-center cart-select-col">
                                                <input type="checkbox" class="cart-item-check" checked aria-label="Chọn sản phẩm ${item.product.name}" value="${item.product.id}"/>
                                            </td>
                                            <td>
                                                <div class="cart-product">
                                                    <a class="cart-product-image" href="products?id=${item.product.id}">
                                                        <img src="${not empty item.product.imageUrl ? item.product.imageUrl[0] : fallbackProductImage}" alt="${item.product.name}">
                                                    </a>
                                                    <div class="cart-product-info">
                                                        <h4><a href="products?id=${item.product.id}">${item.product.name}</a></h4>
                                                    </div>
                                                </div>
                                            </td>
                                            <td class="text-center cart-unit-price">
                                                <fmt:formatNumber value="${item.product.price}" type="currency" currencySymbol="₫"/>
                                            </td>
                                            <td class="text-center">
                                                <div class="cart-qty-control">
                                                    <button type="button" class="cart-qty-btn cart-qty-down" aria-label="Giảm số lượng">-</button>
                                                    <input type="text" inputmode="numeric" pattern="[0-9]*" maxlength="7" autocomplete="off"
                                                           class="cart-qty-input" value="${item.quantity}" data-saved-value="${item.quantity}"
                                                           data-stock="${item.product.quantity}" aria-label="Số lượng">
                                                    <button type="button" class="cart-qty-btn cart-qty-up" aria-label="Tăng số lượng">+</button>
                                                </div>
                                                <div class="cart-qty-hint" role="alert" style="display:none;color:#D10024;font-size:12px;margin-top:4px;"></div>
                                            </td>
                                            <td class="text-right cart-line-total">
                                                <strong>
                                                    <fmt:formatNumber value="${lineTotal}" type="currency" currencySymbol="₫"/>
                                                </strong>
                                            </td>
                                            <td class="text-center cart-action-col">
                                                <button type="button" class="cart-remove-btn" aria-label="Xóa sản phẩm ${item.product.name}">
                                                    <i class="fa fa-trash"></i>
                                                </button>
                                            </td>
                                        </tr>
                                    </c:forEach>
                                    </tbody>
                                </table>
                            </div>

                            <div id="cart-actions-panel" class="cart-actions clearfix">
                                <div class="pull-left cart-coupon">
<%--                                    <input type="text" class="input" placeholder="Nhập mã giảm giá">--%>
                                    <button id="delete-carts" type="button" class="primary-btn">Xóa</button>
                                </div>
                                <a href="shop" class="primary-btn pull-right">Tiếp tục mua sắm <span> <i class="fa fa-arrow-right"></i> </span> </a>
                            </div>
                        </c:otherwise>
                    </c:choose>
                    </div>
                </div>
            </div>



<%--            <div class="col-md-4">--%>
<%--                <div class="cart-panel cart-summary-panel">--%>
<%--                    <h3 class="cart-title">Tổng Đơn Hàng</h3>--%>

<%--                    <c:set var="subtotal" value="0"/>--%>
<%--                    <c:forEach var="item" items="${cartItems}">--%>
<%--                        <c:set var="subtotal" value="${subtotal + (item.product.price * item.quantity)}"/>--%>
<%--                    </c:forEach>--%>

<%--                    <div class="cart-summary-line">--%>
<%--                        <span>Tạm tính</span>--%>
<%--                        <strong id="cart-subtotal-display">--%>
<%--                            <fmt:formatNumber value="${subtotal}" type="currency" currencySymbol="₫"/>--%>
<%--                        </strong>--%>
<%--                    </div>--%>
<%--                    <div class="cart-summary-line">--%>
<%--                        <span>Vận chuyển</span>--%>
<%--                        <strong>Miễn phí</strong>--%>
<%--                    </div>--%>
<%--                    <div class="cart-summary-line total">--%>
<%--                        <span>Tổng cộng</span>--%>
<%--                        <strong id="cart-total-display">--%>
<%--                            <fmt:formatNumber value="${subtotal}" type="currency" currencySymbol="₫"/>--%>
<%--                        </strong>--%>
<%--                    </div>--%>

<%--                    <button id="checkout-btn" type="button" class="primary-btn order-submit btn-block" ${empty cartItems ? 'disabled' : ''}>--%>
<%--                        Tiến hành thanh toán--%>
<%--                    </button>--%>
<%--                </div>--%>
<%--            </div>--%>
            <div class="col-md-4 order-details">
                <div class="section-title text-center">
                    <h3 class="title">Đơn Hàng</h3>
                </div>
                <div class="order-summary">
                    <div class="order-col">
                        <div><strong>Sản Phẩm</strong></div>
                        <div><strong>Giá</strong></div>
                    </div>
                    <div class="order-products">
                    </div>
                    <div class="order-col">
                        <div>Phí vận chuyển</div>
                        <div><strong>Miễn phí</strong></div>
                    </div>
                    <div class="cart-summary-line total">
                        <span>Tổng cộng</span>
                        <strong id="cart-total-display">
                            <fmt:formatNumber value="${subtotal}" type="currency" currencySymbol="₫"/>
                        </strong>
                    </div>
                </div>
                <form id="cart-checkout-form" method="post" action="checkout">
                    <input type="hidden" name="action" value="prepare">
                    <div id="selected-checkout-products"></div>
                    <button id="checkout-btn" type="submit" class="primary-btn order-submit">Tiến hành thanh toán</button>
                </form>
            </div>
        </div>
    </div>
</div>

<div id="newsletter" class="section">
    <div class="container">
        <div class="row">
            <div class="col-md-12">
                <div class="newsletter">
                    <p>Đăng ký nhận <strong>BẢN TIN KHUYẾN MÃI</strong></p>
                    <form>
                        <input class="input" type="email" placeholder="Nhập Email của bạn">
                        <button class="newsletter-btn"><i class="fa fa-envelope"></i> Đăng ký</button>
                    </form>
                    <ul class="newsletter-follow">
                        <li><a href="#"><i class="fa fa-facebook"></i></a></li>
                        <li><a href="#"><i class="fa fa-twitter"></i></a></li>
                        <li><a href="#"><i class="fa fa-instagram"></i></a></li>
                        <li><a href="#"><i class="fa fa-pinterest"></i></a></li>
                    </ul>
                </div>
            </div>
        </div>
    </div>
</div>

<%@ include file="../commons/footer.jsp" %>
<%@ include file="../commons/script.jsp" %>

<script>

    var toggle = null;
    var orderProducts = null;
    var cartQuantitySyncs = {};
    var CART_QTY_SYNC_DELAY = 450;
    var CART_QTY_MAX = 9999; // trần dự phòng khi không biết tồn kho

    // Tồn kho tối đa của dòng giỏ hàng (data-stock); không có thì dùng trần dự phòng.
    function getStockLimit(input) {
        var stock = parseInt(input.getAttribute('data-stock'), 10);
        return isNaN(stock) || stock < 1 ? CART_QTY_MAX : Math.min(stock, CART_QTY_MAX);
    }

    function showQuantityHint(input, message) {
        var row = input.closest('.cart-row');
        var hint = row ? row.querySelector('.cart-qty-hint') : null;
        if (!hint) {
            return;
        }
        if (hint.hideTimer) {
            clearTimeout(hint.hideTimer);
        }
        if (!message) {
            hint.style.display = 'none';
            return;
        }
        hint.textContent = message;
        hint.style.display = 'block';
        hint.hideTimer = setTimeout(function () {
            hint.style.display = 'none';
        }, 3500);
    }

    // Làm sạch ô số lượng: chỉ giữ chữ số, bỏ số 0 đầu, giới hạn 1..tồn kho. Luôn trả về số nguyên an toàn.
    // finalize=false (đang gõ): ô trống được giữ nguyên để người dùng gõ tiếp.
    function normalizeQuantityInput(input, finalize) {
        var stock = getStockLimit(input);
        var digits = String(input.value).replace(/\D/g, '').replace(/^0+/, '');
        var quantity;

        if (digits === '') {
            if (!finalize && String(input.value).trim() === '') {
                return 1;
            }
            quantity = 1;
        } else if (digits.length > 7 || Number(digits) > stock) {
            quantity = stock;
            showQuantityHint(input, 'Chỉ còn ' + stock + ' sản phẩm trong kho');
        } else {
            quantity = Number(digits);
        }

        if (input.value !== String(quantity)) {
            input.value = String(quantity);
        }
        return quantity;
    }

    function renderOrderSummary() {
        if (!orderProducts) {
            return;
        }

        orderProducts.innerHTML = ""; // clear list cu

        const checkboxes = document.querySelectorAll('#cart-page .cart-item-check:not(#toggle-select-all)');

        checkboxes.forEach((checkbox) => {
            if (checkbox.checked) {
                const row = checkbox.closest('tr');
                if (!row) {
                    return;
                }

                const nameEl = row.querySelector('.cart-product-info h4 a');
                const qtyInput = row.querySelector('.cart-qty-input');
                const unitPrice = parseFloat(row.getAttribute('data-unit-price') || '0');
                const qty = qtyInput ? normalizeQuantityInput(qtyInput, false) : 1;
                const name = nameEl ? nameEl.textContent.trim() : '';

                if (!name) {
                    return;
                }

                const lineTotal = unitPrice * qty;
                const div = document.createElement('div');
                div.className = 'order-col';
                div.innerHTML = '<div>' + qty + 'x ' + name + '</div><div>' + formatCurrencyVND(lineTotal) + '</div>';
                orderProducts.appendChild(div);
            }
        });
    }

    // Click tung checkbox con
    document.addEventListener('change', function (e) {
        if (e.target.matches('#cart-page .cart-item-check')) {
            const checkboxes = document.querySelectorAll(
                '#cart-page .cart-item-check:not(#toggle-select-all)'
            );

            if (toggle) {
                toggle.checked = Array.from(checkboxes).every(cb => cb.checked);
            }

            updateCartSummaryFromUI();
            renderOrderSummary();
            syncCheckoutButton();
        }
    });


    function formatCurrencyVND(value) {
        return new Intl.NumberFormat('vi-VN', {style: 'currency', currency: 'VND'}).format(value || 0);
    }

    function updateCartSummaryFromUI() {
        var rows = document.querySelectorAll('#cart-page .cart-row');
        var subtotal = 0;

        rows.forEach(function (row) {
            var qtyInput = row.querySelector('.cart-qty-input');
            var lineTotalCell = row.querySelector('.cart-line-total strong');
            var rowCheckbox = row.querySelector('.cart-item-check');
            var unitPrice = parseFloat(row.getAttribute('data-unit-price') || '0');
            var quantity = normalizeQuantityInput(qtyInput, false);

            var lineTotal = unitPrice * quantity;

            if (lineTotalCell) {
                lineTotalCell.textContent = formatCurrencyVND(lineTotal);
            }

            if (rowCheckbox && rowCheckbox.checked) {
                subtotal += lineTotal;
            }
        });

        var subtotalEl = document.getElementById('cart-subtotal-display');
        var totalEl = document.getElementById('cart-total-display');
        if (subtotalEl) {
            subtotalEl.textContent = formatCurrencyVND(subtotal);
        }
        if (totalEl) {
            totalEl.textContent = formatCurrencyVND(subtotal);
        }
    }

    function updateCartCountDisplay() {
        var rows = document.querySelectorAll('#cart-page .cart-row');
        var countEl = document.getElementById('cart-count-display');
        if (countEl) {
            countEl.textContent = rows.length + ' sản phẩm';
        }
    }

    function renderEmptyCartState() {
        return '' +
            '<div class="cart-empty-state text-center">' +
            '<i class="fa fa-shopping-cart"></i>' +
            '<h4>Giỏ hàng đang trống</h4>' +
            '<p>Hãy thêm sản phẩm để tiếp tục mua sắm.</p>' +
            '<a href="shop" class="primary-btn">Mua sắm ngay</a>' +
            '</div>';
    }

    function syncCartUIState() {
        var rows = document.querySelectorAll('#cart-page .cart-row');
        var itemsContainer = document.getElementById('cart-items-container');
        var actionsPanel = document.getElementById('cart-actions-panel');
        var checkoutBtn = document.getElementById('checkout-btn');

        updateCartCountDisplay();

        if (rows.length > 0) {
            if (actionsPanel) {
                actionsPanel.style.display = '';
            }
            if (checkoutBtn) {
                syncCheckoutButton();
            }
            return;
        }

        if (actionsPanel) {
            actionsPanel.style.display = 'none';
        }
        if (checkoutBtn) {
            checkoutBtn.disabled = true;
        }
        if (itemsContainer) {
            itemsContainer.innerHTML = renderEmptyCartState();
        }
    }

    function getNormalizedQuantity(input) {
        return normalizeQuantityInput(input, true);
    }

    function setRowQuantitySaving(row, saving) {
        var buttons = row.querySelectorAll('.cart-qty-btn');
        buttons.forEach(function (button) {
            button.disabled = saving;
        });
    }

    function getSelectedProductIds() {
        return Array.from(document.querySelectorAll('#cart-page .cart-item-check:not(#toggle-select-all)'))
            .filter(function (checkbox) {
                return checkbox.checked;
            })
            .map(function (checkbox) {
                return checkbox.value;
            });
    }

    function syncCheckoutButton() {
        var checkoutBtn = document.getElementById('checkout-btn');
        if (checkoutBtn) {
            checkoutBtn.disabled = getSelectedProductIds().length === 0;
        }
    }

    function scheduleCartQuantitySync(row) {
        if (!row) {
            return;
        }

        var productId = row.getAttribute('data-product-id');
        var input = row.querySelector('.cart-qty-input');
        if (!productId || !input) {
            return;
        }

        var quantity = getNormalizedQuantity(input);
        var sync = cartQuantitySyncs[productId];
        if (!sync) {
            sync = {
                timer: null,
                inFlight: false,
                queued: false,
                lastSentQuantity: null
            };
            cartQuantitySyncs[productId] = sync;
        }

        sync.queuedQuantity = quantity;

        if (sync.timer) {
            clearTimeout(sync.timer);
        }

        sync.timer = setTimeout(function () {
            flushCartQuantitySync(row);
        }, CART_QTY_SYNC_DELAY);
    }

    function flushCartQuantitySync(row) {
        var productId = row.getAttribute('data-product-id');
        var input = row.querySelector('.cart-qty-input');
        var sync = cartQuantitySyncs[productId];

        if (!productId || !input || !sync) {
            return;
        }

        sync.timer = null;
        if (sync.inFlight) {
            sync.queued = true;
            return;
        }

        var quantity = getNormalizedQuantity(input);
        if (String(sync.lastSentQuantity) === String(quantity)) {
            return;
        }

        sync.inFlight = true;
        setRowQuantitySaving(row, true);

        fetch('${pageContext.request.contextPath}/api/carts/' + encodeURIComponent(productId) + '?qty=' + encodeURIComponent(quantity), {
            method: 'PUT'
        })
            .then(function (response) {
                if (!response.ok) {
                    // Lấy thông báo lỗi của server (vd: "Sản phẩm đã hết hàng") để hiện cho khách
                    return response.json().catch(function () {
                        return {};
                    }).then(function (body) {
                        throw new Error(body.error || 'Không thể cập nhật số lượng. Vui lòng thử lại.');
                    });
                }
                input.setAttribute('data-saved-value', String(quantity));
                sync.lastSentQuantity = quantity;
            })
            .catch(function (error) {
                showQuantityHint(input, error && error.message ? error.message : 'Không thể cập nhật số lượng.');
                input.value = input.getAttribute('data-saved-value') || '1';
                sync.lastSentQuantity = getNormalizedQuantity(input);
                updateCartSummaryFromUI();
                renderOrderSummary();
            })
            .finally(function () {
                sync.inFlight = false;
                setRowQuantitySaving(row, false);

                var latestQuantity = getNormalizedQuantity(input);
                if (sync.queued || String(sync.lastSentQuantity) !== String(latestQuantity)) {
                    sync.queued = false;
                    scheduleCartQuantitySync(row);
                }
            });
    }

    document.addEventListener('DOMContentLoaded', function () {
        var page = document.getElementById('cart-page');
        if (!page) {
            return;
        }

        toggle = document.getElementById('toggle-select-all');
        orderProducts = document.querySelector('.order-products');

        if (toggle) {
            toggle.addEventListener('change', function () {
                const checkboxes = document.querySelectorAll('#cart-page .cart-item-check');
                checkboxes.forEach(cb => cb.checked = this.checked);

                updateCartSummaryFromUI();
                renderOrderSummary();
                syncCheckoutButton();
            });
        }

        page.addEventListener('click', function (event) {
            var target = event.target;
            if (!target.classList.contains('cart-qty-btn')) {
                return;
            }

            var row = target.closest('.cart-row');
            if (!row) {
                return;
            }

            var input = row.querySelector('.cart-qty-input');
            var current = normalizeQuantityInput(input, true);

            if (target.classList.contains('cart-qty-up')) {
                var stock = getStockLimit(input);
                if (current >= stock) {
                    showQuantityHint(input, 'Chỉ còn ' + stock + ' sản phẩm trong kho');
                    input.value = stock;
                } else {
                    input.value = current + 1;
                }
            } else {
                input.value = Math.max(1, current - 1);
            }

            updateCartSummaryFromUI();
            renderOrderSummary();
            scheduleCartQuantitySync(row);
        });

        page.addEventListener('click', function (event) {
            var removeButton = event.target.closest('.cart-remove-btn');
            if (!removeButton) {
                return;
            }

            var row = removeButton.closest('.cart-row');
            if (!row) {
                return;
            }

            var productId = row.getAttribute('data-product-id');
            deleteCartItem(productId).then(function (request) {
                if (request && request.done) {
                    request.done(function () {
                        row.remove();
                        updateCartSummaryFromUI();
                        renderOrderSummary();
                        syncCartUIState();
                        syncCheckoutButton();
                    });
                }
            });
        });

        // Rời khỏi ô số lượng (hoặc bấm Enter): ô trống/không hợp lệ được đưa về số hợp lệ
        page.addEventListener('focusout', function (event) {
            if (event.target.classList.contains('cart-qty-input')) {
                normalizeQuantityInput(event.target, true);
                updateCartSummaryFromUI();
                renderOrderSummary();
                scheduleCartQuantitySync(event.target.closest('.cart-row'));
            }
        });

        page.addEventListener('input', function (event) {
            if (event.target.classList.contains('cart-qty-input')) {
                // Đang xóa ô để gõ số mới: chờ gõ xong (focusout) mới chuẩn hóa và lưu
                if (String(event.target.value).trim() === '') {
                    return;
                }
                updateCartSummaryFromUI();
                renderOrderSummary();
                scheduleCartQuantitySync(event.target.closest('.cart-row'));
            }
        });

        var checkoutForm = document.getElementById('cart-checkout-form');
        if (checkoutForm) {
            checkoutForm.addEventListener('submit', function (event) {
                var productIds = getSelectedProductIds();
                if (productIds.length === 0) {
                    event.preventDefault();
                    alert('Vui lòng chọn ít nhất một sản phẩm để đặt hàng.');
                    return;
                }

                var container = document.getElementById('selected-checkout-products');
                container.innerHTML = '';
                productIds.forEach(function (productId) {
                    var input = document.createElement('input');
                    input.type = 'hidden';
                    input.name = 'productIds';
                    input.value = productId;
                    container.appendChild(input);
                });
            });
        }

        updateCartSummaryFromUI();
        syncCartUIState();
        renderOrderSummary();
        syncCheckoutButton();
    });
</script>

</body>
</html>
