package com.tomato.tomato_live.rider;

import java.time.LocalDateTime;

public record RiderLocationResponse(
        Long riderId,
        Double latitude,
        Double longitude,
        LocalDateTime updatedAt,
        String message
) {}