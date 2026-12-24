package com.fna.backendtakehome.adapter.out.jsonmock;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("jsonmock")
public record JsonmockProperties(String baseUrl, Duration connectTimeout, Duration readTimeout, int maxPages) {
}
