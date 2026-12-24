package com.fna.backendtakehome;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthorHistoryEndToEndTest {

    @RegisterExtension
    static WireMockExtension upstream = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    @DynamicPropertySource
    static void pointJsonmockAtWireMock(DynamicPropertyRegistry registry) {
        registry.add("jsonmock.base-url", () -> upstream.baseUrl() + "/api");
    }

    @Value("${local.server.port}")
    private int port;

    @Test
    void returnsExactHistoryForTwoPageAuthorCoveringAllTitleCases() {
        upstream.stubFor(get(urlPathEqualTo("/api/article_users"))
                .withQueryParam("username", equalTo("epaga"))
                .withQueryParam("page", equalTo("1"))
                .willReturn(okJson("""
                        {"page":1,"per_page":10,"total":1,"total_pages":1,
                         "data":[{"id":1,"username":"epaga","about":"Java developer<p>iOS developer by night","submitted":654}]}
                        """)));
        upstream.stubFor(get(urlPathEqualTo("/api/articles"))
                .withQueryParam("author", equalTo("epaga"))
                .withQueryParam("page", equalTo("1"))
                .willReturn(okJson("""
                        {"page":1,"per_page":3,"total":6,"total_pages":2,
                         "data":[{"title":"A Message to Our Customers","story_title":null,"author":"epaga"},
                                 {"title":null,"story_title":"Story title used when title is null","author":"epaga"},
                                 {"title":null,"story_title":null,"author":"epaga"}]}
                        """)));
        upstream.stubFor(get(urlPathEqualTo("/api/articles"))
                .withQueryParam("author", equalTo("epaga"))
                .withQueryParam("page", equalTo("2"))
                .willReturn(okJson("""
                        {"page":2,"per_page":3,"total":6,"total_pages":2,
                         "data":[{"title":"","story_title":"Story title used when title is empty","author":"epaga"},
                                 {"title":"   ","story_title":" ","author":"epaga"},
                                 {"title":"Title wins over story title","story_title":"Ignored story title","author":"epaga"}]}
                        """)));

        ResponseEntity<String[]> response = RestClient.create("http://localhost:" + port)
                .get()
                .uri("/api/authors/{authorName}/history", "epaga")
                .retrieve()
                .toEntity(String[].class);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType().isCompatibleWith(MediaType.APPLICATION_JSON)).isTrue();
        assertThat(response.getBody()).containsExactly(
                "Java developer<p>iOS developer by night",
                "A Message to Our Customers",
                "Story title used when title is null",
                "Story title used when title is empty",
                "Title wins over story title");

        upstream.verify(3, anyRequestedFor(anyUrl()));
        upstream.verify(1, getRequestedFor(urlPathEqualTo("/api/article_users")));
        upstream.verify(2, getRequestedFor(urlPathEqualTo("/api/articles")));
    }
}
