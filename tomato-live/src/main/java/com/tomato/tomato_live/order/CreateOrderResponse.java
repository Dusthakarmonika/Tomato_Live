package com.tomato.tomato_live.order;

import java.math.BigDecimal;

public record CreateOrderResponse(
    Long orderId,
    String status,
    BigDecimal totalAmount,
    String message
) {}
