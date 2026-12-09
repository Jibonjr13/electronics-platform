package com.electronics.backend.service;

import com.electronics.backend.entity.Order;
import com.electronics.backend.entity.Payment;
import com.electronics.backend.entity.Shipment;
import com.electronics.backend.enums.OrderStatus;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class NotificationService {

    private final EmailOutboxService emailOutboxService;
    private final AppNotificationService appNotificationService;

    public void orderPlaced(Order order, Payment payment) {
        boolean awaitingPayment =
                "ONLINE".equals(payment.getPaymentMethod().name())
                && "PENDING".equals(payment.getStatus().name());

        String subject = awaitingPayment
                ? "Your order is awaiting payment - " + order.getOrderNumber()
                : "Order placed - " + order.getOrderNumber();

        String heading = awaitingPayment
                ? "Your order is awaiting payment"
                : "Order placed successfully";

        String message = awaitingPayment
                ? """
                Your order <strong>%s</strong> has been created successfully.
                Please complete your payment to confirm your order.
                """.formatted(escape(order.getOrderNumber()))
                : """
                Your order <strong>%s</strong> has been placed successfully.
                """.formatted(escape(order.getOrderNumber()));

        String amountLabel = awaitingPayment ? "Amount due" : "Order total";
        String amount = awaitingPayment
                ? formatAmount(payment.getAmount())
                : formatAmount(order.getTotalAmount());

        String html = """
                <html>
                <body>
                        <h2>%s</h2>
                        <p>%s</p>
                        <p><strong>Order number:</strong> %s</p>
                        <p><strong>Payment method:</strong> %s</p>
                        <p><strong>Payment status:</strong> %s</p>
                        <p><strong>%s:</strong> BDT %s</p>
                </body>
                </html>
                """.formatted(
                heading,
                message,
                escape(order.getOrderNumber()),
                escape(payment.getPaymentMethod().name()),
                escape(payment.getStatus().name()),
                amountLabel,
                amount
        );

        enqueue("ORDER_PLACED", order, subject, html);
        appNotificationService.createInAppOnly(order.getUser().getId(), null, "ORDER_PLACED", "Order placed",
                "Your order " + order.getOrderNumber() + " has been placed.", "/account/orders/" + order.getId(), "order-placed:" + order.getId());
        appNotificationService.notifyRole("ADMIN", order.getUser().getId(), "NEW_ORDER", "New customer order",
                "A new order " + order.getOrderNumber() + " was placed.", "/admin/orders", "new-order:" + order.getId());
        }

    public void paymentReceived(
                Order order,
                Payment payment,
                boolean requiresReview
        ) {
        String subject;
        String heading;
        String message;
        String event;
        String amountLabel = requiresReview
                ? "Amount received"
                : "Amount paid";

        if (requiresReview) {
                subject = "Payment received - " + order.getOrderNumber();
                heading = "Payment received — Under review";
                event = "PAYMENT_RECEIVED_REVIEW";

                message = """
                        We have received your payment for order
                        <strong>%s</strong>.
                        Your payment requires additional verification.
                        Your order is not confirmed yet.
                        """.formatted(escape(order.getOrderNumber()));

        } else {
                subject = "Payment successful - " + order.getOrderNumber();
                heading = "Payment successful — Order confirmed";
                event = "PAYMENT_SUCCESSFUL";

                message = """
                        Your payment for order <strong>%s</strong>
                        has been successfully verified.
                        Your order has been confirmed successfully.
                        """.formatted(escape(order.getOrderNumber()));
        }

        String html = """
                <html>
                <body>
                        <h2>%s</h2>
                        <p>%s</p>
                        <p><strong>Order number:</strong> %s</p>
                        <p><strong>%s:</strong> BDT %s</p>
                </body>
                </html>
                """.formatted(
                heading,
                message,
                escape(order.getOrderNumber()),
                amountLabel,
                formatAmount(payment.getAmountPaid())
        );

        enqueue(event, order, subject, html);
        appNotificationService.createInAppOnly(order.getUser().getId(), null, requiresReview ? "PAYMENT_REVIEW" : "PAYMENT_SUCCESS",
                requiresReview ? "Payment received" : "Payment successful",
                "Payment update for order " + order.getOrderNumber() + ".", "/account/orders/" + order.getId(), "payment-received:" + payment.getId());
        }

    public void paymentFailed(Order order, Payment payment) {

        String subject = "Payment failed - " + order.getOrderNumber();

        String html = """
                <h2>Payment unsuccessful</h2>
                <p>Hello %s,</p>
                <p>We could not complete the payment for your order.</p>
                <p>Order number: <strong>%s</strong></p>
                <p>Order amount: BDT %s</p>
                <p>Please check your order status before attempting
                another payment.</p>
                """.formatted(
                escape(order.getShippingFullName()),
                escape(order.getOrderNumber()),
                formatAmount(payment.getAmount())
        );

        enqueue("PAYMENT_FAILED", order, subject, html);
        appNotificationService.createInAppOnly(order.getUser().getId(), null, "PAYMENT_FAILED", "Payment failed",
                "Payment for order " + order.getOrderNumber() + " could not be completed.", "/account/orders/" + order.getId(), "payment-failed:" + payment.getId());
        appNotificationService.notifyRole("ADMIN", null, "PAYMENT_FAILURE_ALERT", "Payment failure",
                "Payment failed for order " + order.getOrderNumber() + ".", "/admin/orders", "payment-failed-admin:" + payment.getId());
    }

    public void orderStatusChanged(
            Order order,
            OrderStatus previousStatus,
            OrderStatus newStatus,
            String reason
    ) {

        String subject = "Order status updated - " + order.getOrderNumber();

        String html = """
                <h2>Order status updated</h2>
                <p>Hello %s,</p>
                <p>Your order <strong>%s</strong> status has changed.</p>
                <p>Previous status: %s</p>
                <p>New status: <strong>%s</strong></p>
                <p>Reason: %s</p>
                """.formatted(
                escape(order.getShippingFullName()),
                escape(order.getOrderNumber()),
                escape(previousStatus.name()),
                escape(newStatus.name()),
                escape(reason == null || reason.isBlank()
                        ? "Not provided"
                        : reason)
        );

        enqueue("ORDER_STATUS_CHANGED", order, subject, html);
        appNotificationService.createInAppOnly(order.getUser().getId(), null, "ORDER_STATUS_CHANGED", "Order status updated",
                "Order " + order.getOrderNumber() + " is now " + newStatus.name() + ".", "/account/orders/" + order.getId(), "order-status:" + order.getId() + ":" + newStatus.name());
    }

    public void shipmentStatusChanged(
            Shipment shipment,
            String description
    ) {

        Order order = shipment.getOrder();

        String subject = "Shipment update - " + order.getOrderNumber();

        String html = """
                <h2>Shipment status updated</h2>
                <p>Hello %s,</p>
                <p>Your order <strong>%s</strong> shipment has been updated.</p>
                <p>Shipment status: <strong>%s</strong></p>
                <p>Carrier: %s</p>
                <p>Tracking number: %s</p>
                <p>Update: %s</p>
                """.formatted(
                escape(order.getShippingFullName()),
                escape(order.getOrderNumber()),
                escape(shipment.getStatus().name()),
                escape(shipment.getCarrierName()),
                escape(shipment.getTrackingNumber()),
                escape(description)
        );

        enqueue("SHIPMENT_STATUS_CHANGED", order, subject, html);
        appNotificationService.createInAppOnly(order.getUser().getId(), null, "SHIPMENT_STATUS_CHANGED", "Shipping update",
                "Shipment for order " + order.getOrderNumber() + " is now " + shipment.getStatus().name() + ".",
                "/account/orders/" + order.getId(), "shipment-status:" + shipment.getId() + ":" + shipment.getStatus().name());
    }

    private void enqueue(
            String eventType,
            Order order,
            String subject,
            String html
    ) {

        if (appNotificationService.emailAllowed(order.getUser().getId(), eventType)) {
            emailOutboxService.enqueueEmail(eventType, order.getUser().getEmail(), subject, html);
        }
    }

    private String escape(String value) {
        return HtmlUtils.htmlEscape(
                value == null ? "" : value
        );
    }

    private String formatAmount(BigDecimal amount) {
        return amount == null ? "0.00" : amount.toPlainString();
    }
}