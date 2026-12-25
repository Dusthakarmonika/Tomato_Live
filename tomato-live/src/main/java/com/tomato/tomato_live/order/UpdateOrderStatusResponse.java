package com.tomato.tomato_live.order;

public record UpdateOrderStatusResponse(
        Long orderId,
        String status,
        String message
) {}