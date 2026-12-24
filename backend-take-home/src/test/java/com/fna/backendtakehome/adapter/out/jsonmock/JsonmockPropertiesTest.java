package com.fna.backendtakehome.adapter.out.jsonmock;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JsonmockPropertiesTest {

    private static final String BASE_URL = "https://example.test/api";
    private static final Duration ONE_SECOND = Duration.ofSeconds(1);

    private static Duration duration(String text) {
        return text == null ? null : Duration.parse(text);
    }

    @Test
    void acceptsValidValues() {
        JsonmockProperties properties = new JsonmockProperties(BASE_URL, ONE_SECOND, ONE_SECOND, 1, ONE_SECOND);

        assertThat(properties.baseUrl()).isEqualTo(BASE_URL);
        assertThat(properties.maxPages()).isEqualTo(1);
    }

    @ParameterizedTest(name = "base-url = [{0}]")
    @NullSource
    @ValueSource(strings = {"", " ", "\t\n"})
    void rejectsBlankBaseUrl(String baseUrl) {
        assertThatThrownBy(() -> new JsonmockProperties(baseUrl, ONE_SECOND, ONE_SECOND, 100, ONE_SECOND))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("jsonmock.base-url");
    }

    @ParameterizedTest(name = "connect-timeout = {0}")
    @NullSource
    @ValueSource(strings = {"PT0S", "PT-1S"})
    void rejectsMissingOrNonPositiveConnectTimeout(String value) {
        assertThatThrownBy(() -> new JsonmockProperties(BASE_URL, duration(value), ONE_SECOND, 100, ONE_SECOND))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("jsonmock.connect-timeout");
    }

    @ParameterizedTest(name = "read-timeout = {0}")
    @NullSource
    @ValueSource(strings = {"PT0S", "PT-1S"})
    void rejectsMissingOrNonPositiveReadTimeout(String value) {
        assertThatThrownBy(() -> new JsonmockProperties(BASE_URL, ONE_SECOND, duration(value), 100, ONE_SECOND))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("jsonmock.read-timeout");
    }

    @ParameterizedTest(name = "overall-timeout = {0}")
    @NullSource
    @ValueSource(strings = {"PT0S", "PT-1S"})
    void rejectsMissingOrNonPositiveOverallTimeout(String value) {
        assertThatThrownBy(() -> new JsonmockProperties(BASE_URL, ONE_SECOND, ONE_SECOND, 100, duration(value)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("jsonmock.overall-timeout");
    }

    @ParameterizedTest(name = "max-pages = {0}")
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void rejectsNonPositiveMaxPages(int maxPages) {
        assertThatThrownBy(() -> new JsonmockProperties(BASE_URL, ONE_SECOND, ONE_SECOND, maxPages, ONE_SECOND))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("jsonmock.max-pages");
    }
}
