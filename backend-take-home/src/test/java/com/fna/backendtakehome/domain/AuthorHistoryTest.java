package com.fna.backendtakehome.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class AuthorHistoryTest {

    private static final Optional<AuthorProfile> NO_PROFILE = Optional.empty();

    private static List<String> historyOf(Article... articles) {
        return AuthorHistory.of(NO_PROFILE, List.of(articles));
    }

    @Test
    void usesTitleWhenStoryTitleIsNull() {
        assertThat(historyOf(new Article("A title", null)))
                .containsExactly("A title");
    }

    @Test
    void prefersTitleWhenBothArePresent() {
        assertThat(historyOf(new Article("A title", "A story title")))
                .containsExactly("A title");
    }

    @ParameterizedTest(name = "title = [{0}]")
    @NullSource
    @ValueSource(strings = {"", " ", "   ", "\t", "\n", " \t\r\n "})
    void usesStoryTitleWhenTitleIsBlank(String blankTitle) {
        assertThat(historyOf(new Article(blankTitle, "A story title")))
                .containsExactly("A story title");
    }

    @ParameterizedTest(name = "title = [{0}], story_title = [{1}]")
    @MethodSource("blankPairs")
    void skipsRecordWhenTitleAndStoryTitleAreBlank(String blankTitle, String blankStoryTitle) {
        assertThat(historyOf(new Article(blankTitle, blankStoryTitle)))
                .isEmpty();
    }

    @Test
    void skippedRecordDoesNotAffectItsNeighbours() {
        assertThat(historyOf(
                new Article("First", null),
                new Article(null, "  "),
                new Article("", "Third")))
                .containsExactly("First", "Third");
    }

    private static Stream<Arguments> blankPairs() {
        return Stream.of(
                Arguments.of(null, null),
                Arguments.of(null, ""),
                Arguments.of("", null),
                Arguments.of("", ""),
                Arguments.of("  ", null),
                Arguments.of(null, "  "),
                Arguments.of(" \t\n", " \t\n"));
    }
}
