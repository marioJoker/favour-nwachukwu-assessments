package com.fna.backendtakehome.application;

import com.fna.backendtakehome.application.port.out.ArticlesPort;
import com.fna.backendtakehome.application.port.out.AuthorProfilePort;

import java.util.List;

public class GetAuthorHistoryService implements GetAuthorHistoryUseCase {

    private final AuthorProfilePort authorProfilePort;
    private final ArticlesPort articlesPort;

    public GetAuthorHistoryService(AuthorProfilePort authorProfilePort, ArticlesPort articlesPort) {
        this.authorProfilePort = authorProfilePort;
        this.articlesPort = articlesPort;
    }

    @Override
    public List<String> getAuthorHistory(String author) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
