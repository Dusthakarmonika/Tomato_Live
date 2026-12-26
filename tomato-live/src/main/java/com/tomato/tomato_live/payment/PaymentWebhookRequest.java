
package com.tomato.tomato_live.payment;

import java.math.BigDecimal;

public record PaymentWebhookRequest(
        String id,
        String type,
        PaymentWebhookData data
) {}


