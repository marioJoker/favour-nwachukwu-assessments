package com.fna.backendtakehome.adapter.out.jsonmock;

import com.fna.backendtakehome.application.port.out.ArticlesPort;
import com.fna.backendtakehome.domain.Article;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;

@Component
public class JsonmockArticlesAdapter implements ArticlesPort {

    private final RestClient restClient;

    public JsonmockArticlesAdapter(RestClient restClient) {
        this.restClient = restClient;
    }

    @Override
    public List<Article> findByAuthor(String author) {
        ArticlesResponse firstPage = fetchPage(author, 1);
        List<Article> articles = new ArrayList<>(toArticles(firstPage));
        for (int page = 2; page <= firstPage.totalPages(); page++) {
            articles.addAll(toArticles(fetchPage(author, page)));
        }
        return articles;
    }

    private ArticlesResponse fetchPage(String author, int page) {
        return JsonmockRequests.get(restClient, ArticlesResponse.class,
                "/articles?author={author}&page={page}", author, page);
    }

    private static List<Article> toArticles(ArticlesResponse response) {
        return response.data().stream()
                .map(item -> new Article(item.title(), item.storyTitle()))
                .toList();
    }
}
