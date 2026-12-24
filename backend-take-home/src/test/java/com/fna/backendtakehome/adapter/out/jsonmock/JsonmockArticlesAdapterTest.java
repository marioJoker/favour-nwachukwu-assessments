package com.fna.backendtakehome.adapter.out.jsonmock;

import com.fna.backendtakehome.application.port.out.UpstreamException;
import com.fna.backendtakehome.application.port.out.UpstreamTimeoutException;
import com.fna.backendtakehome.domain.Article;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.stubbing.ServeEvent;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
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
    private static final Duration READ_TIMEOUT = Duration.ofMillis(200);

    private static WireMockServer wireMock;

    private JsonmockArticlesAdapter adapter;

    @BeforeAll
    static void startWireMock() {
        wireMock = new WireMockServer(wireMockConfig().dynamicPort());
        wireMock.start();
    }

    @AfterAll
    static void stopWireMock() {
        wireMock.stop();
    }

    @BeforeEach
    void setUp() {
        wireMock.resetAll();
        JsonmockProperties properties = new JsonmockProperties(
                wireMock.baseUrl() + "/api", Duration.ofMillis(500), READ_TIMEOUT, 100);
        adapter = new JsonmockArticlesAdapter(new JsonmockConfiguration().jsonmockRestClient(properties));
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
                """).withFixedDelay((int) READ_TIMEOUT.toMillis() * 10)));

        assertThatThrownBy(() -> adapter.findByAuthor("epaga"))
                .isExactlyInstanceOf(UpstreamTimeoutException.class)
                .isInstanceOf(UpstreamException.class);
    }
}
