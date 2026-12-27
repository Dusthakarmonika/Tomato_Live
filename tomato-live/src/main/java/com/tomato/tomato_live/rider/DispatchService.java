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
import com.tomato.tomato_live.restaurant.RestaurantRepository;


@Service
public class DispatchService {

    private final RiderService riderService;
    private final RiderRepository riderRepository;
    private final RiderOfferRepository offerRepository;
    private final OrderRepository orderRepository;
    private final OrderTrackingService orderTrackingService;
    private final RestaurantRepository restaurantRepository;
    private final DispatchOfferService dispatchOfferService;


    public DispatchService(RiderService riderService, RiderRepository riderRepository,
        RiderOfferRepository offerRepository, OrderRepository orderRepository,
        OrderTrackingService orderTrackingService, RestaurantRepository restaurantRepository,
    DispatchOfferService dispatchOfferService) {

        this.riderService = riderService;
        this.riderRepository = riderRepository;
        this.offerRepository = offerRepository;
        this.orderRepository = orderRepository;
        this.orderTrackingService = orderTrackingService;
        this.restaurantRepository = restaurantRepository;
        this.dispatchOfferService = dispatchOfferService;

    }

    @Async("dispatchExecutor")
    public void dispatchOrder(
            Long orderId, Double longitude, Double latitude) {

                System.out.println("DISPATCH STARTED FOR ORDER: " + orderId);
                var order = orderRepository.findById(orderId).orElse(null);

if (order == null ||
        order.getStatus() != OrderStatus.READY ||
        order.getRiderId() != null) {
    return;
}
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
        rider.getLastLocationUpdate().isBefore(LocalDateTime.now().minusSeconds(60))) {
    continue;
}

long activeOrders = orderRepository.countByRiderIdAndStatusIn(
    riderId,
    List.of(OrderStatus.ACCEPTED, OrderStatus.READY, OrderStatus.PICKED_UP)
);

if (activeOrders >= rider.getCapacity()) {
    continue;
}

            System.out.println(
             "RIDER CHECK: id=" + riderId +
    ", available=" + rider.getAvailable() +
    ", lastUpdate=" + rider.getLastLocationUpdate()
);

            RiderOffer offer = dispatchOfferService.createOffer(orderId, riderId);

if (offer == null) {
    return;
}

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

var currentOrder = orderRepository.findById(orderId).orElse(null);

if (currentOrder == null || currentOrder.getRiderId() != null) {
    return;
}
            offerRepository.expireOfferIfPending(
    offer.getId(),
    RiderOfferStatus.PENDING,
    RiderOfferStatus.EXPIRED,
    LocalDateTime.now()
);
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
        .findByIdForUpdate(offerId)
        .orElseThrow(() ->
                new IllegalArgumentException("Offer not found"));

if (!offer.getRiderId().equals(riderId)) {
    throw new IllegalArgumentException("Offer not found");
}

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

if (order.getStatus() != OrderStatus.READY) {
    throw new IllegalStateException("Order is no longer ready for assignment");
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

@Async("dispatchExecutor")
public void retryReadyOrders() {
    List<com.tomato.tomato_live.order.Order> readyOrders =
        orderRepository.findByStatusAndRiderIdIsNull(OrderStatus.READY);

    for (var order : readyOrders) {
        var restaurant = restaurantRepository.findById(order.getRestaurantId())
            .orElse(null);

        if (restaurant == null ||
            restaurant.getLatitude() == null ||
            restaurant.getLongitude() == null) {
            continue;
        }

        dispatchOrder(
            order.getId(),
            restaurant.getLongitude(),
            restaurant.getLatitude()
        );
    }
}
}