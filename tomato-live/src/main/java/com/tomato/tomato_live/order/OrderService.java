
package com.tomato.tomato_live.order;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tomato.tomato_live.restaurant.RestaurantRepository;
import com.tomato.tomato_live.rider.DispatchService;
import com.tomato.tomato_live.restaurant.Restaurant;
import com.tomato.tomato_live.payment.PaymentRepository;
import com.tomato.tomato_live.payment.PaymentStatus;
import com.tomato.tomato_live.rider.RiderRepository;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final RestaurantRepository restaurantRepository;
    private final DispatchService dispatchService;
    private final OrderTrackingService orderTrackingService;
    private final PaymentRepository paymentRepository;
    private final RiderRepository riderRepository;

    public OrderService(
            OrderRepository orderRepository,
            RestaurantRepository restaurantRepository,
            DispatchService dispatchService,
            OrderTrackingService orderTrackingService,
            PaymentRepository paymentRepository,
            RiderRepository riderRepository) {

        this.orderRepository = orderRepository;
        this.restaurantRepository = restaurantRepository;
        this.dispatchService = dispatchService;
        this.orderTrackingService = orderTrackingService;
        this.paymentRepository = paymentRepository;
        this.riderRepository = riderRepository;
    }

    @Transactional
    public CreateOrderResponse createOrder(
            CreateOrderRequest request,
            String idempotencyKey,
            Long customerId) {

        var existingOrder = orderRepository
                .findByIdempotencyKey(idempotencyKey);

        if (existingOrder.isPresent()) {
            Order order = existingOrder.get();

            return new CreateOrderResponse(
                    order.getId(),
                    order.getStatus().name(),
                    order.getTotalAmount(),
                    "Existing order returned"
            );
        }

        Order order = new Order();

        order.setCustomerId(customerId);
        order.setRestaurantId(request.restaurantId());
        order.setTotalAmount(request.totalAmount());
        order.setDeliveryLatitude(request.deliveryLatitude());
        order.setDeliveryLongitude(request.deliveryLongitude());
        order.setStatus(OrderStatus.PLACED);
        order.setIdempotencyKey(idempotencyKey);

        // DEBUG: Check values before database save
        System.out.println("ENTITY LATITUDE: "
                + order.getDeliveryLatitude());

        System.out.println("ENTITY LONGITUDE: "
                + order.getDeliveryLongitude());

        Order savedOrder = orderRepository.save(order);

        // DEBUG: Check values after database save
        System.out.println("SAVED LATITUDE: "
                + savedOrder.getDeliveryLatitude());

        System.out.println("SAVED LONGITUDE: "
                + savedOrder.getDeliveryLongitude());

        return new CreateOrderResponse(
                savedOrder.getId(),
                savedOrder.getStatus().name(),
                savedOrder.getTotalAmount(),
                "Order created successfully"
        );
    }

    @Transactional
    public UpdateOrderStatusResponse updateOrderStatus(
            Long orderId,
            UpdateOrderStatusRequest request,
            Long userId,
            String role) {

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Order not found"));

        if (role.equals("CUSTOMER") &&
                !order.getCustomerId().equals(userId)) {
            throw new IllegalStateException(
                    "You cannot update another customer's order");
        }

        if (role.equals("RIDER")) {
            Long riderId = riderRepository.findByUserId(userId)
                    .orElseThrow(() ->
                            new IllegalStateException("Rider profile not found"))
                    .getId();

            if (order.getRiderId() == null ||
                    !order.getRiderId().equals(riderId)) {
                throw new IllegalStateException(
                        "This order is not assigned to you");
            }
        }

        OrderStatus currentStatus = order.getStatus();
        OrderStatus newStatus = request.status();

        boolean validTransition = switch (currentStatus) {
            case PLACED -> newStatus == OrderStatus.ACCEPTED
                    || newStatus == OrderStatus.CANCELLED;
            case ACCEPTED -> newStatus == OrderStatus.READY;
            case READY -> newStatus == OrderStatus.PICKED_UP;
            case PICKED_UP -> newStatus == OrderStatus.DELIVERED;
            case DELIVERED, CANCELLED -> false;
        };

        if (!validTransition) {
            throw new IllegalStateException(
                    "Invalid order status transition");
        }

        if (currentStatus == OrderStatus.PLACED
                && newStatus == OrderStatus.ACCEPTED) {

            boolean paymentSuccessful = paymentRepository
                    .findByOrderId(orderId)
                    .map(payment ->
                            payment.getStatus() == PaymentStatus.SUCCESS)
                    .orElse(false);

            if (!paymentSuccessful) {
                throw new IllegalStateException(
                        "Order cannot be accepted before successful payment");
            }
        }

        order.setStatus(newStatus);
        orderRepository.save(order);

        if (newStatus == OrderStatus.READY) {

            Restaurant restaurant = restaurantRepository
                    .findById(order.getRestaurantId())
                    .orElseThrow(() ->
                            new IllegalArgumentException("Restaurant not found"));

            if (restaurant.getLatitude() == null ||
                    restaurant.getLongitude() == null) {
                throw new IllegalStateException(
                        "Restaurant location is not configured");
            }

            dispatchService.dispatchOrder(
                    order.getId(),
                    restaurant.getLongitude(),
                    restaurant.getLatitude()
            );
        }

        orderTrackingService.publishStatusChanged(
                order.getId(),
                newStatus,
                order.getRiderId());

        return new UpdateOrderStatusResponse(
                order.getId(),
                newStatus.name(),
                "Order status updated successfully"
        );
    }

    public OrderDetailsResponse getOrderDetails(Long orderId) {

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Order not found"));

        return new OrderDetailsResponse(
                order.getId(),
                order.getCustomerId(),
                order.getRestaurantId(),
                order.getRiderId(),
                order.getStatus().name(),
                order.getTotalAmount(),
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }
}
