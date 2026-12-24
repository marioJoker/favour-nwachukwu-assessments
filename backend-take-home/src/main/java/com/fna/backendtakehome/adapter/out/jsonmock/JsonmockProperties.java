package com.fna.backendtakehome.adapter.out.jsonmock;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("jsonmock")
public record JsonmockProperties(String baseUrl, Duration connectTimeout, Duration readTimeout, int maxPages,
                                 Duration overallTimeout) {

    public JsonmockProperties {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalArgumentException("jsonmock.base-url must not be blank");
        }
        requirePositive("jsonmock.connect-timeout", connectTimeout);
        requirePositive("jsonmock.read-timeout", readTimeout);
        requirePositive("jsonmock.overall-timeout", overallTimeout);
        if (maxPages < 1) {
            throw new IllegalArgumentException("jsonmock.max-pages must be at least 1, was " + maxPages);
        }
    }

    private static void requirePositive(String name, Duration value) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException(name + " must be a positive duration, was " + value);
        }
    }
}
