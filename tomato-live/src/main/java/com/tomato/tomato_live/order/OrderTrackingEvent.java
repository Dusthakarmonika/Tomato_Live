package com.tomato.tomato_live.order;

import java.time.LocalDateTime;

public record OrderTrackingEvent(
        Long orderId,
        String eventType,
        String status,
        Long riderId,
        Double latitude,
        Double longitude,
        LocalDateTime timestamp,
        Integer etaMinutes) {
}
