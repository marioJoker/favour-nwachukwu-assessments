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

    private static List<String> historyOf(String about, Article... articles) {
        return AuthorHistory.of(Optional.of(new AuthorProfile(about)), List.of(articles));
    }

    @Test
    void storesAbout() {
        assertThat(historyOf("Java developer"))
                .containsExactly("Java developer");
    }

    @Test
    void storesAboutWithHtmlUnchanged() {
        String about = "Java developer by day<p>iOS developer by night<p>http://example.com &amp; more";

        assertThat(historyOf(about))
                .containsExactly(about);
    }

    @Test
    void storesAboutWithSurroundingWhitespaceUnchanged() {
        assertThat(historyOf("  padded about \n"))
                .containsExactly("  padded about \n");
    }

    @Test
    void storesAboutBeforeTitles() {
        assertThat(historyOf("About me", new Article("First", null), new Article(null, "Second")))
                .containsExactly("About me", "First", "Second");
    }

    @ParameterizedTest(name = "about = [{0}]")
    @NullSource
    @ValueSource(strings = {"", " ", "   ", "\t", "\n", " \t\r\n "})
    void doesNotStoreBlankAbout(String blankAbout) {
        assertThat(historyOf(blankAbout))
                .isEmpty();
    }

    @ParameterizedTest(name = "about = [{0}]")
    @NullSource
    @ValueSource(strings = {"", " ", "   ", "\t", "\n", " \t\r\n "})
    void blankAboutLeavesOnlyTitles(String blankAbout) {
        assertThat(historyOf(blankAbout, new Article("First", null)))
                .containsExactly("First");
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

    @Test
    void keepsDuplicateTitles() {
        assertThat(historyOf("Same",
                new Article("Same", null),
                new Article("Same", null),
                new Article(null, "Same"),
                new Article("Other", null),
                new Article("Same", "Other")))
                .containsExactly("Same", "Same", "Same", "Same", "Other", "Same");
    }

    @Test
    void storesTitleUnchanged() {
        String title = "  Padded <b>title</b> &amp; more \n";

        assertThat(historyOf(new Article(title, "Unused story title")))
                .containsExactly(title);
    }

    @Test
    void storesStoryTitleUnchanged() {
        String storyTitle = "\t<i>Padded</i> story title &lt;3  ";

        assertThat(historyOf(new Article(" ", storyTitle)))
                .containsExactly(storyTitle);
    }
}
