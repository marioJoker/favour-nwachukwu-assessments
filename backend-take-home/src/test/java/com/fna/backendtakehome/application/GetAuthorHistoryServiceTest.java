package com.fna.backendtakehome.application;

import com.fna.backendtakehome.application.port.out.ArticlesPort;
import com.fna.backendtakehome.application.port.out.AuthorProfilePort;
import com.fna.backendtakehome.application.port.out.UpstreamException;
import com.fna.backendtakehome.application.port.out.UpstreamTimeoutException;
import com.fna.backendtakehome.domain.Article;
import com.fna.backendtakehome.domain.AuthorProfile;
import com.fna.backendtakehome.domain.BlankAuthorException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GetAuthorHistoryServiceTest {

    private static final String AUTHOR = "epaga";

    private final FakeAuthorProfilePort authorProfilePort = new FakeAuthorProfilePort();
    private final FakeArticlesPort articlesPort = new FakeArticlesPort();
    private final GetAuthorHistoryService service = new GetAuthorHistoryService(authorProfilePort, articlesPort);

    @Test
    void aboutIsFirstInHistory() {
        authorProfilePort.profile = Optional.of(new AuthorProfile("About me"));
        articlesPort.articles = titled("First", "Second");

        assertThat(service.getAuthorHistory(AUTHOR))
                .containsExactly("About me", "First", "Second");
    }

    @Test
    void articlesAreReturnedInPortOrder() {
        articlesPort.articles = titled("First", "Second", "Third");

        assertThat(service.getAuthorHistory(AUTHOR))
                .containsExactly("First", "Second", "Third");
    }

    @Test
    void threePagesWorthOfArticlesKeepTheirOrderWithOneArticlesCall() {
        List<String> titles = IntStream.rangeClosed(1, 25).mapToObj(i -> "Title " + i).toList();
        authorProfilePort.profile = Optional.of(new AuthorProfile("About me"));
        articlesPort.articles = titled(titles.toArray(String[]::new));

        List<String> expected = new ArrayList<>(List.of("About me"));
        expected.addAll(titles);
        assertThat(service.getAuthorHistory(AUTHOR))
                .containsExactlyElementsOf(expected);
        assertThat(articlesPort.requestedAuthors)
                .containsExactly(AUTHOR);
    }

    @Test
    void bothPortsAreAskedForTheGivenAuthor() {
        service.getAuthorHistory(AUTHOR);

        assertThat(authorProfilePort.requestedUsernames).containsExactly(AUTHOR);
        assertThat(articlesPort.requestedAuthors).containsExactly(AUTHOR);
    }

    @Test
    void unknownAuthorReturnsEmptyList() {
        authorProfilePort.profile = Optional.empty();
        articlesPort.articles = List.of();

        assertThat(service.getAuthorHistory(AUTHOR))
                .isEmpty();
        assertThat(articlesPort.requestedAuthors)
                .containsExactly(AUTHOR);
    }

    @Test
    void profilePortExceptionPropagates() {
        UpstreamException failure = new UpstreamException("profile lookup failed");
        authorProfilePort.failure = failure;

        assertThatThrownBy(() -> service.getAuthorHistory(AUTHOR))
                .isSameAs(failure);
        assertThat(articlesPort.requestedAuthors)
                .isEmpty();
    }

    @Test
    void articlesPortExceptionPropagatesWithoutPartialResult() {
        UpstreamTimeoutException failure = new UpstreamTimeoutException("articles lookup timed out");
        authorProfilePort.profile = Optional.of(new AuthorProfile("About me"));
        articlesPort.failure = failure;

        assertThatThrownBy(() -> service.getAuthorHistory(AUTHOR))
                .isSameAs(failure);
    }

    @Test
    void trimsAuthorNameBeforeCallingPorts() {
        authorProfilePort.profile = Optional.of(new AuthorProfile("About me"));
        articlesPort.articles = titled("First");

        assertThat(service.getAuthorHistory("  epaga \t\n"))
                .containsExactly("About me", "First");
        assertThat(authorProfilePort.requestedUsernames).containsExactly("epaga");
        assertThat(articlesPort.requestedAuthors).containsExactly("epaga");
    }

    @Test
    void keepsCaseAndInnerWhitespaceOfAuthorName() {
        service.getAuthorHistory(" John  Doe ");

        assertThat(authorProfilePort.requestedUsernames).containsExactly("John  Doe");
        assertThat(articlesPort.requestedAuthors).containsExactly("John  Doe");
    }

    @ParameterizedTest(name = "author = [{0}]")
    @NullSource
    @ValueSource(strings = {"", " ", "   ", "\t", "\n", " \t\r\n "})
    void rejectsBlankAuthorNameBeforeAnyPortCall(String blankAuthor) {
        assertThatThrownBy(() -> service.getAuthorHistory(blankAuthor))
                .isExactlyInstanceOf(BlankAuthorException.class);
        assertThat(authorProfilePort.requestedUsernames).isEmpty();
        assertThat(articlesPort.requestedAuthors).isEmpty();
    }

    private static List<Article> titled(String... titles) {
        return List.of(titles).stream()
                .map(title -> new Article(title, null))
                .toList();
    }

    private static final class FakeAuthorProfilePort implements AuthorProfilePort {

        private final List<String> requestedUsernames = new ArrayList<>();
        private Optional<AuthorProfile> profile = Optional.empty();
        private RuntimeException failure;

        @Override
        public Optional<AuthorProfile> findByUsername(String username) {
            requestedUsernames.add(username);
            if (failure != null) {
                throw failure;
            }
            return profile;
        }
    }

    private static final class FakeArticlesPort implements ArticlesPort {

        private final List<String> requestedAuthors = new ArrayList<>();
        private List<Article> articles = List.of();
        private RuntimeException failure;

        @Override
        public List<Article> findByAuthor(String author) {
            requestedAuthors.add(author);
            if (failure != null) {
                throw failure;
            }
            return articles;
        }
    }
}
