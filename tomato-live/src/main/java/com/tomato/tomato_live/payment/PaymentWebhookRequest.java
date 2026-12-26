package com.tomato.tomato_live.payment;

import java.math.BigDecimal;

public record PaymentWebhookRequest(
        Long orderId,
        String paymentId,
        BigDecimal amount,
        String status
) {
}


