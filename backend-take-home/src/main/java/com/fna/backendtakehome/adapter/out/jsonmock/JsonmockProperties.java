package com.fna.backendtakehome.adapter.out.jsonmock;

import java.time.Duration;

public record JsonmockProperties(String baseUrl, Duration connectTimeout, Duration readTimeout, int maxPages) {
}
