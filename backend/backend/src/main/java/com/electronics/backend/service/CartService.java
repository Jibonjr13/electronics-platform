package com.electronics.backend.service;

import com.electronics.backend.dto.CartItemRequest;
import com.electronics.backend.dto.CartItemResponse;
import com.electronics.backend.dto.CartQuantityUpdateRequest;
import com.electronics.backend.dto.CartResponse;

import com.electronics.backend.entity.Cart;
import com.electronics.backend.entity.CartItem;
import com.electronics.backend.entity.Product;
import com.electronics.backend.entity.User;
import com.electronics.backend.entity.ProductDiscount;
import com.electronics.backend.entity.FlashSaleItem;
import com.electronics.backend.enums.DiscountStatus;
import com.electronics.backend.enums.DiscountType;
import com.electronics.backend.repository.ProductDiscountRepository;
import com.electronics.backend.repository.FlashSaleItemRepository;

import com.electronics.backend.enums.ProductPriceStatus;

import com.electronics.backend.repository.CartItemRepository;
import com.electronics.backend.repository.CartRepository;
import com.electronics.backend.repository.ProductRepository;
import com.electronics.backend.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final ProductDiscountRepository productDiscountRepository;
    private final FlashSaleItemRepository flashSaleItemRepository;

    public CartService(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            ProductRepository productRepository,
            UserRepository userRepository,
            ProductDiscountRepository productDiscountRepository,
            FlashSaleItemRepository flashSaleItemRepository
    ) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.productDiscountRepository = productDiscountRepository;
        this.flashSaleItemRepository = flashSaleItemRepository;
    }

    // ==========================================
    // ADD PRODUCT TO CART
    // ==========================================

    @Transactional
    public CartResponse addToCart(
            String email,
            CartItemRequest request
    ) {

        // Lock order: User -> Cart -> Cart Items -> Product
        User user = getUserForUpdate(email);

        Cart cart = getOrCreateCartForUpdate(user);

        List<CartItem> cartItems = lockCartItems(cart);

        Product product = productRepository
                .findByIdForUpdate(request.productId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product not found"
                ));

        validateProduct(product);
        validateStock(product, request.quantity());

        CartItem item = findCartItem(
                cartItems,
                product.getId()
        );

        int newQuantity = request.quantity();

        if (item != null) {
            try {
                newQuantity = Math.addExact(
                        item.getQuantity(),
                        request.quantity()
                );
            } catch (ArithmeticException exception) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Requested quantity is too large"
                );
            }
        }

        validateStock(product, newQuantity);
        validateFlashSaleLimit(product, newQuantity);

        if (item == null) {
            item = new CartItem();
            item.setCart(cart);
            item.setProduct(product);
        }

        item.setQuantity(newQuantity);

        cartItemRepository.save(item);

        return toResponse(cart);
    }

    // ==========================================
    // GET CART
    // ==========================================

    @Transactional(readOnly = true)
    public CartResponse getCart(String email) {

        User user = getUser(email);

        Cart cart = cartRepository
                .findByUser_Id(user.getId())
                .orElse(null);

        if (cart == null) {
            return new CartResponse(
                    null,
                    List.of(),
                    0,
                    BigDecimal.ZERO,
                    false
            );
        }

        return toResponse(cart);
    }

    // ==========================================
    // UPDATE CART ITEM QUANTITY
    // ==========================================

    @Transactional
    public CartResponse updateQuantity(
            String email,
            Long productId,
            CartQuantityUpdateRequest request
    ) {

        User user = getUserForUpdate(email);

        Cart cart = getExistingCartForUpdate(user);

        List<CartItem> cartItems = lockCartItems(cart);

        CartItem item = findCartItem(
                cartItems,
                productId
        );

        if (item == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Product not found in cart"
            );
        }

        Product product = productRepository
                .findByIdForUpdate(productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product not found"
                ));

        validateProduct(product);
        validateStock(product, request.quantity());
        validateFlashSaleLimit(product, request.quantity());

        item.setQuantity(request.quantity());

        cartItemRepository.save(item);

        return toResponse(cart);
    }

    // ==========================================
    // REMOVE PRODUCT FROM CART
    // ==========================================

    @Transactional
    public void removeFromCart(
            String email,
            Long productId
    ) {

        User user = getUserForUpdate(email);

        Cart cart = getExistingCartForUpdate(user);

        List<CartItem> cartItems = lockCartItems(cart);

        CartItem item = findCartItem(
                cartItems,
                productId
        );

        if (item == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Product not found in cart"
            );
        }

        cartItemRepository.delete(item);
    }

    // ==========================================
    // CLEAR CART
    // ==========================================

    @Transactional
    public void clearCart(String email) {

        User user = getUserForUpdate(email);

        Cart cart = getExistingCartForUpdate(user);

        lockCartItems(cart);

        cartItemRepository.deleteAllByCart_Id(cart.getId());
    }

    // ==========================================
    // USER HELPERS
    // ==========================================

    private User getUser(String email) {

        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));
    }

    private User getUserForUpdate(String email) {

        return userRepository.findByEmailForUpdate(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));
    }

    // ==========================================
    // CART HELPERS
    // ==========================================

    private Cart getOrCreateCartForUpdate(User user) {

        return cartRepository
                .findByUserIdForUpdate(user.getId())
                .orElseGet(() -> {
                    Cart cart = new Cart();
                    cart.setUser(user);

                    return cartRepository.save(cart);
                });
    }

    private Cart getExistingCartForUpdate(User user) {

        return cartRepository
                .findByUserIdForUpdate(user.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Cart not found"
                ));
    }

    private List<CartItem> lockCartItems(Cart cart) {

        return cartItemRepository
                .findAllByCartIdForUpdate(cart.getId());
    }

    private CartItem findCartItem(
            List<CartItem> cartItems,
            Long productId
    ) {

        return cartItems.stream()
                .filter(item ->
                        item.getProduct().getId().equals(productId)
                )
                .findFirst()
                .orElse(null);
    }

    // ==========================================
    // PRODUCT VALIDATION
    // ==========================================

    private void validateProduct(Product product) {

        if (!product.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Inactive product cannot be added to cart"
            );
        }

        if (product.getPriceStatus() == ProductPriceStatus.TBA) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Product price is not available yet and cannot be added to cart"
            );
        }

        if (product.getPrice() == null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Product price is not available"
            );
        }
    }

    private void validateFlashSaleLimit(Product product, int quantity) {
        if (product.getPriceStatus() != ProductPriceStatus.AVAILABLE || product.getPrice() == null) return;
        LocalDateTime now = LocalDateTime.now();
        FlashSaleItem sale = flashSaleItemRepository.findActiveForProduct(product.getId(), now).orElse(null);
        if (sale == null) return;
        int remaining = sale.getQuantityLimit() - sale.getReservedQuantity() - sale.getSoldQuantity();
        if (remaining <= 0) return;
        BigDecimal effectivePrice = product.getPrice();
        ProductDiscount discount = productDiscountRepository
                .findByProduct_IdAndStatus(product.getId(), DiscountStatus.ENABLED)
                .filter(value -> !now.isBefore(value.getStartsAt()) && now.isBefore(value.getEndsAt()))
                .orElse(null);
        if (discount != null) {
            BigDecimal reduction = discount.getDiscountType() == DiscountType.PERCENTAGE
                    ? effectivePrice.multiply(discount.getDiscountValue()).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP)
                    : discount.getDiscountValue().setScale(2, RoundingMode.HALF_UP);
            effectivePrice = effectivePrice.subtract(reduction.max(BigDecimal.ZERO).min(effectivePrice));
        }
        if (sale.getSalePrice().compareTo(effectivePrice) <= 0 && quantity > remaining) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only " + remaining + " flash-sale units remain for " + product.getName());
        }
    }

    private void validateStock(
            Product product,
            int quantity
    ) {

        if (quantity <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Quantity must be greater than zero"
            );
        }

        if (quantity > product.getStockQuantity()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Requested quantity exceeds available stock"
            );
        }
    }

    // ==========================================
    // CART RESPONSE MAPPING
    // ==========================================

    private CartResponse toResponse(Cart cart) {

        List<CartItem> cartItems =
                cartItemRepository.findAllByCart_Id(cart.getId());

        List<CartItemResponse> items = cartItems.stream()
                .map(this::toItemResponse)
                .toList();

        int totalQuantity = cartItems.stream()
                .mapToInt(CartItem::getQuantity)
                .sum();

        boolean containsTbaItems = items.stream()
                .anyMatch(item ->
                        item.priceStatus() == ProductPriceStatus.TBA
                );

        BigDecimal subtotal = null;

        if (!containsTbaItems) {
            subtotal = items.stream()
                    .map(CartItemResponse::lineTotal)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        return new CartResponse(
                cart.getId(),
                items,
                totalQuantity,
                subtotal,
                containsTbaItems
        );
    }

    private CartItemResponse toItemResponse(CartItem item) {

        Product product = item.getProduct();

        ProductPriceStatus priceStatus = product.getPriceStatus();

        BigDecimal originalPrice = product.getPrice();
        BigDecimal price = originalPrice;
        BigDecimal discountAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal discountPercentage = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        boolean discountActive = false;
        boolean flashSaleActive = false;
        Integer flashSaleRemaining = null;
        LocalDateTime now = LocalDateTime.now();

        if (priceStatus == ProductPriceStatus.AVAILABLE && originalPrice != null) {
            ProductDiscount discount = productDiscountRepository
                    .findByProduct_IdAndStatus(product.getId(), DiscountStatus.ENABLED)
                    .filter(value -> !now.isBefore(value.getStartsAt()) && now.isBefore(value.getEndsAt()))
                    .orElse(null);
            if (discount != null) {
                BigDecimal reduction = discount.getDiscountType() == DiscountType.PERCENTAGE
                        ? originalPrice.multiply(discount.getDiscountValue()).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP)
                        : discount.getDiscountValue().setScale(2, RoundingMode.HALF_UP);
                price = originalPrice.subtract(reduction.max(BigDecimal.ZERO).min(originalPrice));
            }
            FlashSaleItem sale = flashSaleItemRepository.findActiveForProduct(product.getId(), now).orElse(null);
            if (sale != null) {
                int remaining = Math.max(0, sale.getQuantityLimit() - sale.getReservedQuantity() - sale.getSoldQuantity());
                BigDecimal salePrice = sale.getSalePrice();
                if (remaining > 0 && salePrice.compareTo(price) <= 0) {
                    price = salePrice;
                    flashSaleActive = true;
                    flashSaleRemaining = remaining;
                }
            }
            discountAmount = originalPrice.subtract(price).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
            discountActive = discountAmount.signum() > 0;
            if (originalPrice.signum() > 0) discountPercentage = discountAmount.multiply(new BigDecimal("100")).divide(originalPrice, 2, RoundingMode.HALF_UP);
        }

        BigDecimal lineTotal = null;
        if (priceStatus == ProductPriceStatus.AVAILABLE && price != null) {
            lineTotal = price.multiply(BigDecimal.valueOf(item.getQuantity())).setScale(2, RoundingMode.HALF_UP);
        }

        return new CartItemResponse(item.getId(), product.getId(), product.getName(), product.getSku(),
                price, priceStatus, item.getQuantity(), lineTotal, product.getStockQuantity(), product.getImageUrl(),
                originalPrice, discountAmount, discountPercentage, discountActive, flashSaleActive, flashSaleRemaining);
    }
}