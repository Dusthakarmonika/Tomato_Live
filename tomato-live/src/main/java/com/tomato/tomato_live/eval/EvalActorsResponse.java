package com.tomato.tomato_live.eval;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

public record EvalActorsResponse(
        List<Actor> riders,
        List<Actor> restaurants,
        List<Actor> customers
) {
     @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Actor(
            Long id,
            String token,
            Integer capacity
    ) {}
}