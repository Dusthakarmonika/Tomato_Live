
package com.tomato.tomato_live.eval;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record EvalActorsRequest(

        @Min(0)
        int riders,

        @Min(0)
        int restaurants,

        @Min(0)
        int customers,

        @NotNull
        @Valid
        Near near,

        @Min(1)
        int rider_capacity

) {
    public record Near(
            @NotNull Double lat,
            @NotNull Double lng
    ) {}
}
