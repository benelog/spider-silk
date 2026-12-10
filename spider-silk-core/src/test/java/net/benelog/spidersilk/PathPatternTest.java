package net.benelog.spidersilk;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;


class PathPatternTest {

    @Test
    void matchesRootPath() {
        PathPattern pattern = new PathPattern("/");
        assertThat(pattern.match(PathPattern.split("/"))).isEqualTo(Map.of());
    }

    @Test
    void matchesLiteralPath() {
        PathPattern pattern = new PathPattern("/stats");
        assertThat(pattern.match(PathPattern.split("/stats"))).isEqualTo(Map.of());
        assertThat(pattern.match(PathPattern.split("/decks"))).isNull();
    }

    @Test
    void extractsPathVariables() {
        PathPattern pattern = new PathPattern("/decks/{deckId}/cards/{cardId}/edit");
        Map<String, String> params = pattern.match(PathPattern.split("/decks/3/cards/17/edit"));
        assertThat(params.get("deckId")).isEqualTo("3");
        assertThat(params.get("cardId")).isEqualTo("17");
    }

    @Test
    void rejectsDifferentSegmentCount() {
        PathPattern pattern = new PathPattern("/decks/{deckId}");
        assertThat(pattern.match(PathPattern.split("/decks"))).isNull();
        assertThat(pattern.match(PathPattern.split("/decks/1/cards"))).isNull();
    }

    @Test
    void ignoresTrailingSlash() {
        PathPattern pattern = new PathPattern("/decks/{deckId}");
        assertThat(pattern.match(PathPattern.split("/decks/5/"))).isEqualTo(Map.of("deckId", "5"));
    }

    @Test
    void bindsANamedTailWithItsSlashes() {
        PathPattern pattern = new PathPattern("/files/{path*}");
        assertThat(pattern.match(PathPattern.split("/files/a.txt")))
                .isEqualTo(Map.of("path", "a.txt"));
        assertThat(pattern.match(PathPattern.split("/files/docs/2026/a.txt")))
                .isEqualTo(Map.of("path", "docs/2026/a.txt"));
    }

    /** The same set of paths a bare "*" matches, the empty tail included. */
    @Test
    void bindsAnEmptyTailToAnEmptyString() {
        PathPattern pattern = new PathPattern("/files/{path*}");
        assertThat(pattern.match(PathPattern.split("/files"))).isEqualTo(Map.of("path", ""));
        assertThat(pattern.match(PathPattern.split("/files/"))).isEqualTo(Map.of("path", ""));
        assertThat(pattern.match(PathPattern.split("/other"))).isNull();
    }

    @Test
    void bindsANamedTailAlongsideTheVariablesBeforeIt() {
        PathPattern pattern = new PathPattern("/decks/{deckId}/files/{path*}");
        assertThat(pattern.match(PathPattern.split("/decks/3/files/a/b.txt")))
                .isEqualTo(Map.of("deckId", "3", "path", "a/b.txt"));
    }

    @Test
    void rejectsANamedTailBeforeTheLastSegment() {
        assertThatThrownBy(() -> new PathPattern("/files/{path*}/edit"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("{path*}");
    }

    /**
     * A variable needs a name. "{*}" and "{}" became single-segment variables
     * named "*" and "", so "/star/{*}" took "/star/a" and answered 404 for "/star/a/b".
     */
    @Test
    void rejectsAVariableWithNoName() {
        for (String pattern : List.of("/star/{*}", "/star/{}", "/{}/edit", "/{*}/edit")) {
            assertThatThrownBy(() -> new PathPattern(pattern))
                    .as(pattern)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining(pattern)
                    .hasMessageContaining("needs a name");
        }
    }

    /** A second {id} would overwrite the first, so the pattern never compiles. */
    @Test
    void rejectsADuplicateVariableName() {
        assertThatThrownBy(() -> new PathPattern("/tenants/{id}/items/{id}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("/tenants/{id}/items/{id}")
                .hasMessageContaining("repeats {id}");
    }

    @Test
    void rejectsANamedTailThatRepeatsAVariableName() {
        assertThatThrownBy(() -> new PathPattern("/{id}/{id*}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("/{id}/{id*}")
                .hasMessageContaining("repeats {id}");
    }

    @Test
    void distinctVariableNamesBindEachValue() {
        assertThat(new PathPattern("/tenants/{tenantId}/items/{itemId}")
                .match(PathPattern.split("/tenants/7/items/99")))
                .isEqualTo(Map.of("tenantId", "7", "itemId", "99"));
        assertThat(new PathPattern("/{id}/{rest*}").match(PathPattern.split("/7/a/b")))
                .isEqualTo(Map.of("id", "7", "rest", "a/b"));
    }

    /** A named tail matches what "*" matches, so the router sees one shape. */
    @Test
    void aNamedTailCanonicalizesToAWildcard() {
        assertThat(new PathPattern("/files/{path*}").canonicalForm()).isEqualTo("/files/*");
        assertThat(new PathPattern("/{path*}").canonicalForm()).isEqualTo("/*");
    }

    /** The index reads the first segment, and a tail is the last one. */
    @Test
    void aNamedTailLeavesTheFirstSegmentIndexable() {
        assertThat(new PathPattern("/files/{path*}").literalFirstSegment()).isEqualTo("files");
        assertThat(new PathPattern("/{path*}").literalFirstSegment()).isNull();
    }

    /**
     * A star inside a segment was a literal no request spells, so a filter on
     * "/admin*" or "/admin/*.json" registered and guarded nothing.
     */
    @Test
    void rejectsAStarInsideASegment() {
        for (String pattern : List.of("/admin*", "/admin/*.json", "/files/a*b", "/*x/edit")) {
            assertThatThrownBy(() -> new PathPattern(pattern))
                    .as(pattern)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("\"" + pattern + "\"")
                    .hasMessageContaining("A * is a segment of its own");
        }
    }

    /** The Ant-style spelling is refused with the one that does what it meant. */
    @Test
    void rejectsADoubleStarAndNamesTheSingleStarThatCoversThePrefix() {
        assertThatThrownBy(() -> new PathPattern("/admin/**"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("\"**\" is not a path pattern: \"/admin/**\"."
                        + " A final * already matches the rest of the path: write \"/admin/*\","
                        + " which covers /admin and everything under it.");
        assertThatThrownBy(() -> new PathPattern("/**"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("write \"/*\", which covers / and everything under it");
        assertThatThrownBy(() -> new PathPattern("/api/**/edit"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("write \"/api/*\"");
    }

    /** "{id" was a literal segment, so "/y/{id" answered 404 for "/y/3". */
    @Test
    void rejectsABraceThatDoesNotEncloseAWholeSegment() {
        for (String pattern : List.of("/y/{id", "/y/id}", "/files/{name}.json", "/files/v{n}",
                "/files/{a}{b}", "/{{id}}", "/{a*b}", "/x/{**}", "/x/{a*}*")) {
            assertThatThrownBy(() -> new PathPattern(pattern))
                    .as(pattern)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("\"" + pattern + "\"")
                    .hasMessageContaining("A path variable is a whole segment");
        }
    }

    @Test
    void aNullPatternNamesTheArgument() {
        assertThatThrownBy(() -> new PathPattern(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("path");
    }

    /** A pattern without a tail has one length, so one probe: its literals, and "{}" for each variable. */
    @Test
    void aFixedPatternOffersOneProbe() {
        assertThat(new PathPattern("/decks/{deckId}/cards").probes(10))
                .containsExactly(new String[] {"decks", "{}", "cards"});
        assertThat(new PathPattern("/").probes(10)).containsExactly(new String[0]);
    }

    /** A tail matches every length from its own on, and the caller says how far to look. */
    @Test
    void aTailOffersAProbeForEachLengthUpToTheLongest() {
        assertThat(new PathPattern("/files/{path*}").probes(3)).containsExactly(
                new String[] {"files"},
                new String[] {"files", "{}"},
                new String[] {"files", "{}", "{}"});
        assertThat(new PathPattern("/a/b/c/*").probes(1)).containsExactly(new String[] {"a", "b", "c"});
    }

    @Test
    void treatsSegmentWithDotAsLiteral() {
        PathPattern pattern = new PathPattern("/decks/{deckId}/export.csv");
        assertThat(pattern.match(PathPattern.split("/decks/1/export.csv")))
                .isEqualTo(Map.of("deckId", "1"));
    }
}
