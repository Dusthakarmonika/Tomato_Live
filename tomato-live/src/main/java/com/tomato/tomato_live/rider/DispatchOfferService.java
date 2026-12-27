package com.tomato.tomato_live.rider;

import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tomato.tomato_live.order.Order;
import com.tomato.tomato_live.order.OrderRepository;
import com.tomato.tomato_live.order.OrderStatus;

@Service
public class DispatchOfferService {

    private final OrderRepository orderRepository;
    private final RiderOfferRepository offerRepository;

    public DispatchOfferService(
            OrderRepository orderRepository,
            RiderOfferRepository offerRepository) {
        this.orderRepository = orderRepository;
        this.offerRepository = offerRepository;
    }

    @Transactional
    public RiderOffer createOffer(Long orderId, Long riderId) {

        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElse(null);

        if (order == null ||
                order.getStatus() != OrderStatus.READY ||
                order.getRiderId() != null) {
            return null;
        }

        if (offerRepository.existsByOrderIdAndStatus(
                orderId, RiderOfferStatus.PENDING)) {
            return null;
        }

        RiderOffer offer = new RiderOffer();
        offer.setOrderId(orderId);
        offer.setRiderId(riderId);
        offer.setStatus(RiderOfferStatus.PENDING);
        offer.setCreatedAt(LocalDateTime.now());
        offer.setExpiresAt(LocalDateTime.now().plusSeconds(30));

        return offerRepository.save(offer);
    }
}