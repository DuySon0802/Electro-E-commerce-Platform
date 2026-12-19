package com.linh.web.service;

import com.linh.web.dto.response.CartItemResponse;
import com.linh.web.dto.response.ProductResponse;
import com.linh.web.model.Order;
import com.linh.web.model.OrderItem;
import com.linh.web.repository.OrderRepository;
import com.linh.web.repository.ReviewRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class BusinessCriticalFlowsIT {

    @Test
    void checkoutCodShouldCreatePendingOrderWithCartItems() throws Exception {
        OrderRepository orderRepository = mock(OrderRepository.class);
        CartService cartService = mock(CartService.class);
        OrderService orderService = orderService(orderRepository, cartService);

        when(cartService.getCartItems(10L)).thenReturn(List.of(
                cartItem(1L, "Laptop", 12_000_000D, 1L),
                cartItem(2L, "Mouse", 300_000D, 2L)
        ));
        when(orderRepository.create(any(Order.class), anyList())).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setId(101L);
            return order;
        });

        OrderService.CheckoutResult result = orderService.checkout(
                10L,
                "Nguyen Van A",
                "0900000000",
                "Ha Noi",
                "COD",
                Set.of()
        );

        assertEquals(OrderService.CheckoutStatus.SUCCESS, result.status());
        assertNotNull(result.order());
        assertEquals(101L, result.order().getId());

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<OrderItem>> itemsCaptor = ArgumentCaptor.forClass((Class) List.class);
        verify(orderRepository).create(orderCaptor.capture(), itemsCaptor.capture());

        assertEquals("PENDING", orderCaptor.getValue().getStatus());
        assertEquals(12_600_000D, orderCaptor.getValue().getTotalPrice());
        assertEquals(2, itemsCaptor.getValue().size());
        assertEquals("Ha Noi", orderCaptor.getValue().getAddress());
        assertEquals("COD", orderCaptor.getValue().getPaymentMethod());
        assertNull(orderCaptor.getValue().getTransactionCode());
    }

    @Test
    void checkoutCardShouldCreatePaidOrderWhenPaymentIsValid() throws Exception {
        OrderRepository orderRepository = mock(OrderRepository.class);
        CartService cartService = mock(CartService.class);
        OrderService orderService = orderService(orderRepository, cartService);

        when(cartService.getCartItems(20L)).thenReturn(List.of(cartItem(3L, "Phone", 9_000_000D, 1L)));
        when(orderRepository.create(any(Order.class), anyList())).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setId(202L);
            return order;
        });

        OrderService.CheckoutResult result = orderService.checkout(
                20L,
                "Tran Thi B",
                "0911111111",
                "Da Nang",
                new OrderService.PaymentRequest("MOCK_CARD", "TRAN THI B", "4242424242424242", "12/99", "123", null),
                Set.of()
        );

        assertEquals(OrderService.CheckoutStatus.SUCCESS, result.status());
        assertNotNull(result.transactionId());

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).create(orderCaptor.capture(), anyList());
        assertEquals("PAID", orderCaptor.getValue().getStatus());
        assertEquals("Da Nang", orderCaptor.getValue().getAddress());
        assertEquals("MOCK_CARD", orderCaptor.getValue().getPaymentMethod());
        assertEquals(result.transactionId(), orderCaptor.getValue().getTransactionCode());
    }

    @Test
    void checkoutBankTransferShouldSavePendingOrderWithTransferContentAsTransactionCode() throws Exception {
        OrderRepository orderRepository = mock(OrderRepository.class);
        CartService cartService = mock(CartService.class);
        OrderService orderService = orderService(orderRepository, cartService);

        when(cartService.getCartItems(21L)).thenReturn(List.of(cartItem(4L, "Tablet", 5_000_000D, 1L)));
        when(orderRepository.create(any(Order.class), anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        OrderService.CheckoutResult result = orderService.checkout(
                21L,
                "Pham Van D",
                "0933333333",
                "Hue",
                new OrderService.PaymentRequest("BANK_TRANSFER", null, null, null, null, "  ELECTRO 21 12345678  "),
                Set.of()
        );

        assertEquals(OrderService.CheckoutStatus.SUCCESS, result.status());

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).create(orderCaptor.capture(), anyList());
        Order saved = orderCaptor.getValue();
        assertEquals("PENDING", saved.getStatus());
        assertEquals("Hue", saved.getAddress());
        assertEquals("BANK_TRANSFER", saved.getPaymentMethod());
        assertEquals("ELECTRO 21 12345678", saved.getTransactionCode());
        assertEquals("Chuyển khoản ngân hàng", saved.getPaymentMethodLabel());
    }

    @Test
    void checkoutBankTransferShouldRejectContentLongerThanTransactionCodeColumn() throws Exception {
        OrderRepository orderRepository = mock(OrderRepository.class);
        CartService cartService = mock(CartService.class);
        OrderService orderService = orderService(orderRepository, cartService);

        when(cartService.getCartItems(22L)).thenReturn(List.of(cartItem(4L, "Tablet", 5_000_000D, 1L)));

        OrderService.CheckoutResult result = orderService.checkout(
                22L,
                "Pham Van E",
                "0944444444",
                "Hue",
                new OrderService.PaymentRequest("BANK_TRANSFER", null, null, null, null, "X".repeat(51)),
                Set.of()
        );

        assertEquals(OrderService.CheckoutStatus.INVALID_INPUT, result.status());
        verify(orderRepository, never()).create(any(Order.class), anyList());
    }

    @Test
    void checkoutDeclinedCardShouldNotSaveOrder() throws Exception {
        OrderRepository orderRepository = mock(OrderRepository.class);
        CartService cartService = mock(CartService.class);
        OrderService orderService = orderService(orderRepository, cartService);

        when(cartService.getCartItems(23L)).thenReturn(List.of(cartItem(3L, "Phone", 9_000_000D, 1L)));

        OrderService.CheckoutResult result = orderService.checkout(
                23L,
                "Vo Thi F",
                "0955555555",
                "Hue",
                new OrderService.PaymentRequest("MOCK_CARD", "VO THI F", "4000000000000002", "12/99", "123", null),
                Set.of()
        );

        assertEquals(OrderService.CheckoutStatus.PAYMENT_DECLINED, result.status());
        verify(orderRepository, never()).create(any(Order.class), anyList());
    }

    @Test
    void paymentMethodLabelShouldHandleKnownUnknownAndMissingValues() {
        assertEquals("Thanh toán khi nhận hàng", Order.paymentMethodLabel("COD"));
        assertEquals("Thẻ thanh toán", Order.paymentMethodLabel("mock_card"));
        assertEquals("Chuyển khoản ngân hàng", Order.paymentMethodLabel("BANK_TRANSFER"));
        assertEquals("Không xác định", Order.paymentMethodLabel(null));
        assertEquals("PAYPAL", Order.paymentMethodLabel("PAYPAL"));
    }

    @Test
    void checkoutSelectedProductsShouldOnlyUseSelectedCartItems() throws Exception {
        OrderRepository orderRepository = mock(OrderRepository.class);
        CartService cartService = mock(CartService.class);
        OrderService orderService = orderService(orderRepository, cartService);

        Set<Long> selectedProductIds = Set.of(7L);
        when(cartService.getCartItems(30L, selectedProductIds)).thenReturn(List.of(
                cartItem(7L, "Keyboard", 700_000D, 1L)
        ));
        when(orderRepository.create(any(Order.class), anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        OrderService.CheckoutResult result = orderService.checkout(
                30L,
                "Le Van C",
                "0922222222",
                "Can Tho",
                "COD",
                selectedProductIds
        );

        assertEquals(OrderService.CheckoutStatus.SUCCESS, result.status());

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<OrderItem>> itemsCaptor = ArgumentCaptor.forClass((Class) List.class);
        verify(orderRepository).create(orderCaptor.capture(), itemsCaptor.capture());
        assertEquals(700_000D, orderCaptor.getValue().getTotalPrice());
        assertEquals(1, itemsCaptor.getValue().size());
        assertEquals(7L, itemsCaptor.getValue().get(0).getProductId());
    }

    @Test
    void customerCanCancelPendingOrderAndStatusBecomesCancelled() throws Exception {
        OrderRepository orderRepository = mock(OrderRepository.class);
        OrderService orderService = orderService(orderRepository, mock(CartService.class));

        when(orderRepository.findByIdAndUserId(301L, 40L)).thenReturn(Order.builder()
                .id(301L)
                .userId(40L)
                .status("PENDING")
                .build());
        when(orderRepository.updateStatus(301L, "CANCELLED")).thenReturn(true);

        assertTrue(orderService.cancelOrder(301L, 40L));
        verify(orderRepository).updateStatus(301L, "CANCELLED");
    }

    @Test
    void checkoutShouldReturnOutOfStockWhenStockRunsOutWhileCreatingOrder() throws Exception {
        OrderRepository orderRepository = mock(OrderRepository.class);
        CartService cartService = mock(CartService.class);
        OrderService orderService = orderService(orderRepository, cartService);

        when(cartService.getCartItems(60L)).thenReturn(List.of(cartItem(9L, "Tai nghe", 500000D, 1L)));
        when(orderRepository.create(any(Order.class), anyList()))
                .thenThrow(new OrderRepository.InsufficientStockException(9L));

        OrderService.CheckoutResult result = orderService.checkout(
                60L, "Nguyen Van A", "0900000000", "Ha Noi", "COD", null);

        assertEquals(OrderService.CheckoutStatus.OUT_OF_STOCK, result.status());
        assertNull(result.order());
        assertTrue(result.message().contains("Tai nghe"));
    }

    @Test
    void adminCompleteActionShouldMoveOrderToCompleted() throws Exception {
        OrderRepository orderRepository = mock(OrderRepository.class);
        OrderService orderService = orderService(orderRepository, mock(CartService.class));

        when(orderRepository.updateStatus(401L, "COMPLETED")).thenReturn(true);

        assertTrue(orderService.adminUpdateStatus(401L, "complete"));
        verify(orderRepository).updateStatus(401L, "COMPLETED");
    }

    @Test
    void completedBuyerCanCreateOneProductReview() throws Exception {
        ReviewRepository reviewRepository = mock(ReviewRepository.class);
        OrderRepository orderRepository = mock(OrderRepository.class);
        ReviewService reviewService = reviewService(reviewRepository, orderRepository);

        when(orderRepository.hasCompletedOrderContainingProduct(50L, 8L)).thenReturn(true);
        when(reviewRepository.existsByProductIdAndUserId(8L, 50L)).thenReturn(false);
        when(reviewRepository.create(8L, 50L, "San pham tot", 5)).thenReturn(true);

        assertTrue(reviewService.addReview(8L, 50L, "San pham tot", 5));
        verify(reviewRepository).create(8L, 50L, "San pham tot", 5);
    }

    private OrderService orderService(OrderRepository orderRepository, CartService cartService) throws Exception {
        OrderService orderService = new OrderService();
        setField(orderService, "orderRepository", orderRepository);
        setField(orderService, "cartService", cartService);
        return orderService;
    }

    private ReviewService reviewService(ReviewRepository reviewRepository, OrderRepository orderRepository) throws Exception {
        ReviewService reviewService = new ReviewService(reviewRepository, mock(UserService.class));
        setField(reviewService, "orderRepository", orderRepository);
        return reviewService;
    }

    private CartItemResponse cartItem(Long productId, String productName, Double price, Long quantity) {
        return CartItemResponse.builder()
                .product(ProductResponse.builder()
                        .id(productId)
                        .name(productName)
                        .price(price)
                        .quantity(100L)
                        .build())
                .quantity(quantity)
                .build();
    }

    private void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
