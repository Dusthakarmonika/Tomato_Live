
package com.tomato.tomato_live.payment;

import com.tomato.tomato_live.order.Order;
import com.tomato.tomato_live.order.OrderRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;

    public PaymentService(
            PaymentRepository paymentRepository,
            OrderRepository orderRepository) {
        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
    }

    @Transactional
    public void processPayment(PaymentWebhookRequest request) {

        if (request == null
                || request.id() == null || request.id().isBlank()
                || !"payment.succeeded".equals(request.type())
                || request.data() == null
                || request.data().order_id() == null
                || request.data().amount() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid payment event");
        }

        // Reject replayed webhook events.
        if (paymentRepository.findByProviderPaymentId(request.id()).isPresent()) {
            return;
        }

        Long orderId = request.data().order_id();

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Order not found"));

        if (request.data().amount().compareTo(order.getTotalAmount()) != 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Payment amount does not match order amount");
        }

        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseGet(Payment::new);

        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            return;
        }

        payment.setOrderId(orderId);
        payment.setAmount(request.data().amount());

        // Store event ID for replay detection.
        payment.setProviderPaymentId(request.id());
        payment.setStatus(PaymentStatus.SUCCESS);

        paymentRepository.save(payment);
    }
}
