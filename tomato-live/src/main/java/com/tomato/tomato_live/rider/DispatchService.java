package com.tomato.tomato_live.rider;

import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.geo.GeoResult;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;
import com.tomato.tomato_live.order.OrderRepository;
import com.tomato.tomato_live.order.OrderStatus;
import com.tomato.tomato_live.order.OrderTrackingService;


@Service
public class DispatchService {

    private final RiderService riderService;
    private final RiderRepository riderRepository;
    private final RiderOfferRepository offerRepository;
    private final OrderRepository orderRepository;
    private final OrderTrackingService orderTrackingService;

    public DispatchService(RiderService riderService, RiderRepository riderRepository,
        RiderOfferRepository offerRepository, OrderRepository orderRepository,
        OrderTrackingService orderTrackingService) {

        this.riderService = riderService;
        this.riderRepository = riderRepository;
        this.offerRepository = offerRepository;
        this.orderRepository = orderRepository;
        this.orderTrackingService = orderTrackingService;
    }

    @Async("dispatchExecutor")
    public void dispatchOrder(
            Long orderId, Double longitude, Double latitude) {

                System.out.println("DISPATCH STARTED FOR ORDER: " + orderId);
        List<GeoResult<RedisGeoCommands.GeoLocation<String>>> nearbyRiders =
                riderService.findNearbyRiders(longitude, latitude, 5.0);

        for (var result : nearbyRiders) {

            Long riderId = Long.valueOf(
                    result.getContent().getName());

            Rider rider = riderRepository.findById(riderId)
                    .orElse(null);
                    System.out.println("NEARBY RIDERS FOUND: " + nearbyRiders.size());


            if (rider == null ||
                    !Boolean.TRUE.equals(rider.getAvailable()) ||
                    rider.getLastLocationUpdate() == null ||
                    rider.getLastLocationUpdate()
                            .isBefore(LocalDateTime.now().minusSeconds(60))) {
                continue;
            }
            System.out.println(
             "RIDER CHECK: id=" + riderId +
    ", available=" + rider.getAvailable() +
    ", lastUpdate=" + rider.getLastLocationUpdate()
);

            RiderOffer offer = new RiderOffer();

            offer.setOrderId(orderId);
            offer.setRiderId(riderId);
            offer.setStatus(RiderOfferStatus.PENDING);
            offer.setCreatedAt(LocalDateTime.now());
            offer.setExpiresAt(LocalDateTime.now().plusSeconds(30));

            offerRepository.save(offer);

            try {
                Thread.sleep(30000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }

            RiderOffer updatedOffer = offerRepository.findById(offer.getId())
                    .orElseThrow();

            if (updatedOffer.getStatus() == RiderOfferStatus.ACCEPTED) {
                return;
            }

            if (updatedOffer.getStatus() == RiderOfferStatus.PENDING) {
                updatedOffer.setStatus(RiderOfferStatus.EXPIRED);
                offerRepository.save(updatedOffer);
            }
        }
    }
    @Transactional
public void acceptOffer(Long riderId, Long offerId) {

    // 1. Lock the rider
    Rider rider = riderRepository.findByIdForUpdate(riderId)
            .orElseThrow(() ->
                    new IllegalArgumentException("Rider not found"));

    // 2. Count active orders
    long activeOrders = orderRepository.countByRiderIdAndStatusIn(
            riderId,
            List.of(
                    OrderStatus.ACCEPTED,
                    OrderStatus.READY,
                    OrderStatus.PICKED_UP
            )
    );

    // 3. Check rider capacity
    if (activeOrders >= rider.getCapacity()) {
        throw new IllegalStateException("Rider capacity is full");
    }

    // 4. Find the offer
    RiderOffer offer = offerRepository
            .findByIdAndRiderId(offerId, riderId)
            .orElseThrow(() ->
                    new IllegalArgumentException("Offer not found"));

    if (offer.getStatus() != RiderOfferStatus.PENDING) {
        throw new IllegalStateException("Offer is no longer available");
    }

    if (offer.getExpiresAt().isBefore(LocalDateTime.now())) {
        offer.setStatus(RiderOfferStatus.EXPIRED);
        offerRepository.save(offer);
        throw new IllegalStateException("Offer has expired");
    }

    // 5. Check and assign the order
    var order = orderRepository.findByIdForUpdate(offer.getOrderId())
        .orElseThrow(() ->
                new IllegalArgumentException("Order not found"));

    if (order.getRiderId() != null) {
        throw new IllegalStateException("Order already assigned");
    }

    order.setRiderId(riderId);
    orderRepository.save(order);
    orderTrackingService.publishRiderAssigned(
            order.getId(),
            order.getStatus(),
            riderId,
            rider.getLatitude(),
            rider.getLongitude());

    offer.setStatus(RiderOfferStatus.ACCEPTED);
    offerRepository.save(offer);
}
}