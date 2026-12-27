package com.tomato.tomato_live.rider;

import com.tomato.tomato_live.user.User;
import com.tomato.tomato_live.user.UserRepository;

import jakarta.validation.Valid;

import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/api/riders")
public class RiderController {

    private final RiderService riderService;
    private final RiderRepository riderRepository;
    private final UserRepository userRepository;
    private final RiderOfferRepository offerRepository;
    private final DispatchService dispatchService;

    public RiderController(
            RiderService riderService,
            RiderRepository riderRepository,
            UserRepository userRepository,RiderOfferRepository offerRepository,DispatchService dispatchService ) {
        this.riderService = riderService;
        this.riderRepository = riderRepository;
        this.userRepository = userRepository;
        this.offerRepository = offerRepository;
        this. dispatchService = dispatchService;
    }

    @PostMapping("/{id}/location")
    public ResponseEntity<RiderLocationResponse> updateLocation(
            @PathVariable Long id,
            @Valid @RequestBody RiderLocationRequest request,
            Authentication authentication) {

        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));

        Rider rider = riderRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("Rider not found"));

        if (!rider.getUserId().equals(user.getId())) {
            return ResponseEntity.status(403).build();
        }
        RiderLocationResponse response = riderService.updateLocation(id, request);

        dispatchService.retryReadyOrders();

        return ResponseEntity.ok(response);
       
    }

    @GetMapping("/{id}/status")
public ResponseEntity<RiderStatusResponse> getRiderStatus(
        @PathVariable Long id,
        Authentication authentication) {

    User user = userRepository.findByEmail(authentication.getName())
            .orElseThrow(() ->
                    new IllegalArgumentException("User not found"));

    Rider rider = riderRepository.findById(id)
            .orElseThrow(() ->
                    new IllegalArgumentException("Rider not found"));

    if (!rider.getUserId().equals(user.getId())) {
        return ResponseEntity.status(403).build();
    }

    return ResponseEntity.ok(
            riderService.getRiderStatus(id)
    );
}

@GetMapping("/nearby")
public ResponseEntity<?> findNearbyRiders(
        @RequestParam Double longitude,
        @RequestParam Double latitude,
        @RequestParam(defaultValue = "5") Double radiusKm) {

    return ResponseEntity.ok(
            riderService.findNearbyRiders(longitude, latitude, radiusKm)
    );
}

@GetMapping("/{id}/offers")
public ResponseEntity<RiderOffersResponse> getRiderOffers(
        @PathVariable Long id,
        Authentication authentication) {

    User user = userRepository.findByEmail(authentication.getName())
            .orElseThrow();

    Rider rider = riderRepository.findById(id)
            .orElseThrow();

    if (!rider.getUserId().equals(user.getId())) {
        return ResponseEntity.status(403).build();
    }

    List<RiderOfferResponse> offers =
            offerRepository.findByRiderIdAndStatus(
                    id, RiderOfferStatus.PENDING)
                    .stream()
                    .map(offer -> new RiderOfferResponse(
                            offer.getId(),
                            offer.getOrderId()))
                    .toList();

        return ResponseEntity.<RiderOffersResponse>ok(new RiderOffersResponse(offers));
}

@PostMapping("/{id}/offers/{offerId}/accept")
public ResponseEntity<String> acceptOffer(
        @PathVariable Long id,
        @PathVariable Long offerId,
        Authentication authentication) {

    User user = userRepository.findByEmail(authentication.getName())
            .orElseThrow();

    Rider rider = riderRepository.findById(id)
            .orElseThrow();

    if (!rider.getUserId().equals(user.getId())) {
        return ResponseEntity.status(403).body("Access denied");
    }

    dispatchService.acceptOffer(id, offerId);

    return ResponseEntity.ok("Order accepted successfully");
}
}