package com.fna.backendtakehome.adapter.out.jsonmock;

import com.fna.backendtakehome.application.port.out.ArticlesPort;
import com.fna.backendtakehome.domain.Article;

import java.util.List;

public class JsonmockArticlesAdapter implements ArticlesPort {

    @Override
    public List<Article> findByAuthor(String author) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
