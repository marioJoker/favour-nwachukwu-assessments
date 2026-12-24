package com.fna.backendtakehome.adapter.out.jsonmock;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
record ArticlesResponse(@JsonProperty("total_pages") int totalPages, List<Item> data) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Item(String title, @JsonProperty("story_title") String storyTitle) {
    }
}
