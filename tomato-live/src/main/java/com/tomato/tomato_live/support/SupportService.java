
package com.tomato.tomato_live.support;

import com.tomato.tomato_live.order.Order;
import com.tomato.tomato_live.order.OrderRepository;
import tools.jackson.databind.JsonNode;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@Service
public class SupportService {

    private final OrderRepository orderRepository;
    private final OrderDetailsTool orderDetailsTool;
    private final GeminiClient geminiClient;

    public SupportService(
            OrderRepository orderRepository,
            OrderDetailsTool orderDetailsTool,
            GeminiClient geminiClient) {
        this.orderRepository = orderRepository;
        this.orderDetailsTool = orderDetailsTool;
        this.geminiClient = geminiClient;
    }

    public SupportResponse answerQuestion(
            SupportRequest request, Long customerId) {

        Order order = orderRepository.findById(request.orderId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Order not found"));

        if (!order.getCustomerId().equals(customerId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "You cannot access this order");
        }

        Map<String, Object> tool = GeminiToolDefinition.getTools();

        Map<String, Object> requestBody = Map.of(
                "systemInstruction",
                Map.of("parts", List.of(Map.of(
                        "text", "You are Tomato Live customer support. "
                                + "Answer using actual order data only. "
                                + "Never invent order status or delivery information. "
                                + "Be polite and concise."
                ))),
                "contents",
                List.of(Map.of(
                        "role", "user",
                        "parts", List.of(Map.of(
                                "text", "Customer asks about order "
                                        + request.orderId() + ": "
                                        + request.question()
                        ))
                )),
                "tools", List.of(tool)
        );

        JsonNode response = geminiClient.generateContent(requestBody);

        JsonNode candidate = response.at("/candidates/0");
        JsonNode parts = candidate.at("/content/parts");

        JsonNode functionCall = null;

        for (JsonNode part : parts) {
            if (!part.at("/functionCall").isMissingNode()) {
                functionCall = part.at("/functionCall");
                break;
            }
        }

        if (functionCall == null) {
            String answer = parts.get(0).path("text").asString();

            return new SupportResponse(order.getId(), answer);
        }

        String functionName = functionCall.path("name").asString();

        if (!"get_order_details".equals(functionName)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Gemini requested an unknown tool");
        }

        Long orderId = functionCall.at("/args/orderId").asLong();

        if (!request.orderId().equals(orderId)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Gemini requested an unexpected order");
        }

        Map<String, Object> details =
                orderDetailsTool.getOrderDetails(orderId, customerId);

        Map<String, Object> toolResponse = Map.of(
                "functionResponse", Map.of(
                        "name", functionName,
                        "response", details
                )
        );

        Map<String, Object> finalRequest = Map.of(
                "systemInstruction",
                Map.of("parts", List.of(Map.of(
                        "text", "Answer using only the supplied order details. "
                                + "Never invent information."
                ))),
                "contents", List.of(
                        Map.of(
                                "role", "user",
                                "parts", List.of(Map.of(
                                        "text", request.question()
                                ))
                        ),
                        Map.of(
                                "role", "model",
                                "parts", parts
                        ),
                        Map.of(
                                "role", "user",
                                "parts", List.of(toolResponse)
                        )
                )
        );

        JsonNode finalResponse =
                geminiClient.generateContent(finalRequest);

        JsonNode answerNode = finalResponse.at(
                "/candidates/0/content/parts/0/text");

        String answer = answerNode.isMissingNode()
                ? null : answerNode.asString();

        if (answer == null || answer.isBlank()) {
            answer = "I retrieved your order details, but could not generate a response.";
        }

        return new SupportResponse(order.getId(), answer);
    }
}
