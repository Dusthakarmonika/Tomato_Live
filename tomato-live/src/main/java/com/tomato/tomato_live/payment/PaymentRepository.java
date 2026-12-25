 package com.tomato.tomato_live.payment;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByOrderId(Long orderId);

     Optional<Payment> findByProviderPaymentId(String providerPaymentId);
 }
