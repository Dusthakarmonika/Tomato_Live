package com.tomato.tomato_live.rider;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface RiderOfferRepository extends JpaRepository<RiderOffer, Long> {

    List<RiderOffer> findByRiderIdAndStatus(
            Long riderId, RiderOfferStatus status);

    Optional<RiderOffer> findByIdAndRiderId(
            Long offerId, Long riderId);
}