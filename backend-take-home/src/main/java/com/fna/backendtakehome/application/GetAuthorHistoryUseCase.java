package com.fna.backendtakehome.application;

import java.util.List;

public interface GetAuthorHistoryUseCase {

    List<String> getAuthorHistory(String author);
}
