package com.fna.backendtakehome.adapter.out.jsonmock;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
record ArticleUsersResponse(List<User> data) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record User(String about) {
    }
}
