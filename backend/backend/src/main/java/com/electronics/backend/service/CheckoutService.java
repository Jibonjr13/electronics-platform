
package com.electronics.backend.service;

import com.electronics.backend.dto.CheckoutRequest;
import com.electronics.backend.dto.CheckoutResponse;
import com.electronics.backend.dto.EmiOfferResponse;

import com.electronics.backend.entity.Address;
import com.electronics.backend.entity.Cart;
import com.electronics.backend.entity.CartItem;
import com.electronics.backend.entity.Order;
import com.electronics.backend.entity.OrderItem;
import com.electronics.backend.entity.OrderStatusHistory;
import com.electronics.backend.entity.Payment;
import com.electronics.backend.entity.Product;
import com.electronics.backend.entity.ShippingMethod;
import com.electronics.backend.entity.User;

import com.electronics.backend.enums.ProductPriceStatus;
import com.electronics.backend.enums.OrderActorType;
import com.electronics.backend.enums.OrderStatus;
import com.electronics.backend.enums.PaymentMethod;
import com.electronics.backend.enums.PaymentStatus;

import com.electronics.backend.repository.AddressRepository;
import com.electronics.backend.repository.CartItemRepository;
import com.electronics.backend.repository.CartRepository;
import com.electronics.backend.repository.OrderRepository;
import com.electronics.backend.repository.PaymentRepository;
import com.electronics.backend.repository.ProductRepository;
import com.electronics.backend.repository.ShippingMethodRepository;
import com.electronics.backend.repository.UserRepository;
import com.electronics.backend.repository.CouponRedemptionRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class CheckoutService {

    private static final BigDecimal ZERO =
            new BigDecimal("0.00");

    private static final BigDecimal MIN_ONLINE_AMOUNT =
            new BigDecimal("10.00");

    private static final BigDecimal MAX_ONLINE_AMOUNT =
            new BigDecimal("500000.00");

    private static final int ONLINE_ORDER_EXPIRATION_MINUTES = 15;

    private static final String PAYMENT_GATEWAY = "SSLCOMMERZ";

    private static final Pattern IDEMPOTENCY_KEY_PATTERN =
            Pattern.compile("^[A-Za-z0-9._:-]{16,100}$");

    private final UserRepository userRepository;
    private final AddressRepository addressRepository;
    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final ShippingMethodRepository shippingMethodRepository;
    private final NotificationService notificationService;
    private final CouponCheckoutService couponCheckoutService;
    private final CouponRedemptionRepository couponRedemptionRepository;
    private final EmiOfferService emiOfferService;

    @Transactional
    public CheckoutResponse createCheckout(
            String email,
            String idempotencyKey,
            CheckoutRequest request
    ) {

        // 1. Validate idempotency key.
        validateIdempotencyKey(idempotencyKey);

        // 2. Validate request.
        if (request == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Checkout request is required"
            );
        }

        if (request.addressId() == null || request.addressId() <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A valid shipping address is required"
            );
        }

        if (request.paymentMethod() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Payment method is required"
            );
        }

        if (request.shippingMethodId() != null
                && request.shippingMethodId() <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid shipping method ID"
            );
        }

        // 3. Lock customer row first.
        User user = userRepository.findByEmailForUpdate(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));

        // 4. Idempotency check before accessing cart or resolving
        // a new shipping method.
        var existingOrder = orderRepository
                .findByCheckoutIdempotencyKey(idempotencyKey);

        if (existingOrder.isPresent()) {

            Order order = existingOrder.get();

            if (!order.getUser().getId().equals(user.getId())) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Idempotency key has already been used"
                );
            }

            return returnExistingCheckout(order, request);
        }

        PaymentMethod paymentMethod = request.paymentMethod();

        if ((request.emiOfferId() == null) != (request.emiSelectedInstallment() == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Select both an EMI offer and installment tenure");
        }
        if (request.emiOfferId() != null && paymentMethod != PaymentMethod.ONLINE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "EMI is available only with online payment");
        }

        // 5. Resolve shipping method from database.
        ShippingMethod shippingMethod;

        if (request.shippingMethodId() != null) {

            shippingMethod = shippingMethodRepository
                    .findByIdAndActiveTrue(request.shippingMethodId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Selected shipping method is unavailable"
                    ));

        } else {

            shippingMethod = shippingMethodRepository
                    .findByDefaultMethodTrueAndActiveTrue()
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.SERVICE_UNAVAILABLE,
                            "No default shipping method is configured"
                    ));
        }

        // Shipping charge is always calculated by the backend.
        BigDecimal shippingCost = shippingMethod.getDeliveryCharge();

        if (shippingCost == null || shippingCost.signum() < 0) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Invalid shipping charge configuration"
            );
        }

        // 6. Verify address ownership.
        Address address = addressRepository
                .findByIdAndUserId(request.addressId(), user.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Shipping address not found"
                ));

        // 7. Lock cart.
        Cart cart = cartRepository.findByUserIdForUpdate(user.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Your cart is empty"
                ));

        // 8. Lock cart items.
        List<CartItem> cartItems =
                cartItemRepository.findAllByCartIdForUpdate(cart.getId());

        if (cartItems.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Your cart is empty"
            );
        }

        // 9. Lock products in ascending ID order.
        List<Long> productIds = cartItems.stream()
                .map(item -> {

                    if (item.getProduct() == null
                            || item.getProduct().getId() == null) {
                        throw new ResponseStatusException(
                                HttpStatus.CONFLICT,
                                "A product in your cart is no longer available"
                        );
                    }

                    return item.getProduct().getId();
                })
                .distinct()
                .sorted(Comparator.naturalOrder())
                .toList();

        Map<Long, Product> lockedProducts = new HashMap<>();

        for (Long productId : productIds) {

            Product product = productRepository
                    .findByIdForUpdate(productId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "A product in your cart is no longer available"
                    ));

            lockedProducts.put(productId, product);
        }

        // 10. Validate stock and product state before pricing.
        for (CartItem cartItem : cartItems) {
            Product product = lockedProducts.get(cartItem.getProduct().getId());
            int quantity = cartItem.getQuantity();
            if (quantity <= 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Invalid cart quantity");
            }
            if (!product.isActive()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        product.getName() + " is no longer available");
            }
            if (product.getPriceStatus() == ProductPriceStatus.TBA) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Price is not announced yet for " + product.getName());
            }
            if (product.getStockQuantity() == null || product.getStockQuantity() < quantity) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Insufficient stock for " + product.getName());
            }
            if (product.getPrice() == null || product.getPrice().signum() < 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Invalid product price for " + product.getName());
            }
        }

        LocalDateTime now = LocalDateTime.now();
        CouponCheckoutService.Pricing pricing = couponCheckoutService.calculate(
                user, cartItems, lockedProducts, request, now);
        BigDecimal subtotal = pricing.subtotal();
        BigDecimal productDiscountAmount = pricing.productDiscount();
        BigDecimal couponDiscountAmount = pricing.couponDiscount();
        List<OrderItem> orderItems = new ArrayList<>();

        for (CartItem cartItem : cartItems) {
            CouponCheckoutService.Line line = pricing.lines().get(cartItem.getId());
            OrderItem orderItem = new OrderItem();
            Product product = line.product();
            orderItem.setProduct(product);
            orderItem.setFlashSaleItem(line.flashSaleItem());
            orderItem.setProductName(product.getName());
            orderItem.setSku(product.getSku());
            orderItem.setProductImageUrl(product.getImageUrl());
            orderItem.setUnitPrice(product.getPrice());
            orderItem.setQuantity(cartItem.getQuantity());
            orderItem.setLineTotal(line.gross());
            orderItem.setProductDiscountAmount(line.productDiscount());
            orderItem.setCouponDiscountAmount(line.couponDiscount());
            orderItem.setNetLineTotal(line.net());
            orderItems.add(orderItem);
        }

        // 11. Calculate final amount on the server.
        BigDecimal discountAmount = pricing.totalDiscount();
        BigDecimal totalAmount = subtotal.add(shippingCost).subtract(discountAmount)
                .setScale(2, java.math.RoundingMode.HALF_UP);

        if (totalAmount.signum() <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid order amount"
            );
        }

        if (paymentMethod == PaymentMethod.ONLINE
                && (totalAmount.compareTo(MIN_ONLINE_AMOUNT) < 0
                || totalAmount.compareTo(MAX_ONLINE_AMOUNT) > 0)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Online payment amount must be between BDT 10 and BDT 500000"
            );
        }

        // 11a. Lock and validate the selected bank offer only after product and
        // coupon/voucher pricing locks have been acquired.
        emiOfferService.validateCheckoutSelection(
                request.emiOfferId(), request.emiSelectedInstallment(),
                totalAmount, productIds.stream().map(lockedProducts::get).toList(), now);

        // 12. Create order.
        Order order = new Order();

        order.setOrderNumber(generateOrderNumber());
        order.setCheckoutIdempotencyKey(idempotencyKey);

        order.setUser(user);
        order.setShippingAddress(address);

        // Shipping method and historical name snapshot.
        order.setShippingMethod(shippingMethod);
        order.setShippingMethodName(shippingMethod.getName());

        order.setSubtotal(subtotal);
        order.setShippingCost(shippingCost);
        order.setDiscountAmount(discountAmount);
        order.setProductDiscountAmount(productDiscountAmount);
        order.setCouponDiscountAmount(couponDiscountAmount);
        order.setTotalAmount(totalAmount);
        order.setCurrency("BDT");

        order.setStatus(OrderStatus.PENDING);
        order.setStockDeducted(true);

        if (paymentMethod == PaymentMethod.ONLINE) {
            order.setExpiresAt(
                    now.plusMinutes(ONLINE_ORDER_EXPIRATION_MINUTES)
            );
        }

        // Shipping address snapshot.
        order.setShippingFullName(address.getFullName());
        order.setShippingPhone(address.getPhone());
        order.setShippingAddressLine(address.getAddressLine());
        order.setShippingArea(address.getArea());
        order.setShippingCity(address.getCity());
        order.setShippingDistrict(address.getDistrict());
        order.setShippingDivision(address.getDivision());
        order.setShippingPostalCode(address.getPostalCode());
        order.setShippingCountry(address.getCountry());

        // Attach order items.
        for (OrderItem item : orderItems) {
            item.setOrder(order);
        }

        order.setItems(orderItems);

        // 13. Initial order status history.
        OrderStatusHistory history = new OrderStatusHistory();

        history.setOrder(order);
        history.setPreviousStatus(null);
        history.setNewStatus(OrderStatus.PENDING);
        history.setChangedBy(user);
        history.setActorType(OrderActorType.CUSTOMER);
        history.setReason("Order placed");

        order.setStatusHistory(new ArrayList<>(List.of(history)));

        // Save order, items and history together.
        Order savedOrder = orderRepository.saveAndFlush(order);
        couponCheckoutService.reserve(pricing, user, savedOrder);

        // 14. Create payment record.
        Payment payment = new Payment();

        payment.setOrder(savedOrder);
        payment.setPaymentMethod(paymentMethod);
        payment.setAmount(totalAmount);
        payment.setAmountPaid(ZERO);
        payment.setAmountRefunded(ZERO);
        payment.setCurrency("BDT");
        payment.setEmiOfferId(request.emiOfferId());
        payment.setEmiSelectedInstallment(request.emiSelectedInstallment());

        if (paymentMethod == PaymentMethod.COD) {

            payment.setGateway(null);
            payment.setStatus(PaymentStatus.UNPAID);

        } else {

            payment.setGateway(PAYMENT_GATEWAY);
            payment.setStatus(PaymentStatus.PENDING);
        }

        Payment savedPayment = paymentRepository.saveAndFlush(payment);
        // Queue order confirmation email in the same transaction.
        notificationService.orderPlaced(savedOrder, savedPayment);

        // 15. Reserve stock.
        for (CartItem cartItem : cartItems) {

            Product product =
                    lockedProducts.get(cartItem.getProduct().getId());

            product.setStockQuantity(
                    product.getStockQuantity() - cartItem.getQuantity()
            );
        }

        // 16. Clear cart after successful order creation.
        cartItemRepository.deleteAll(cartItems);

        return toResponse(savedOrder, savedPayment);
    }

    /**
     * Calculates issuer EMI offers before an order exists. This method intentionally
     * does not reserve coupons, create orders/payments, deduct stock, or clear the cart.
     */
    @Transactional
    public List<EmiOfferResponse> previewEmiOffers(String email, CheckoutRequest request) {
        if (request == null || request.addressId() == null || request.addressId() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid shipping address is required");
        }
        if (request.paymentMethod() != PaymentMethod.ONLINE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "EMI preview is available only for online payment");
        }
        if (request.shippingMethodId() != null && request.shippingMethodId() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid shipping method ID");
        }
        if ((request.emiOfferId() == null) != (request.emiSelectedInstallment() == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select both an EMI offer and installment tenure");
        }

        User user = userRepository.findByEmailForUpdate(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        addressRepository.findByIdAndUserId(request.addressId(), user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shipping address not found"));

        ShippingMethod shippingMethod = request.shippingMethodId() == null
                ? shippingMethodRepository.findByDefaultMethodTrueAndActiveTrue()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "No default shipping method is configured"))
                : shippingMethodRepository.findByIdAndActiveTrue(request.shippingMethodId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected shipping method is unavailable"));
        BigDecimal shippingCost = shippingMethod.getDeliveryCharge();
        if (shippingCost == null || shippingCost.signum() < 0) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Invalid shipping charge configuration");
        }

        Cart cart = cartRepository.findByUserIdForUpdate(user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Your cart is empty"));
        List<CartItem> cartItems = cartItemRepository.findAllByCartIdForUpdate(cart.getId());
        if (cartItems.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Your cart is empty");
        }

        List<Long> productIds = cartItems.stream().map(item -> {
            if (item.getProduct() == null || item.getProduct().getId() == null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "A product in your cart is no longer available");
            }
            return item.getProduct().getId();
        }).distinct().sorted().toList();
        Map<Long, Product> lockedProducts = new HashMap<>();
        for (Long productId : productIds) {
            Product product = productRepository.findByIdForUpdate(productId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "A product in your cart is no longer available"));
            lockedProducts.put(productId, product);
        }
        for (CartItem item : cartItems) {
            Product product = lockedProducts.get(item.getProduct().getId());
            if (item.getQuantity() == null || item.getQuantity() <= 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Invalid cart quantity");
            }
            if (!product.isActive()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, product.getName() + " is no longer available");
            }
            if (product.getPriceStatus() == ProductPriceStatus.TBA) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Price is not announced yet for " + product.getName());
            }
            if (product.getStockQuantity() == null || product.getStockQuantity() < item.getQuantity()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Insufficient stock for " + product.getName());
            }
            if (product.getPrice() == null || product.getPrice().signum() < 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Invalid product price for " + product.getName());
            }
        }

        CouponCheckoutService.Pricing pricing = couponCheckoutService.calculate(
                user, cartItems, lockedProducts, request, LocalDateTime.now());
        BigDecimal payableAmount = pricing.subtotal().add(shippingCost)
                .subtract(pricing.totalDiscount()).setScale(2, java.math.RoundingMode.HALF_UP);
        if (payableAmount.compareTo(MIN_ONLINE_AMOUNT) < 0
                || payableAmount.compareTo(MAX_ONLINE_AMOUNT) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Online payment amount must be between BDT 10 and BDT 500000");
        }
        return emiOfferService.eligibleForCheckout(
                payableAmount, productIds.stream().map(lockedProducts::get).toList());
    }

    private CheckoutResponse returnExistingCheckout(
            Order order,
            CheckoutRequest request
    ) {

        boolean sameAddress = order.getShippingAddress() != null
                && order.getShippingAddress().getId()
                .equals(request.addressId());

        Payment payment = paymentRepository.findByOrderId(order.getId())
                .orElseThrow(() -> new IllegalStateException(
                        "Payment record missing for existing order"
                ));

        boolean samePaymentMethod =
                payment.getPaymentMethod() == request.paymentMethod();

        // If an explicit shipping method ID is supplied,
        // it must match the original order.
        boolean sameShippingMethod =
                request.shippingMethodId() == null
                || (order.getShippingMethod() != null
                && order.getShippingMethod().getId()
                .equals(request.shippingMethodId()));

        var redemption = couponRedemptionRepository.findByOrder_Id(order.getId());
        boolean requestedCoupon = request.couponCode() != null && !request.couponCode().isBlank();
        boolean requestedVoucher = request.voucherId() != null;
        boolean sameCoupon;
        if (requestedCoupon && requestedVoucher) {
            sameCoupon = false;
        } else if (!requestedCoupon && !requestedVoucher) {
            sameCoupon = redemption.isEmpty();
        } else if (redemption.isEmpty()) {
            sameCoupon = false;
        } else if (requestedCoupon) {
            sameCoupon = redemption.get().getWalletVoucher() == null
                    && redemption.get().getCouponCodeSnapshot().equalsIgnoreCase(request.couponCode().trim());
        } else {
            sameCoupon = redemption.get().getWalletVoucher() != null
                    && redemption.get().getWalletVoucher().getId().equals(request.voucherId());
        }

        boolean sameEmiSelection =
                java.util.Objects.equals(payment.getEmiOfferId(), request.emiOfferId())
                && java.util.Objects.equals(payment.getEmiSelectedInstallment(), request.emiSelectedInstallment());

        if (!sameAddress || !samePaymentMethod || !sameShippingMethod || !sameCoupon || !sameEmiSelection) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Idempotency key was already used with different checkout details"
            );
        }

        return toResponse(order, payment);
    }

    private CheckoutResponse toResponse(
            Order order,
            Payment payment
    ) {

        return new CheckoutResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getStatus(),
                order.getSubtotal(),
                order.getShippingCost(),
                order.getDiscountAmount(),
                order.getProductDiscountAmount(),
                order.getCouponDiscountAmount(),
                order.getTotalAmount(),
                order.getCurrency(),
                payment.getPaymentMethod(),
                payment.getStatus(),
                order.getExpiresAt(),
                order.getCreatedAt(),
                payment.getEmiOfferId(),
                payment.getEmiSelectedInstallment()
        );
    }

    private void validateIdempotencyKey(String key) {

        if (key == null
                || !IDEMPOTENCY_KEY_PATTERN.matcher(key).matches()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A valid Idempotency-Key header is required"
            );
        }
    }

    private String generateOrderNumber() {

        return "ORD-" + UUID.randomUUID()
                .toString()
                .replace("-", "");
    }
}
