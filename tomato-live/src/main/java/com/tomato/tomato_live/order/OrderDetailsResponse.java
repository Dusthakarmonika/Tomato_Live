
package com.tomato.tomato_live.order;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record OrderDetailsResponse(
        Long id,
        Long customerId,
        Long restaurantId,
        Long riderId,
        String status,
        BigDecimal total,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
