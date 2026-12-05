package com.oet.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class JacksonConfigTest {

    private final ObjectMapper objectMapper = buildObjectMapper();

    @Test
    void localDateTimeIsWrittenAsUtcInstant() throws Exception {
        String json = objectMapper.writeValueAsString(
                Map.of("expiresAt", LocalDateTime.of(2027, 1, 4, 9, 30, 15)));

        assertThat(json).isEqualTo("{\"expiresAt\":\"2027-01-04T09:30:15Z\"}");
    }

    @Test
    void fractionalSecondsAreKept() throws Exception {
        String json = objectMapper.writeValueAsString(
                Map.of("at", LocalDateTime.of(2027, 1, 4, 9, 30, 15, 123_000_000)));

        assertThat(json).isEqualTo("{\"at\":\"2027-01-04T09:30:15.123Z\"}");
    }

    private static ObjectMapper buildObjectMapper() {
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        new JacksonConfig().utcLocalDateTimeCustomizer().customize(builder);
        return builder.build();
    }
}
