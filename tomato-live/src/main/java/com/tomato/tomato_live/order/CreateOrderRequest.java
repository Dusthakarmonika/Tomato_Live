package com.tomato.tomato_live.order;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record CreateOrderRequest(
    @NotNull Long restaurantId,
    @NotNull @Positive BigDecimal totalAmount,
    @NotNull Double deliveryLatitude,
    @NotNull Double deliveryLongitude
) {}