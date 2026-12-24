package com.fna.backendtakehome.application;

import com.fna.backendtakehome.application.port.out.ArticlesPort;
import com.fna.backendtakehome.application.port.out.AuthorProfilePort;
import com.fna.backendtakehome.domain.Article;
import com.fna.backendtakehome.domain.AuthorHistory;
import com.fna.backendtakehome.domain.AuthorProfile;

import java.util.List;
import java.util.Optional;

public class GetAuthorHistoryService implements GetAuthorHistoryUseCase {

    private final AuthorProfilePort authorProfilePort;
    private final ArticlesPort articlesPort;

    public GetAuthorHistoryService(AuthorProfilePort authorProfilePort, ArticlesPort articlesPort) {
        this.authorProfilePort = authorProfilePort;
        this.articlesPort = articlesPort;
    }

    @Override
    public List<String> getAuthorHistory(String author) {
        Optional<AuthorProfile> profile = authorProfilePort.findByUsername(author);
        List<Article> articles = articlesPort.findByAuthor(author);
        return AuthorHistory.of(profile, articles);
    }
}
