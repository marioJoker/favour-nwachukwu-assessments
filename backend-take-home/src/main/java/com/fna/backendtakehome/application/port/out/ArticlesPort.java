package com.fna.backendtakehome.application.port.out;

import com.fna.backendtakehome.domain.Article;

import java.util.List;

public interface ArticlesPort {

    List<Article> findByAuthor(String author);
}
