package com.tomato.tomato_live.order;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.tomato.tomato_live.eta.DeliveryEtaService;
import com.tomato.tomato_live.restaurant.Restaurant;
import com.tomato.tomato_live.restaurant.RestaurantRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
public class OrderTrackingService {

    private static final Logger logger = LoggerFactory.getLogger(OrderTrackingService.class);

    private final OrderRepository orderRepository;
    private final RestaurantRepository restaurantRepository;
    private final DeliveryEtaService deliveryEtaService;
    private final ApplicationEventPublisher eventPublisher;

    private final ConcurrentHashMap<Long, Set<SseEmitter>> emittersByOrder =
            new ConcurrentHashMap<>();

    public OrderTrackingService(
            OrderRepository orderRepository,
            RestaurantRepository restaurantRepository,
            DeliveryEtaService deliveryEtaService,
            ApplicationEventPublisher eventPublisher) {

        this.orderRepository = orderRepository;
        this.restaurantRepository = restaurantRepository;
        this.deliveryEtaService = deliveryEtaService;
        this.eventPublisher = eventPublisher;
    }

    public SseEmitter subscribe(Long orderId, Long customerId) {

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Order not found"));

        if (!Objects.equals(customerId, order.getCustomerId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot track another customer's order");
        }

        SseEmitter emitter = new SseEmitter(0L);

        synchronized (emittersByOrder) {
            emittersByOrder.computeIfAbsent(
                    orderId, ignored -> ConcurrentHashMap.newKeySet())
                    .add(emitter);
        }

        emitter.onCompletion(() -> removeEmitter(orderId, emitter));

        emitter.onTimeout(() -> {
            removeEmitter(orderId, emitter);
            emitter.complete();
        });

        emitter.onError(error -> removeEmitter(orderId, emitter));

        return emitter;
    }

    public void publishStatusChanged(
            Long orderId, OrderStatus status, Long riderId) {

        publish(new OrderTrackingEvent(
                orderId,
                "status",
                status.name(),
                riderId,
                null,
                null,
                LocalDateTime.now(),
                null));
    }

    public void publishRiderAssigned(
            Long orderId,
            OrderStatus status,
            Long riderId,
            Double latitude,
            Double longitude) {

        Integer etaMinutes = calculateEta(
                orderId, status, latitude, longitude);

        publish(new OrderTrackingEvent(
                orderId,
                "rider-assigned",
                status.name(),
                riderId,
                latitude,
                longitude,
                LocalDateTime.now(),
                etaMinutes));
    }

    public void publishRiderLocationChanged(
            Long orderId,
            OrderStatus status,
            Long riderId,
            Double latitude,
            Double longitude,
            LocalDateTime timestamp) {

        Integer etaMinutes = calculateEta(
                orderId, status, latitude, longitude);

        publish(new OrderTrackingEvent(
                orderId,
                "rider-location",
                status.name(),
                riderId,
                latitude,
                longitude,
                timestamp,
                etaMinutes));
    }

    private Integer calculateEta(
            Long orderId,
            OrderStatus status,
            Double riderLatitude,
            Double riderLongitude) {

        if (status != OrderStatus.READY
                && status != OrderStatus.PICKED_UP) {
            return null;
        }

        Order order = orderRepository.findById(orderId).orElse(null);

        if (order == null
                || order.getDeliveryLatitude() == null
                || order.getDeliveryLongitude() == null) {
            return null;
        }

        Double restaurantLatitude = null;
        Double restaurantLongitude = null;

        if (status == OrderStatus.READY) {
            Restaurant restaurant = restaurantRepository
                    .findById(order.getRestaurantId())
                    .orElse(null);

            if (restaurant == null) {
                return null;
            }

            restaurantLatitude = restaurant.getLatitude();
            restaurantLongitude = restaurant.getLongitude();
        }

        return deliveryEtaService.calculateEta(
                riderLatitude,
                riderLongitude,
                restaurantLatitude,
                restaurantLongitude,
                order.getDeliveryLatitude(),
                order.getDeliveryLongitude(),
                status == OrderStatus.PICKED_UP);
    }

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT,
            fallbackExecution = true)
    public void onTrackingEvent(OrderTrackingEvent event) {

        Set<SseEmitter> orderEmitters =
                emittersByOrder.get(event.orderId());

        if (orderEmitters == null) {
            return;
        }

        for (SseEmitter emitter : orderEmitters) {
            try {
                synchronized (emitter) {
                    emitter.send(SseEmitter.event()
                            .name(event.eventType())
                            .data(event));
                }
            } catch (IOException | IllegalStateException exception) {
                logger.debug(
                        "Removing disconnected order tracker for order {}",
                        event.orderId(),
                        exception);

                removeEmitter(event.orderId(), emitter);
                completeWithError(emitter, exception);
            }
        }
    }

    private void publish(OrderTrackingEvent event) {
        eventPublisher.publishEvent(event);
    }

    private void removeEmitter(Long orderId, SseEmitter emitter) {

        synchronized (emittersByOrder) {
            Set<SseEmitter> orderEmitters =
                    emittersByOrder.get(orderId);

            if (orderEmitters == null) {
                return;
            }

            orderEmitters.remove(emitter);

            if (orderEmitters.isEmpty()) {
                emittersByOrder.remove(orderId, orderEmitters);
            }
        }
    }

    private void completeWithError(
            SseEmitter emitter, Exception exception) {

        try {
            emitter.completeWithError(exception);
        } catch (IllegalStateException completionException) {
            logger.debug(
                    "Order tracking emitter was already completed",
                    completionException);
        }
    }
}