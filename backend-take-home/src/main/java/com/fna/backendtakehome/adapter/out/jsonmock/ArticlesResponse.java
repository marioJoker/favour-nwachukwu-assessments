package com.fna.backendtakehome.adapter.out.jsonmock;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
record ArticlesResponse(@JsonProperty("total_pages") Integer totalPages, List<Item> data, Object error)
        implements JsonmockEnvelope {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Item(Object title, @JsonProperty("story_title") Object storyTitle) {
    }
}
