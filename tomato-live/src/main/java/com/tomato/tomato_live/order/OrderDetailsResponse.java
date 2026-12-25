package com.tomato.tomato_live.order;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record OrderDetailsResponse(
        Long orderId,
        Long customerId,
        Long restaurantId,
        Long riderId,
        String status,
        BigDecimal totalAmount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
