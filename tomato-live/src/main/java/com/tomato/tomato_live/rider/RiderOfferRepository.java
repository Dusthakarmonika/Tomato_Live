package com.tomato.tomato_live.rider;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface RiderOfferRepository extends JpaRepository<RiderOffer, Long> {

    List<RiderOffer> findByRiderIdAndStatus(
            Long riderId, RiderOfferStatus status);

    Optional<RiderOffer> findByIdAndRiderId(
            Long offerId, Long riderId);

            boolean existsByOrderIdAndRiderIdAndStatus(
    Long orderId,
    Long riderId,
    RiderOfferStatus status
);

@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("SELECT o FROM RiderOffer o WHERE o.id = :id")
Optional<RiderOffer> findByIdForUpdate(@Param("id") Long id);

boolean existsByOrderIdAndStatus(
    Long orderId,
    RiderOfferStatus status
);

@Transactional
@Modifying
@Query("""
    UPDATE RiderOffer o
    SET o.status = :expired
    WHERE o.id = :offerId
      AND o.status = :pending
      AND o.expiresAt <= :now
""")
int expireOfferIfPending(
    @Param("offerId") Long offerId,
    @Param("pending") RiderOfferStatus pending,
    @Param("expired") RiderOfferStatus expired,
    @Param("now") LocalDateTime now
);
}