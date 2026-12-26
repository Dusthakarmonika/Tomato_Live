package com.tomato.tomato_live.payment;

import com.tomato.tomato_live.order.Order;
import com.tomato.tomato_live.order.OrderRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Objects;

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

        Order order = orderRepository.findById(request.orderId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Order not found"));

        if (request.paymentId() == null || request.paymentId().isBlank()
                || request.amount() == null || request.status() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid payment details");
        }

        if (paymentRepository.findByProviderPaymentId(request.paymentId()).isPresent()) {
            return;
        }

        if (request.amount().compareTo(order.getTotalAmount()) != 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Payment amount does not match order amount");
        }

        Payment payment = paymentRepository.findByOrderId(request.orderId())
                .orElseGet(Payment::new);

        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            return;
        }

        payment.setOrderId(request.orderId());
        payment.setAmount(request.amount());
        payment.setProviderPaymentId(request.paymentId());

        if ("SUCCESS".equalsIgnoreCase(request.status())) {
            payment.setStatus(PaymentStatus.SUCCESS);
        } else if ("FAILED".equalsIgnoreCase(request.status())) {
            payment.setStatus(PaymentStatus.FAILED);
        } else {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Unsupported payment status");
        }

        paymentRepository.save(payment);
    }
}
