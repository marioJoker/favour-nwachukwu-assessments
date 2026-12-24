package com.fna.backendtakehome.application.port.out;

import com.fna.backendtakehome.domain.AuthorProfile;

import java.util.Optional;

public interface AuthorProfilePort {

    Optional<AuthorProfile> findByUsername(String username);
}
