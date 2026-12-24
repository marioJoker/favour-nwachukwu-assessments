package com.fna.backendtakehome.adapter.out.jsonmock;

import com.fna.backendtakehome.application.port.out.AuthorProfilePort;
import com.fna.backendtakehome.domain.AuthorProfile;

import java.util.Optional;

public class JsonmockAuthorProfileAdapter implements AuthorProfilePort {

    @Override
    public Optional<AuthorProfile> findByUsername(String username) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
