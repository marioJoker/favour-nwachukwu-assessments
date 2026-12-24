package com.fna.backendtakehome.adapter.out.jsonmock;

import com.fna.backendtakehome.application.port.out.UpstreamException;
import com.fna.backendtakehome.application.port.out.UpstreamTimeoutException;
import com.fna.backendtakehome.domain.Article;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.github.tomakehurst.wiremock.stubbing.ServeEvent;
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
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;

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

class JsonmockArticlesAdapterTest {

    private static final String ARTICLES_PATH = "/api/articles";
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration SHORT_READ_TIMEOUT = Duration.ofMillis(200);

    @RegisterExtension
    static WireMockExtension wireMock = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    private JsonmockArticlesAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = adapterWithReadTimeout(READ_TIMEOUT);
    }

    private static JsonmockArticlesAdapter adapterWithReadTimeout(Duration readTimeout) {
        return adapterWith(wireMock.baseUrl() + "/api", readTimeout, 100);
    }

    private static JsonmockArticlesAdapter adapterWithMaxPages(int maxPages) {
        return adapterWith(wireMock.baseUrl() + "/api", READ_TIMEOUT, maxPages);
    }

    private static JsonmockArticlesAdapter adapterWith(String baseUrl, Duration readTimeout, int maxPages) {
        JsonmockProperties properties = new JsonmockProperties(
                baseUrl, Duration.ofSeconds(5), readTimeout, maxPages, Duration.ofSeconds(30));
        return new JsonmockArticlesAdapter(new JsonmockConfiguration().jsonmockRestClient(properties), properties);
    }

    /** Each upstream request served so far counts as 400 ms of elapsed time. */
    private static JsonmockArticlesAdapter adapterWithOverallTimeout(Duration overallTimeout) {
        Instant start = Instant.parse("2026-01-01T00:00:00Z");
        InstantSource clock = () -> start.plusMillis(400L * wireMock.getAllServeEvents().size());
        JsonmockProperties properties = new JsonmockProperties(
                wireMock.baseUrl() + "/api", Duration.ofSeconds(5), READ_TIMEOUT, 100, overallTimeout);
        return new JsonmockArticlesAdapter(
                new JsonmockConfiguration().jsonmockRestClient(properties), properties, clock);
    }

    private void stubFivePages() {
        for (int page = 1; page <= 5; page++) {
            stubPage("epaga", page, """
                    {"page":%d,"per_page":1,"total":5,"total_pages":5,"data":[{"title":"P%d"}]}
                    """.formatted(page, page));
        }
    }

    private void stubAnyPage(String body) {
        wireMock.stubFor(get(urlPathEqualTo(ARTICLES_PATH)).willReturn(okJson(body)));
    }

    private void assertUpstreamFailure() {
        assertThatThrownBy(() -> adapter.findByAuthor("epaga"))
                .isExactlyInstanceOf(UpstreamException.class)
                .hasMessageContaining("articles");
    }

    private void stubPage(String author, int page, String body) {
        wireMock.stubFor(get(urlPathEqualTo(ARTICLES_PATH))
                .withQueryParam("author", equalTo(author))
                .withQueryParam("page", equalTo(String.valueOf(page)))
                .willReturn(okJson(body)));
    }

    private List<String> requestedPages() {
        return wireMock.getAllServeEvents().reversed().stream()
                .map(ServeEvent::getRequest)
                .map(request -> request.queryParameter("page").firstValue())
                .toList();
    }

    @Test
    void requestsArticlesPathWithAuthorAndFirstPage() {
        stubPage("epaga", 1, """
                {"page":1,"per_page":10,"total":2,"total_pages":1,
                 "data":[{"title":"First","url":"http://example.com","author":"epaga","story_title":null},
                         {"title":"Second","author":"epaga","story_title":"Ignored here"}]}
                """);

        assertThat(adapter.findByAuthor("epaga"))
                .containsExactly(new Article("First", null), new Article("Second", "Ignored here"));

        wireMock.verify(1, anyRequestedFor(anyUrl()));
        wireMock.verify(1, getRequestedFor(urlPathEqualTo(ARTICLES_PATH))
                .withQueryParam("author", equalTo("epaga"))
                .withQueryParam("page", equalTo("1")));
    }

    @Test
    void urlEncodesTheAuthor() {
        String author = "john doe&x=1/é";
        stubPage(author, 1, """
                {"page":1,"per_page":10,"total":1,"total_pages":1,"data":[{"title":"Found","story_title":null}]}
                """);

        assertThat(adapter.findByAuthor(author))
                .containsExactly(new Article("Found", null));

        var request = wireMock.getAllServeEvents().getFirst().getRequest();
        assertThat(request.queryParameter("x").isPresent()).isFalse();
        assertThat(request.getUrl()).startsWith(ARTICLES_PATH + "?");
    }

    @Test
    void sendsPageParamForPageTwo() {
        stubPage("epaga", 1, """
                {"page":1,"per_page":10,"total":3,"total_pages":2,"data":[{"title":"P1-A"},{"title":"P1-B"}]}
                """);
        stubPage("epaga", 2, """
                {"page":2,"per_page":10,"total":3,"total_pages":2,"data":[{"title":"P2-A"}]}
                """);

        assertThat(adapter.findByAuthor("epaga"))
                .extracting(Article::title)
                .containsExactly("P1-A", "P1-B", "P2-A");

        assertThat(requestedPages()).containsExactly("1", "2");
    }

    @Test
    void fetchesThreePagesInOrderWithExactlyThreeRequests() {
        stubPage("epaga", 1, """
                {"page":1,"per_page":10,"total":5,"total_pages":3,"data":[{"title":"P1-A"},{"title":"P1-B"}]}
                """);
        stubPage("epaga", 2, """
                {"page":2,"per_page":10,"total":5,"total_pages":3,"data":[{"title":"P2-A"},{"title":"P2-B"}]}
                """);
        stubPage("epaga", 3, """
                {"page":3,"per_page":10,"total":5,"total_pages":3,"data":[{"title":"P3-A"}]}
                """);

        assertThat(adapter.findByAuthor("epaga"))
                .extracting(Article::title)
                .containsExactly("P1-A", "P1-B", "P2-A", "P2-B", "P3-A");

        assertThat(requestedPages()).containsExactly("1", "2", "3");
    }

    @Test
    void nullTitleAndStoryTitleAreDeserializedAsNull() {
        stubPage("epaga", 1, """
                {"page":1,"per_page":10,"total":4,"total_pages":1,
                 "data":[{"title":null,"story_title":"Story only"},
                         {"title":"Title only","story_title":null},
                         {"title":null,"story_title":null},
                         {"author":"epaga"}]}
                """);

        assertThat(adapter.findByAuthor("epaga"))
                .containsExactly(
                        new Article(null, "Story only"),
                        new Article("Title only", null),
                        new Article(null, null),
                        new Article(null, null));
    }

    @Test
    void emptyDataArrayMeansNoArticlesAndNoFurtherRequests() {
        stubPage("nosuchuser", 1, """
                {"page":1,"per_page":10,"total":0,"total_pages":0,"data":[]}
                """);

        assertThat(adapter.findByAuthor("nosuchuser"))
                .isEmpty();

        assertThat(requestedPages()).containsExactly("1");
    }

    @Test
    void http500BecomesUpstreamException() {
        wireMock.stubFor(get(urlPathEqualTo(ARTICLES_PATH)).willReturn(aResponse().withStatus(500)));

        assertThatThrownBy(() -> adapter.findByAuthor("epaga"))
                .isExactlyInstanceOf(UpstreamException.class);
    }

    @Test
    void readTimeoutBecomesUpstreamTimeoutException() {
        wireMock.stubFor(get(urlPathEqualTo(ARTICLES_PATH)).willReturn(okJson("""
                {"page":1,"per_page":10,"total":0,"total_pages":0,"data":[]}
                """).withFixedDelay((int) SHORT_READ_TIMEOUT.toMillis() * 10)));
        var impatientAdapter = adapterWithReadTimeout(SHORT_READ_TIMEOUT);

        assertThatThrownBy(() -> impatientAdapter.findByAuthor("epaga"))
                .isExactlyInstanceOf(UpstreamTimeoutException.class)
                .isInstanceOf(UpstreamException.class);
    }

    @Test
    void http500CarriesTheClientErrorAsCause() {
        wireMock.stubFor(get(urlPathEqualTo(ARTICLES_PATH)).willReturn(aResponse().withStatus(500)));

        assertThatThrownBy(() -> adapter.findByAuthor("epaga"))
                .isExactlyInstanceOf(UpstreamException.class)
                .hasCauseInstanceOf(RestClientException.class)
                .hasMessageContaining("articles");
    }

    @Test
    void readTimeoutCarriesTheSocketTimeoutAsRootCause() {
        wireMock.stubFor(get(urlPathEqualTo(ARTICLES_PATH)).willReturn(okJson("{}")
                .withFixedDelay((int) SHORT_READ_TIMEOUT.toMillis() * 10)));
        var impatientAdapter = adapterWithReadTimeout(SHORT_READ_TIMEOUT);

        assertThatThrownBy(() -> impatientAdapter.findByAuthor("epaga"))
                .isExactlyInstanceOf(UpstreamTimeoutException.class)
                .hasRootCauseInstanceOf(SocketTimeoutException.class)
                .hasMessageContaining("articles");
    }

    @Test
    void connectionRefusedBecomesUpstreamExceptionWithCause() throws IOException {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }
        var unreachableAdapter = adapterWith("http://localhost:" + closedPort + "/api", READ_TIMEOUT, 100);

        assertThatThrownBy(() -> unreachableAdapter.findByAuthor("epaga"))
                .isExactlyInstanceOf(UpstreamException.class)
                .hasCauseInstanceOf(RestClientException.class);
    }

    @Test
    void http500OnLaterPageBecomesUpstreamException() {
        stubPage("epaga", 1, """
                {"page":1,"per_page":10,"total":2,"total_pages":2,"data":[{"title":"P1-A"}]}
                """);
        wireMock.stubFor(get(urlPathEqualTo(ARTICLES_PATH))
                .withQueryParam("page", equalTo("2"))
                .willReturn(aResponse().withStatus(500)));

        assertUpstreamFailure();
    }

    @Test
    void malformedJsonBecomesUpstreamException() {
        stubAnyPage("{\"page\":1,\"total_pages\":1,\"data\":[{\"title\":");

        assertUpstreamFailure();
    }

    @Test
    void emptyBodyBecomesUpstreamException() {
        wireMock.stubFor(get(urlPathEqualTo(ARTICLES_PATH)).willReturn(aResponse().withStatus(200)));

        assertUpstreamFailure();
    }

    @Test
    void missingDataFieldBecomesUpstreamException() {
        stubAnyPage("""
                {"page":1,"per_page":10,"total":0,"total_pages":1}
                """);

        assertUpstreamFailure();
    }

    @Test
    void nullDataFieldBecomesUpstreamException() {
        stubAnyPage("""
                {"page":1,"per_page":10,"total":0,"total_pages":1,"data":null}
                """);

        assertUpstreamFailure();
    }

    @Test
    void missingDataFieldOnLaterPageBecomesUpstreamException() {
        stubPage("epaga", 1, """
                {"page":1,"per_page":10,"total":2,"total_pages":2,"data":[{"title":"P1-A"}]}
                """);
        stubPage("epaga", 2, """
                {"page":2,"per_page":10,"total":2,"total_pages":2}
                """);

        assertUpstreamFailure();
    }

    @Test
    void bodyWithErrorFieldBecomesUpstreamException() {
        stubAnyPage("""
                {"error":"Unknown resource","page":1,"per_page":10,"total":1,"total_pages":1,"data":[{"title":"Looks fine"}]}
                """);

        assertUpstreamFailure();
    }

    @Test
    void missingTotalPagesBecomesUpstreamException() {
        stubAnyPage("""
                {"page":1,"per_page":10,"total":1,"data":[{"title":"First"}]}
                """);

        assertUpstreamFailure();
    }

    @Test
    void nullTotalPagesBecomesUpstreamException() {
        stubAnyPage("""
                {"page":1,"per_page":10,"total":1,"total_pages":null,"data":[{"title":"First"}]}
                """);

        assertUpstreamFailure();
    }

    @ParameterizedTest(name = "total_pages = {0}")
    @ValueSource(ints = {-1, -100})
    void negativeTotalPagesBecomesUpstreamException(int totalPages) {
        stubAnyPage("""
                {"page":1,"per_page":10,"total":1,"total_pages":%d,"data":[{"title":"First"}]}
                """.formatted(totalPages));

        assertUpstreamFailure();
        assertThat(requestedPages()).containsExactly("1");
    }

    @ParameterizedTest(name = "title = {0}")
    @ValueSource(strings = {"123", "1.5", "true", "{\"text\":\"nested\"}", "[\"a\"]"})
    void nonStringTitleBecomesUpstreamException(String jsonValue) {
        stubAnyPage("""
                {"page":1,"per_page":10,"total":1,"total_pages":1,"data":[{"title":%s,"story_title":"Story"}]}
                """.formatted(jsonValue));

        assertUpstreamFailure();
    }

    @ParameterizedTest(name = "story_title = {0}")
    @ValueSource(strings = {"123", "1.5", "true", "{\"text\":\"nested\"}", "[\"a\"]"})
    void nonStringStoryTitleBecomesUpstreamException(String jsonValue) {
        stubAnyPage("""
                {"page":1,"per_page":10,"total":1,"total_pages":1,"data":[{"title":"Title","story_title":%s}]}
                """.formatted(jsonValue));

        assertUpstreamFailure();
    }

    @Test
    void nullRecordsAreSkipped() {
        stubPage("epaga", 1, """
                {"page":1,"per_page":10,"total":4,"total_pages":1,
                 "data":[null,{"title":"First"},null,{"title":"Second"}]}
                """);

        assertThat(adapter.findByAuthor("epaga"))
                .containsExactly(new Article("First", null), new Article("Second", null));
    }

    @Test
    void totalPagesIsReadFromTheFirstPageOnly() {
        stubPage("epaga", 1, """
                {"page":1,"per_page":10,"total":2,"total_pages":2,"data":[{"title":"P1-A"}]}
                """);
        stubPage("epaga", 2, """
                {"page":2,"per_page":10,"total":9,"total_pages":5,"data":[{"title":"P2-A"}]}
                """);

        assertThat(adapter.findByAuthor("epaga"))
                .extracting(Article::title)
                .containsExactly("P1-A", "P2-A");
        assertThat(requestedPages()).containsExactly("1", "2");
    }

    @Test
    void totalPagesAboveTheCapBecomesUpstreamExceptionAfterOneRequest() {
        stubAnyPage("""
                {"page":1,"per_page":10,"total":30,"total_pages":3,"data":[{"title":"P1-A"}]}
                """);
        var cappedAdapter = adapterWithMaxPages(2);

        assertThatThrownBy(() -> cappedAdapter.findByAuthor("epaga"))
                .isExactlyInstanceOf(UpstreamException.class)
                .hasMessageContaining("articles");
        assertThat(requestedPages()).containsExactly("1");
    }

    @Test
    void totalPagesEqualToTheCapIsAllowed() {
        stubPage("epaga", 1, """
                {"page":1,"per_page":10,"total":2,"total_pages":2,"data":[{"title":"P1-A"}]}
                """);
        stubPage("epaga", 2, """
                {"page":2,"per_page":10,"total":2,"total_pages":2,"data":[{"title":"P2-A"}]}
                """);

        assertThat(adapterWithMaxPages(2).findByAuthor("epaga"))
                .extracting(Article::title)
                .containsExactly("P1-A", "P2-A");
    }

    @Test
    void doesNotRetryAfterHttp500() {
        wireMock.stubFor(get(urlPathEqualTo(ARTICLES_PATH)).willReturn(aResponse().withStatus(500)));

        assertUpstreamFailure();
        wireMock.verify(1, anyRequestedFor(anyUrl()));
    }

    @Test
    void doesNotRetryAfterMalformedJson() {
        stubAnyPage("{\"page\":1,\"total_pages\":1,\"data\":[{\"title\":");

        assertUpstreamFailure();
        wireMock.verify(1, anyRequestedFor(anyUrl()));
    }

    @ParameterizedTest(name = "status = {0}")
    @ValueSource(ints = {400, 404, 429})
    void http4xxWithErrorBodyBecomesUpstreamException(int status) {
        wireMock.stubFor(get(urlPathEqualTo(ARTICLES_PATH)).willReturn(aResponse()
                .withStatus(status)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"error\":\"Unknown resource\"}")));

        assertUpstreamFailure();
        wireMock.verify(1, anyRequestedFor(anyUrl()));
    }

    @Test
    void stopsWithTimeoutOnceTheOverallDeadlineHasPassed() {
        stubFivePages();
        var deadlineAdapter = adapterWithOverallTimeout(Duration.ofMillis(1000));

        assertThatThrownBy(() -> deadlineAdapter.findByAuthor("epaga"))
                .isExactlyInstanceOf(UpstreamTimeoutException.class)
                .hasMessageContaining("articles");
        assertThat(requestedPages()).containsExactly("1", "2", "3");
    }

    @Test
    void fetchesEveryPageWhenTheOverallDeadlineIsNotReached() {
        stubFivePages();
        var deadlineAdapter = adapterWithOverallTimeout(Duration.ofMillis(2000));

        assertThat(deadlineAdapter.findByAuthor("epaga"))
                .extracting(Article::title)
                .containsExactly("P1", "P2", "P3", "P4", "P5");
    }

    @Test
    void elapsedTimeEqualToTheOverallDeadlineIsStillAllowed() {
        stubFivePages();
        var deadlineAdapter = adapterWithOverallTimeout(Duration.ofMillis(1600));

        assertThat(deadlineAdapter.findByAuthor("epaga"))
                .hasSize(5);
    }
}
