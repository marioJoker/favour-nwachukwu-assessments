package com.fna.backendtakehome.adapter.out.jsonmock;

import com.fna.backendtakehome.application.port.out.UpstreamException;
import com.fna.backendtakehome.application.port.out.UpstreamTimeoutException;
import com.fna.backendtakehome.domain.AuthorProfile;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.client.RestClientException;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.SocketTimeoutException;
import java.time.Duration;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JsonmockAuthorProfileAdapterTest {

    private static final String USERS_PATH = "/api/article_users";
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration SHORT_READ_TIMEOUT = Duration.ofMillis(200);

    @RegisterExtension
    static WireMockExtension wireMock = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    private JsonmockAuthorProfileAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = adapterWithReadTimeout(READ_TIMEOUT);
    }

    private static JsonmockAuthorProfileAdapter adapterWithReadTimeout(Duration readTimeout) {
        return adapterWith(wireMock.baseUrl() + "/api", readTimeout);
    }

    private static JsonmockAuthorProfileAdapter adapterWith(String baseUrl, Duration readTimeout) {
        JsonmockProperties properties = new JsonmockProperties(
                baseUrl, Duration.ofSeconds(5), readTimeout, 100, Duration.ofSeconds(30));
        return new JsonmockAuthorProfileAdapter(new JsonmockConfiguration().jsonmockRestClient(properties));
    }

    private void stubUsers(String body) {
        wireMock.stubFor(get(urlPathEqualTo(USERS_PATH)).willReturn(okJson(body)));
    }

    private void assertUpstreamFailure() {
        assertThatThrownBy(() -> adapter.findByUsername("epaga"))
                .isExactlyInstanceOf(UpstreamException.class)
                .hasMessageContaining("article_users");
    }

    @Test
    void requestsArticleUsersPathWithUsernameAndFirstPage() {
        wireMock.stubFor(get(urlPathEqualTo(USERS_PATH)).willReturn(okJson("""
                {"page":1,"per_page":10,"total":1,"total_pages":1,
                 "data":[{"id":1,"username":"epaga","about":"Java developer<p>iOS developer","submitted":654}]}
                """)));

        assertThat(adapter.findByUsername("epaga"))
                .contains(new AuthorProfile("Java developer<p>iOS developer"));

        wireMock.verify(1, anyRequestedFor(anyUrl()));
        wireMock.verify(1, getRequestedFor(urlPathEqualTo(USERS_PATH))
                .withQueryParam("username", equalTo("epaga"))
                .withQueryParam("page", equalTo("1")));
    }

    @Test
    void urlEncodesTheUsername() {
        String username = "john doe&x=1/é";
        wireMock.stubFor(get(urlPathEqualTo(USERS_PATH))
                .withQueryParam("username", equalTo(username))
                .willReturn(okJson("""
                        {"page":1,"per_page":10,"total":1,"total_pages":1,"data":[{"about":"Found"}]}
                        """)));

        assertThat(adapter.findByUsername(username))
                .contains(new AuthorProfile("Found"));

        var request = wireMock.getAllServeEvents().getFirst().getRequest();
        assertThat(request.queryParameter("x").isPresent()).isFalse();
        assertThat(request.getUrl()).startsWith(USERS_PATH + "?");
    }

    @Test
    void emptyDataArrayMeansNoProfile() {
        wireMock.stubFor(get(urlPathEqualTo(USERS_PATH)).willReturn(okJson("""
                {"page":1,"per_page":10,"total":0,"total_pages":0,"data":[]}
                """)));

        assertThat(adapter.findByUsername("nosuchuser"))
                .isEmpty();
    }

    @Test
    void nullAboutIsDeserializedAsNull() {
        wireMock.stubFor(get(urlPathEqualTo(USERS_PATH)).willReturn(okJson("""
                {"page":1,"per_page":10,"total":1,"total_pages":1,"data":[{"username":"quiet","about":null}]}
                """)));

        assertThat(adapter.findByUsername("quiet"))
                .contains(new AuthorProfile(null));
    }

    @Test
    void http500BecomesUpstreamException() {
        wireMock.stubFor(get(urlPathEqualTo(USERS_PATH)).willReturn(aResponse().withStatus(500)));

        assertThatThrownBy(() -> adapter.findByUsername("epaga"))
                .isExactlyInstanceOf(UpstreamException.class);
    }

    @Test
    void readTimeoutBecomesUpstreamTimeoutException() {
        wireMock.stubFor(get(urlPathEqualTo(USERS_PATH)).willReturn(okJson("""
                {"page":1,"per_page":10,"total":0,"total_pages":0,"data":[]}
                """).withFixedDelay((int) SHORT_READ_TIMEOUT.toMillis() * 10)));
        var impatientAdapter = adapterWithReadTimeout(SHORT_READ_TIMEOUT);

        assertThatThrownBy(() -> impatientAdapter.findByUsername("epaga"))
                .isExactlyInstanceOf(UpstreamTimeoutException.class)
                .isInstanceOf(UpstreamException.class);
    }

    @Test
    void http500CarriesTheClientErrorAsCause() {
        wireMock.stubFor(get(urlPathEqualTo(USERS_PATH)).willReturn(aResponse().withStatus(500)));

        assertThatThrownBy(() -> adapter.findByUsername("epaga"))
                .isExactlyInstanceOf(UpstreamException.class)
                .hasCauseInstanceOf(RestClientException.class)
                .hasMessageContaining("article_users");
    }

    @Test
    void readTimeoutCarriesTheSocketTimeoutAsRootCause() {
        wireMock.stubFor(get(urlPathEqualTo(USERS_PATH)).willReturn(okJson("{}")
                .withFixedDelay((int) SHORT_READ_TIMEOUT.toMillis() * 10)));
        var impatientAdapter = adapterWithReadTimeout(SHORT_READ_TIMEOUT);

        assertThatThrownBy(() -> impatientAdapter.findByUsername("epaga"))
                .isExactlyInstanceOf(UpstreamTimeoutException.class)
                .hasRootCauseInstanceOf(SocketTimeoutException.class)
                .hasMessageContaining("article_users");
    }

    @Test
    void connectionRefusedBecomesUpstreamExceptionWithCause() throws IOException {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }
        var unreachableAdapter = adapterWith("http://localhost:" + closedPort + "/api", READ_TIMEOUT);

        assertThatThrownBy(() -> unreachableAdapter.findByUsername("epaga"))
                .isExactlyInstanceOf(UpstreamException.class)
                .hasCauseInstanceOf(RestClientException.class);
    }

    @Test
    void malformedJsonBecomesUpstreamException() {
        stubUsers("{\"page\":1,\"data\":[{\"about\":");

        assertUpstreamFailure();
    }

    @Test
    void emptyBodyBecomesUpstreamException() {
        wireMock.stubFor(get(urlPathEqualTo(USERS_PATH)).willReturn(aResponse().withStatus(200)));

        assertUpstreamFailure();
    }

    @Test
    void missingDataFieldBecomesUpstreamException() {
        stubUsers("""
                {"page":1,"per_page":10,"total":0,"total_pages":0}
                """);

        assertUpstreamFailure();
    }

    @Test
    void nullDataFieldBecomesUpstreamException() {
        stubUsers("""
                {"page":1,"per_page":10,"total":0,"total_pages":0,"data":null}
                """);

        assertUpstreamFailure();
    }

    @Test
    void bodyWithErrorFieldBecomesUpstreamException() {
        stubUsers("""
                {"error":"Unknown resource","page":1,"per_page":10,"total":1,"total_pages":1,"data":[{"about":"Looks fine"}]}
                """);

        assertUpstreamFailure();
    }

    @Test
    void usesOnlyTheFirstRecord() {
        stubUsers("""
                {"page":1,"per_page":10,"total":2,"total_pages":1,"data":[{"about":"First"},{"about":"Second"}]}
                """);

        assertThat(adapter.findByUsername("epaga"))
                .contains(new AuthorProfile("First"));
    }

    @Test
    void nullRecordsAreSkipped() {
        stubUsers("""
                {"page":1,"per_page":10,"total":2,"total_pages":1,"data":[null,{"about":"After a null record"}]}
                """);

        assertThat(adapter.findByUsername("epaga"))
                .contains(new AuthorProfile("After a null record"));
    }

    @Test
    void onlyNullRecordsMeansNoProfile() {
        stubUsers("""
                {"page":1,"per_page":10,"total":1,"total_pages":1,"data":[null]}
                """);

        assertThat(adapter.findByUsername("epaga"))
                .isEmpty();
    }

    @Test
    void doesNotRetryAfterHttp500() {
        wireMock.stubFor(get(urlPathEqualTo(USERS_PATH)).willReturn(aResponse().withStatus(500)));

        assertUpstreamFailure();
        wireMock.verify(1, anyRequestedFor(anyUrl()));
    }

    @ParameterizedTest(name = "status = {0}")
    @ValueSource(ints = {400, 404, 429})
    void http4xxWithErrorBodyBecomesUpstreamException(int status) {
        wireMock.stubFor(get(urlPathEqualTo(USERS_PATH)).willReturn(aResponse()
                .withStatus(status)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"error\":\"Unknown resource\"}")));

        assertUpstreamFailure();
        wireMock.verify(1, anyRequestedFor(anyUrl()));
    }
}
