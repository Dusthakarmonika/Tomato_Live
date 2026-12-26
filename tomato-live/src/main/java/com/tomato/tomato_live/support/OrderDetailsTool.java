
package com.tomato.tomato_live.support;

import com.tomato.tomato_live.order.Order;
import com.tomato.tomato_live.order.OrderRepository;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Component
public class OrderDetailsTool {

    private final OrderRepository orderRepository;

    public OrderDetailsTool(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    public Map<String, Object> getOrderDetails(Long orderId, Long customerId) {

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));

        if (!order.getCustomerId().equals(customerId)) {
            throw new RuntimeException("Unauthorized order access");
        }

        Map<String, Object> details = new HashMap<>();

        details.put("orderId", order.getId());
        details.put("status", order.getStatus().name());
        details.put("restaurantId", order.getRestaurantId());
        details.put("riderId", order.getRiderId());
        details.put("totalAmount", order.getTotalAmount());
        details.put("createdAt", order.getCreatedAt());

        return details;
    }
}

