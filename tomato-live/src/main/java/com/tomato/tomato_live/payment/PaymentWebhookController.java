package com.tomato.tomato_live.payment;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
public class PaymentWebhookController {

    private final PaymentSignatureVerifier signatureVerifier;
    private final PaymentService paymentService;
    private final ObjectMapper objectMapper;

    public PaymentWebhookController(
            PaymentSignatureVerifier signatureVerifier,
            PaymentService paymentService,
            ObjectMapper objectMapper) {
        this.signatureVerifier = signatureVerifier;
        this.paymentService = paymentService;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/webhook")
    public ResponseEntity<String> handleWebhook(
            @RequestBody String rawBody,
            @RequestHeader(value = "X-Signature", required = false) String signature) {

        if (!signatureVerifier.verify(rawBody, signature)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Invalid payment signature");
        }

        try {
            PaymentWebhookRequest request =
                    objectMapper.readValue(rawBody, PaymentWebhookRequest.class);

            paymentService.processPayment(request);

            return ResponseEntity.ok("Payment processed successfully");

        } catch (JacksonException exception) {
            return ResponseEntity.badRequest()
                    .body("Invalid webhook JSON");
        }
    }
}