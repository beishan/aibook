package com.aibook.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class BookEmbeddingClientTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void validatesOrderedVectorsForPgvector() {
        var response = mapper.createObjectNode();
        var vectors = response.putArray("embeddings");
        for (int row = 1; row <= 2; row++) {
            var vector = vectors.addArray();
            vector.add(row);
            for (int column = 1; column < BookEmbeddingClient.DIMENSIONS; column++) {
                vector.add(0);
            }
        }

        assertThat(BookEmbeddingClient.parseVectors(response, 2))
                .satisfiesExactly(first -> assertThat(first).startsWith("[1.0,"),
                        second -> assertThat(second).startsWith("[2.0,"));
        assertThatIllegalArgumentException().isThrownBy(() -> BookEmbeddingClient.parseVectors(response, 1))
                .withMessageContaining("batch size");
    }

    @Test
    void rejectsZeroAndNonNumericVectors() {
        var response = mapper.createObjectNode();
        var vector = response.putArray("embeddings").addArray();
        for (int i = 0; i < BookEmbeddingClient.DIMENSIONS; i++) {
            vector.add(0);
        }
        assertThatIllegalArgumentException().isThrownBy(() -> BookEmbeddingClient.parseVectors(response, 1))
                .withMessageContaining("zero vector");

        vector.set(0, mapper.getNodeFactory().textNode("0.3"));
        assertThatIllegalArgumentException().isThrownBy(() -> BookEmbeddingClient.parseVectors(response, 1))
                .withMessageContaining("invalid coordinates");
    }
}
