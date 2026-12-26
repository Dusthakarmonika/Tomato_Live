package com.tomato.tomato_live.payment;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;

@Component
public class PaymentSignatureVerifier {

    @Value("${payment.webhook.secret}")
    private String secret;

    public boolean verify(String rawBody, String signatureHeader) {

        try {
            if (rawBody == null || signatureHeader == null) {
                return false;
            }

            String timestamp = null;
            String receivedSignature = null;

            for (String part : signatureHeader.split(",")) {
                String[] pair = part.split("=", 2);

                if (pair.length != 2) {
                    return false;
                }

                if (pair[0].equals("t")) {
                    timestamp = pair[1];
                } else if (pair[0].equals("v1")) {
                    receivedSignature = pair[1];
                }
            }

            if (timestamp == null || receivedSignature == null) {
                return false;
            }

            long eventTime = Long.parseLong(timestamp);
            long currentTime = System.currentTimeMillis() / 1000;

            // Reject signatures older than 5 minutes or too far in the future.
            if (Math.abs(currentTime - eventTime) > 300) {
                return false;
            }

            String signedPayload = timestamp + "." + rawBody;

            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec key = new SecretKeySpec(
                    secret.getBytes(StandardCharsets.UTF_8),
                    "HmacSHA256"
            );
            System.out.println("Payment secret loaded: " + (secret != null && !secret.isBlank()));

            mac.init(key);

            byte[] calculated = mac.doFinal(
                    signedPayload.getBytes(StandardCharsets.UTF_8)
            );

            byte[] received = java.util.HexFormat.of().parseHex(receivedSignature);

            return MessageDigest.isEqual(calculated, received);

        } catch (Exception exception) {
            return false;
        }
    }
}
