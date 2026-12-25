package com.tomato.tomato_live.rider;

public record RiderStatusResponse(
        Long riderId,
        boolean online,
        String message
) {}
