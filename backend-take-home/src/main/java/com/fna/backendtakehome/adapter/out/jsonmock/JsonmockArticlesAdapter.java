package com.fna.backendtakehome.adapter.out.jsonmock;

import com.fna.backendtakehome.application.port.out.ArticlesPort;
import com.fna.backendtakehome.domain.Article;
import org.springframework.web.client.RestClient;

import java.util.List;

public class JsonmockArticlesAdapter implements ArticlesPort {

    private final RestClient restClient;

    public JsonmockArticlesAdapter(RestClient restClient) {
        this.restClient = restClient;
    }

    @Override
    public List<Article> findByAuthor(String author) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
