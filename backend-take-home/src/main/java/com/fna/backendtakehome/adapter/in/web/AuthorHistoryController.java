package com.fna.backendtakehome.adapter.in.web;

import com.fna.backendtakehome.application.GetAuthorHistoryUseCase;

public class AuthorHistoryController {

    private final GetAuthorHistoryUseCase getAuthorHistoryUseCase;

    public AuthorHistoryController(GetAuthorHistoryUseCase getAuthorHistoryUseCase) {
        this.getAuthorHistoryUseCase = getAuthorHistoryUseCase;
    }
}
