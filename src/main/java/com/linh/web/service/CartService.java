package com.linh.web.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.linh.web.dto.response.CartItemResponse;
import com.linh.web.model.Cart;
import com.linh.web.model.CartItem;
import com.linh.web.model.Product;
import com.linh.web.repository.CartItemRepository;
import com.linh.web.repository.CartRepository;
import com.linh.web.repository.ProductRepository;

public class CartService {

	public static final String OUT_OF_STOCK_MESSAGE = "Sản phẩm đã hết hàng";

	/** Ném ra khi sản phẩm hết hàng hoặc số lượng yêu cầu vượt tồn kho. */
	public static class OutOfStockException extends RuntimeException {
		public OutOfStockException() {
			super(OUT_OF_STOCK_MESSAGE);
		}
	}

	private final CartRepository cartRepository = new CartRepository();
	private final ProductService productService = new ProductService();
	private final CartItemRepository cartItemRepository = new CartItemRepository();
	private final ProductRepository productRepository = new ProductRepository();

	public List<CartItemResponse> getCartItems(Long userId) {

		List<CartItem> cartItems = cartRepository.findItemsByUserId(userId);

		List<CartItemResponse> cartItemResponses = new ArrayList<>();
		for (CartItem cartItem : cartItems) {
			var product = productService.getProductById(cartItem.getProductId());
			if (product == null) {
				continue;
			}

			CartItemResponse cartItemResponse = CartItemResponse.builder()
					.id(cartItem.getId())
					.product(product)
					.quantity(cartItem.getQuantity())
					.build();
			cartItemResponses.add(cartItemResponse);
		}
		return cartItemResponses;
	}

	public List<CartItemResponse> getCartItems(Long userId, Set<Long> productIds) {
		List<CartItemResponse> cartItems = getCartItems(userId);
		if (productIds == null || productIds.isEmpty()) {
			return new ArrayList<>();
		}

		return cartItems.stream()
				.filter(item -> item.getProduct() != null && productIds.contains(item.getProduct().getId()))
				.toList();
	}

	public boolean addToCart(Long id, Long productId, Long qty) {

		if (id == null) {
			return false;
		}

		Cart cart = cartRepository.findOrCreateByUserId(id);

		if (cart == null) {
			return false;
		}

		if (productId == null) {
			return false;
		}

		Product product = productRepository.findById(productId);

		if (product == null) {
			return false;
		}

		long requested = qty == null ? 1 : qty;
		long stock = product.getQuantity() == null ? 0L : product.getQuantity();
		// BUG-02: sản phẩm hết hàng (tồn kho = 0) không được vào giỏ
		if (stock <= 0) {
			throw new OutOfStockException();
		}

		List<CartItem> cartItems = cartRepository.findItemsByUserId(id);
		for (CartItem cartItem : cartItems) {
			if (cartItem.getProductId().equals(productId)) {
				long newQuantity = cartItem.getQuantity() + requested;
				// số lượng trong giỏ cộng thêm không được vượt tồn kho
				if (newQuantity > stock) {
					throw new OutOfStockException();
				}
				cartItem.setQuantity(newQuantity);
				cartItemRepository.update(cartItem);
				return true;
			}

		}

		if (requested > stock) {
			throw new OutOfStockException();
		}

		CartItem cartItem = CartItem.builder()
				.cartId(cart.getId())
				.productId(productId)
				.quantity(qty == null ? 1 : qty)
				.build();

		cartItemRepository.save(cartItem);

		return true;

	}

	public void delete(String productIds, Long userId) {

		cartItemRepository.delete(productIds, userId);

	}

	public boolean updateQuantity(Long userId, Long productId, Long quantity) {
		if (userId == null || productId == null || quantity == null || quantity <= 0) {
			return false;
		}

		Product product = productRepository.findById(productId);
		long stock = product == null || product.getQuantity() == null ? 0L : product.getQuantity();
		if (quantity > stock) {
			throw new OutOfStockException();
		}

		return cartItemRepository.updateQuantityByUserAndProduct(userId, productId, quantity);
	}
}
