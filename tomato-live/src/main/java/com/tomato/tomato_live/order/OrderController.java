package com.tomato.tomato_live.order;

import com.tomato.tomato_live.user.User;
import com.tomato.tomato_live.user.UserRepository;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final OrderTrackingService orderTrackingService;
    private final UserRepository userRepository;

    public OrderController(
            OrderService orderService,
            OrderTrackingService orderTrackingService,
            UserRepository userRepository) {
        this.orderService = orderService;
        this.orderTrackingService = orderTrackingService;
        this.userRepository = userRepository;
    }

    @PostMapping
    public ResponseEntity<CreateOrderResponse> createOrder(
            @Valid @RequestBody CreateOrderRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            Authentication authentication) {

                System.out.println("DELIVERY LATITUDE: " + request.deliveryLatitude());
               System.out.println("DELIVERY LONGITUDE: " + request.deliveryLongitude());

        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        CreateOrderResponse response = orderService.createOrder(
                request,
                idempotencyKey,
                user.getId()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

   @PostMapping("/{orderId}/status")
public ResponseEntity<UpdateOrderStatusResponse> updateOrderStatus(
        @PathVariable Long orderId,
        @Valid @RequestBody UpdateOrderStatusRequest request,
        Authentication authentication) {

    User user = userRepository.findByEmail(authentication.getName())
            .orElseThrow(() -> new IllegalArgumentException("User not found"));

    String role = authentication.getAuthorities()
            .iterator()
            .next()
            .getAuthority()
            .replace("ROLE_", "");

    boolean allowed = switch (request.status()) {
        case ACCEPTED, READY -> role.equals("RESTAURANT");
        case PICKED_UP, DELIVERED -> role.equals("RIDER");
        case CANCELLED -> role.equals("CUSTOMER");
        case PLACED -> false;
    };

    if (!allowed) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }

    UpdateOrderStatusResponse response =
            orderService.updateOrderStatus(
                    orderId, request, user.getId(), role);

    return ResponseEntity.ok(response);
}

@GetMapping("/{orderId}")
public ResponseEntity<OrderDetailsResponse> getOrderDetails(
        @PathVariable Long orderId,
        Authentication authentication) {

    User user = userRepository.findByEmail(authentication.getName())
            .orElseThrow(() -> new IllegalArgumentException("User not found"));

    OrderDetailsResponse response =
            orderService.getOrderDetails(orderId);

    if (!response.customerId().equals(user.getId())
            && !authentication.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }

    return ResponseEntity.ok(response);
}

@GetMapping(value = "/{orderId}/track", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
public SseEmitter trackOrder(
        @PathVariable Long orderId,
        Authentication authentication) {

    if (authentication.getAuthorities().stream()
            .noneMatch(authority -> authority.getAuthority().equals("ROLE_CUSTOMER"))) {
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only customers can track orders");
    }

    User user = userRepository.findByEmail(authentication.getName())
            .orElseThrow(() -> new IllegalArgumentException("User not found"));

    return orderTrackingService.subscribe(orderId, user.getId());
}
}
