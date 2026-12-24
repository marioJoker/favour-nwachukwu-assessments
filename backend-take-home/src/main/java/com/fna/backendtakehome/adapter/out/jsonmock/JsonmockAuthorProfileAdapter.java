package com.fna.backendtakehome.adapter.out.jsonmock;

import com.fna.backendtakehome.application.port.out.AuthorProfilePort;
import com.fna.backendtakehome.domain.AuthorProfile;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Objects;
import java.util.Optional;

@Component
public class JsonmockAuthorProfileAdapter implements AuthorProfilePort {

    private static final String USERS_URI = "/article_users?username={username}&page={page}";

    private final RestClient restClient;

    public JsonmockAuthorProfileAdapter(RestClient restClient) {
        this.restClient = restClient;
    }

    @Override
    public Optional<AuthorProfile> findByUsername(String username) {
        ArticleUsersResponse response = JsonmockRequests.get(restClient, ArticleUsersResponse.class,
                USERS_URI, username, 1);
        return response.data().stream()
                .filter(Objects::nonNull)
                .findFirst()
                .map(user -> new AuthorProfile(user.about()));
    }
}
