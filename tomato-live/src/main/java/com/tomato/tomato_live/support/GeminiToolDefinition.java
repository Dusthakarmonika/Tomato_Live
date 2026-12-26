
package com.tomato.tomato_live.support;

import java.util.Map;
import java.util.List;

public class GeminiToolDefinition {

    public static Map<String, Object> getTools() {

        return Map.of(
            "functionDeclarations",
            List.of(
                Map.of(
                    "name", "get_order_details",
                    "description",
                    "Get the real-time details of a customer's order.",
                    "parameters",
                    Map.of(
                        "type", "OBJECT",
                        "properties",
                        Map.of(
                            "orderId",
                            Map.of(
                                "type", "INTEGER",
                                "description", "The order ID"
                            )
                        ),
                        "required", List.of("orderId")
                    )
                )
            )
        );
    }
}
