package com.tomato.tomato_live.rider;

import java.util.List;

public record RiderOffersResponse(
        List<RiderOfferResponse> offers
) {}
