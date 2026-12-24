package com.fna.backendtakehome.adapter.out.jsonmock;

import com.fna.backendtakehome.application.port.out.AuthorProfilePort;
import com.fna.backendtakehome.domain.AuthorProfile;
import org.springframework.web.client.RestClient;

import java.util.Optional;

public class JsonmockAuthorProfileAdapter implements AuthorProfilePort {

    private final RestClient restClient;

    public JsonmockAuthorProfileAdapter(RestClient restClient) {
        this.restClient = restClient;
    }

    @Override
    public Optional<AuthorProfile> findByUsername(String username) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
