package com.fna.backendtakehome.adapter.in.web;

import com.fna.backendtakehome.application.GetAuthorHistoryUseCase;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class AuthorHistoryController {

    private final GetAuthorHistoryUseCase getAuthorHistoryUseCase;

    public AuthorHistoryController(GetAuthorHistoryUseCase getAuthorHistoryUseCase) {
        this.getAuthorHistoryUseCase = getAuthorHistoryUseCase;
    }

    @GetMapping("/api/authors/{authorName}/history")
    public List<String> getAuthorHistory(@PathVariable String authorName) {
        return getAuthorHistoryUseCase.getAuthorHistory(authorName);
    }
}
