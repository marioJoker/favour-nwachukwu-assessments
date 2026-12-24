package com.fna.backendtakehome.adapter.out.jsonmock;

import com.fna.backendtakehome.application.port.out.ArticlesPort;
import com.fna.backendtakehome.application.port.out.UpstreamException;
import com.fna.backendtakehome.application.port.out.UpstreamTimeoutException;
import com.fna.backendtakehome.domain.Article;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Component
public class JsonmockArticlesAdapter implements ArticlesPort {

    private static final String ARTICLES_URI = "/articles?author={author}&page={page}";

    private final RestClient restClient;
    private final int maxPages;
    private final Duration overallTimeout;
    private final InstantSource clock;

    @Autowired
    public JsonmockArticlesAdapter(RestClient restClient, JsonmockProperties properties) {
        this(restClient, properties, InstantSource.system());
    }

    JsonmockArticlesAdapter(RestClient restClient, JsonmockProperties properties, InstantSource clock) {
        this.restClient = restClient;
        this.maxPages = properties.maxPages();
        this.overallTimeout = properties.overallTimeout();
        this.clock = clock;
    }

    @Override
    public List<Article> findByAuthor(String author) {
        Instant deadline = clock.instant().plus(overallTimeout);
        ArticlesResponse firstPage = fetchPage(author, 1);
        int totalPages = totalPagesOf(firstPage);
        List<Article> articles = new ArrayList<>(toArticles(firstPage));
        for (int page = 2; page <= totalPages; page++) {
            if (clock.instant().isAfter(deadline)) {
                throw new UpstreamTimeoutException("Overall deadline of " + overallTimeout + " passed before page "
                        + page + " of " + totalPages + " from " + ARTICLES_URI);
            }
            articles.addAll(toArticles(fetchPage(author, page)));
        }
        return articles;
    }

    private ArticlesResponse fetchPage(String author, int page) {
        return JsonmockRequests.get(restClient, ArticlesResponse.class, ARTICLES_URI, author, page);
    }

    private int totalPagesOf(ArticlesResponse firstPage) {
        Integer totalPages = firstPage.totalPages();
        if (totalPages == null || totalPages < 0) {
            throw new UpstreamException("Invalid total_pages from " + ARTICLES_URI + ": " + totalPages);
        }
        if (totalPages > maxPages) {
            throw new UpstreamException("total_pages from " + ARTICLES_URI + " is " + totalPages
                    + ", above the cap of " + maxPages);
        }
        return totalPages;
    }

    private static List<Article> toArticles(ArticlesResponse response) {
        return response.data().stream()
                .filter(Objects::nonNull)
                .map(item -> new Article(text("title", item.title()), text("story_title", item.storyTitle())))
                .toList();
    }

    private static String text(String field, Object value) {
        if (value == null || value instanceof String) {
            return (String) value;
        }
        throw new UpstreamException("Non-string " + field + " in response from " + ARTICLES_URI);
    }
}
