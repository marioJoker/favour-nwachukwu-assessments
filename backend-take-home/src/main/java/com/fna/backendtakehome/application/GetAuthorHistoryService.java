package com.fna.backendtakehome.application;

import com.fna.backendtakehome.application.port.out.ArticlesPort;
import com.fna.backendtakehome.application.port.out.AuthorProfilePort;
import com.fna.backendtakehome.domain.Article;
import com.fna.backendtakehome.domain.AuthorHistory;
import com.fna.backendtakehome.domain.AuthorProfile;
import com.fna.backendtakehome.domain.BlankAuthorException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class GetAuthorHistoryService implements GetAuthorHistoryUseCase {

    private final AuthorProfilePort authorProfilePort;
    private final ArticlesPort articlesPort;

    public GetAuthorHistoryService(AuthorProfilePort authorProfilePort, ArticlesPort articlesPort) {
        this.authorProfilePort = authorProfilePort;
        this.articlesPort = articlesPort;
    }

    @Override
    public List<String> getAuthorHistory(String author) {
        if (author == null || author.isBlank()) {
            throw new BlankAuthorException();
        }
        String name = author.strip();
        Optional<AuthorProfile> profile = authorProfilePort.findByUsername(name);
        List<Article> articles = articlesPort.findByAuthor(name);
        return AuthorHistory.of(profile, articles);
    }
}
