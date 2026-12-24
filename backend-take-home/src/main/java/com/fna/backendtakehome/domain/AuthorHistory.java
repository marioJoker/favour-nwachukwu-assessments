package com.fna.backendtakehome.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class AuthorHistory {

    private AuthorHistory() {
    }

    public static List<String> of(Optional<AuthorProfile> profile, List<Article> articles) {
        List<String> history = new ArrayList<>();
        profile.map(AuthorProfile::about)
                .filter(about -> !isBlank(about))
                .ifPresent(history::add);
        for (Article article : articles) {
            if (!isBlank(article.title())) {
                history.add(article.title());
            } else if (!isBlank(article.storyTitle())) {
                history.add(article.storyTitle());
            }
        }
        return history;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
