<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>

<c:url var="fallbackProductImage" value="/assets/img/fallback_product_img.jpg"/>
<jsp:useBean id="now" class="java.util.Date" />
<fmt:setLocale value="vi_VN"/>

<style>
    .product {
        display: flex;
        flex-direction: column;
        height: 100%;
        min-height: 500px;
    }

    .product .product-img {
        width: 100%;
        height: 280px;
        overflow: hidden;
        display: flex;
        align-items: center;
        justify-content: center;
        background-color: #f5f5f5;
        position: relative;
    }

    .product .product-img > a {
        display: block;
        width: 100%;
        height: 100%;
    }

    .product .product-img img {
        width: 100%;
        height: 100%;
        object-fit: cover;
        object-position: center;
    }

    .product .product-body {
        flex-grow: 1;
        display: flex;
        flex-direction: column;
        padding: 15px;
    }

    .product .product-name {
        margin: 5px 0;
        min-height: 50px;
        display: block;
        overflow: hidden;
        text-overflow: ellipsis;
    }

    .product .product-name a {
        display: -webkit-box;
        -webkit-line-clamp: 2;
        -webkit-box-orient: vertical;
        overflow: hidden;
        text-overflow: ellipsis;
        width: 100%;
        color: inherit;
        text-decoration: none;
    }

    .product .product-price {
        margin: 5px 0;
        font-weight: bold;
    }

    .product .product-btns {
        margin-top: 10px;
    }

    .product .add-to-cart {
        padding: 10px;
        border-top: 1px solid #eee;
    }
</style>

<!-- product -->
<div class="product-link">
    <div class="product">
        <div class="product-img">
            <a href="${pageContext.request.contextPath}/products?id=${product.id}" title="${product.name}">
                <img src="${not empty product.imageUrl ? product.imageUrl[0] : fallbackProductImage}" alt="${product.name}">
            </a>
            <div class="product-label">
                <c:if test="${product.promotion != null && product.promotion > 0}">
                    <span class="sale">-<c:out value="${product.promotion}"/>%</span>
                </c:if>
                <c:if test="${(now.time - product.createdAt.time) < (3 * 30 * 24 * 60 * 60 * 1000)}">
                    <span class="new">MỚI</span>
                </c:if>
            </div>
        </div>
        <div class="product-body">
            <p class="product-category"><c:out value="${product.category}" default="N/A"/></p>
            <h3 class="product-name">
                <a href="${pageContext.request.contextPath}/products?id=${product.id}"  title="${product.name}">
                    <c:out value="${product.name}"/>
                </a>
            </h3>
            <h4 class="product-price">
                <c:choose>
                    <c:when test="${product.price != null}">
                        <c:set var="newPrice" value="${product.price - (product.price * product.promotion / 100)}"/>

                        <fmt:formatNumber
                            value="${newPrice}"
                            type="currency"
                            currencySymbol="₫" />
                    </c:when>
                    <c:otherwise>Liên Hệ</c:otherwise>
                </c:choose>
                <c:if test="${product.promotion != null && product.promotion > 0}">
                    <del class="product-old-price">
                        <fmt:formatNumber
                                value="${product.price}"
                                type="currency"
                                currencySymbol="₫" /></del>
                </c:if>
            </h4>
            <div class="product-rating">

                <c:choose>
                    <c:when test="${product.reviewScore != 0}">
                        <c:forEach begin="1" end="${product.reviewScore}" var="i">
                            <i class="fa fa-star"></i>
                        </c:forEach>
                        <c:forEach begin="${product.reviewScore + 1}" end="5" var="i">
                            <i class="fa fa-star-o"></i>
                        </c:forEach>
                    </c:when>
                    <c:otherwise>
                        <c:forEach begin="1" end="5" var="i">
                            <i class="fa fa-star-o"></i>
                        </c:forEach>
                    </c:otherwise>
                </c:choose>


            </div>
            <c:set var="isWishlisted" value="false"/>
            <c:forEach var="wishlistItem" items="${sessionScope.wishlist}">
                <c:if test="${wishlistItem.id == product.id}">
                    <c:set var="isWishlisted" value="true"/>
                </c:if>
            </c:forEach>
            <div class="product-btns">
                <button type="button" class="add-to-wishlist ${isWishlisted ? 'is-active' : ''}" data-product-id="${product.id}">
                    <i class="fa ${isWishlisted ? 'fa-heart' : 'fa-heart-o'}"></i><span
                        class="tooltipp">Thêm yêu thích</span>
                </button>
                <button class="add-to-compare"><i class="fa fa-exchange"></i><span
                        class="tooltipp">Thêm so sánh</span>
                </button>
                <button class="quick-view"><i class="fa fa-eye"></i><span class="tooltipp">Xem nhanh</span></button>
            </div>
        </div>
        <div class="add-to-cart">
            <c:choose>
                <c:when test="${product.quantity != null && product.quantity > 0}">
                    <button id="addToCartBtn" type="button" class="add-to-cart-btn" onclick="addToCart(${product.id}, 1)"><i class="fa fa-shopping-cart" ></i>Thêm Vào Giỏ</button>
                </c:when>
                <c:otherwise>
                    <button type="button" class="add-to-cart-btn out-of-stock-btn" disabled
                            style="opacity:.6;cursor:not-allowed;background:#999;border-color:#999;"><i class="fa fa-ban"></i> Hết hàng</button>
                </c:otherwise>
            </c:choose>
        </div>
    </div>
</div>



