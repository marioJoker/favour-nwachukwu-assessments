package com.fna.backendtakehome.adapter.out.jsonmock;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
record ArticleUsersResponse(List<User> data, Object error) implements JsonmockEnvelope {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record User(String about) {
    }
}
