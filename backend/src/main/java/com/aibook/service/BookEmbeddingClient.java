package com.aibook.service;

import com.fasterxml.jackson.databind.JsonNode;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class BookEmbeddingClient {
    static final String MODEL = "qwen3-embedding:0.6b";
    static final String INDEX_VERSION = MODEL + "/metadata-v1";
    static final int DIMENSIONS = 1024;

    private final RestClient client;

    public BookEmbeddingClient(@Value("${aibook.semantic-index.base-url:}") String baseUrl) {
        if (baseUrl.isBlank()) {
            client = null;
        } else {
            var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
            var requests = new JdkClientHttpRequestFactory(http);
            requests.setReadTimeout(Duration.ofSeconds(25));
            client = RestClient.builder().baseUrl(baseUrl.strip()).requestFactory(requests).build();
        }
    }

    boolean configured() {
        return client != null;
    }

    List<String> embed(List<String> input) {
        if (client == null) {
            throw new IllegalStateException("Embedding service has no configured endpoint");
        }
        JsonNode response = client.post().uri("/api/embed")
                .body(Map.of("model", MODEL, "input", input, "truncate", false))
                .retrieve().body(JsonNode.class);
        return parseVectors(response, input.size());
    }

    static List<String> parseVectors(JsonNode response, int expected) {
        JsonNode vectors = response == null ? null : response.path("embeddings");
        if (vectors == null || !vectors.isArray() || vectors.size() != expected) {
            throw new IllegalArgumentException("Unexpected embedding batch size");
        }
        var result = new ArrayList<String>(expected);
        for (JsonNode vector : vectors) {
            if (!vector.isArray() || vector.size() != DIMENSIONS) {
                throw new IllegalArgumentException("Unexpected embedding dimensions");
            }
            var value = new StringBuilder("[");
            boolean nonZero = false;
            for (int i = 0; i < vector.size(); i++) {
                JsonNode element = vector.get(i);
                float number = element.floatValue();
                if (!element.isNumber() || !Float.isFinite(number)) {
                    throw new IllegalArgumentException("Embedding contains invalid coordinates");
                }
                nonZero |= number != 0;
                if (i > 0) {
                    value.append(',');
                }
                value.append(number);
            }
            if (!nonZero) {
                throw new IllegalArgumentException("Embedding cannot be a zero vector");
            }
            result.add(value.append(']').toString());
        }
        return List.copyOf(result);
    }
}
