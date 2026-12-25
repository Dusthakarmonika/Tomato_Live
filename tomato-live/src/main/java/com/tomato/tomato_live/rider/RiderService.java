package com.tomato.tomato_live.rider;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.geo.Point;
import java.util.List;
import org.springframework.data.geo.GeoResult;
import org.springframework.data.geo.Point;
import org.springframework.data.geo.Circle;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.Metrics;
import org.springframework.data.redis.connection.RedisGeoCommands;
import com.tomato.tomato_live.order.OrderRepository;
import com.tomato.tomato_live.order.OrderStatus;
import com.tomato.tomato_live.order.OrderTrackingService;

@Service
public class RiderService {

    private final RiderRepository riderRepository;
    private final RedisTemplate<String, String> redisTemplate;
    private final OrderRepository orderRepository;
    private final RiderOfferRepository offerRepository;
    private final OrderTrackingService orderTrackingService;

    public RiderService(RiderRepository riderRepository, RedisTemplate<String,String> redisTemplate,
        OrderRepository orderRepository,RiderOfferRepository offerRepository,
        OrderTrackingService orderTrackingService) {
        this.riderRepository = riderRepository;
        this.redisTemplate = redisTemplate;
        this.orderRepository = orderRepository;
        this.offerRepository = offerRepository;
        this.orderTrackingService = orderTrackingService;
    }

    @Transactional
    public RiderLocationResponse updateLocation(
            Long riderId,
            RiderLocationRequest request) {

        Rider rider = riderRepository.findById(riderId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Rider not found"));

        rider.setLatitude(request.latitude());
        rider.setLongitude(request.longitude());
        rider.setAvailable(true);

        LocalDateTime updatedAt = LocalDateTime.now();
        rider.setLastLocationUpdate(updatedAt);

        riderRepository.save(rider);

        redisTemplate.opsForGeo().add(
        "riders:locations",
        new Point(request.longitude(), request.latitude()),
        rider.getId().toString()
);

        orderRepository.findByRiderIdAndStatusIn(
                rider.getId(),
                List.of(OrderStatus.ACCEPTED, OrderStatus.READY, OrderStatus.PICKED_UP))
                .forEach(order -> orderTrackingService.publishRiderLocationChanged(
                        order.getId(),
                        order.getStatus(),
                        rider.getId(),
                        rider.getLatitude(),
                        rider.getLongitude(),
                        updatedAt));

        return new RiderLocationResponse(
                rider.getId(),
                rider.getLatitude(),
                rider.getLongitude(),
                updatedAt,
                "Rider location updated successfully"
        );
    }

    public RiderStatusResponse getRiderStatus(Long riderId) {

    Rider rider = riderRepository.findById(riderId)
            .orElseThrow(() ->
                    new IllegalArgumentException("Rider not found"));

    boolean online = rider.getLastLocationUpdate() != null
            && rider.getLastLocationUpdate()
                    .isAfter(LocalDateTime.now().minusSeconds(60));

    return new RiderStatusResponse(
            rider.getId(),
            online,
            online ? "Rider is online" : "Rider is offline"
    );
}

public List<GeoResult<RedisGeoCommands.GeoLocation<String>>> findNearbyRiders(
        Double longitude, Double latitude, Double radiusKm) {

    return redisTemplate.opsForGeo().search(
            "riders:locations",
            new Circle(
                    new Point(longitude, latitude),
                    new Distance(radiusKm, Metrics.KILOMETERS)
            )
    ).getContent();
}


}