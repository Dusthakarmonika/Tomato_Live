
package com.tomato.tomato_live.support;

import tools.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Component
public class GeminiClient {

    private final RestClient restClient;
    private final String endpointUrl;

    public GeminiClient(
            @Value("${gemini.api.key}") String apiKey,
            @Value("${gemini.api.url}") String apiUrl,
            @Value("${gemini.api.model}") String model) {

        String baseUrl = apiUrl.endsWith("/") ? apiUrl : apiUrl + "/";
        this.endpointUrl = baseUrl + model + ":generateContent";

        this.restClient = RestClient.builder()
                .defaultHeader("x-goog-api-key", apiKey)
                .defaultHeader("Content-Type", "application/json")
                .build();
    }

    public JsonNode generateContent(Map<String, Object> request) {

        return restClient.post()
                .uri(endpointUrl)
                .body(request)
                .retrieve()
                .body(JsonNode.class);
    }
}
