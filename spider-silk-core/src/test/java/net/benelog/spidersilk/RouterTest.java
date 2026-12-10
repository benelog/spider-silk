package net.benelog.spidersilk;

import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RouterTest {

    private final Handler noop = req -> null;

    /** The router is asked in segments, which the servlet splits once per request. */
    private static String[] path(String path) {
        return PathPattern.split(path);
    }

    @Test
    void findsHandlerByMethodAndPath() {
        Router router = new Router();
        router.add("GET", "/decks/{deckId}", noop);
        router.add("POST", "/decks", noop);

        Router.Match match = router.find("GET", path("/decks/7"));
        assertThat(match).isNotNull();
        assertThat(match.pathParams().get("deckId")).isEqualTo("7");

        assertThat(router.find("GET", path("/decks"))).isNull();
        assertThat(router.find("POST", path("/decks"))).isNotNull();
    }

    @Test
    void firstMatchingRouteInRegistrationOrderWins() {
        Router router = new Router();
        Handler first = req -> null;
        router.add("GET", "/study/today", first);
        router.add("GET", "/study/{mode}", noop);

        assertThat(router.find("GET", path("/study/today")).handler()).isEqualTo(first);
    }

    @Test
    void reportsAllowedMethodsWhenOnlyOtherMethodsMatch() {
        Router router = new Router();
        router.add("POST", "/decks", noop);
        router.add("PUT", "/decks", noop);

        assertThat(router.find("GET", path("/decks"))).isNull();
        assertThat(router.allowedMethods(path("/decks"))).isEqualTo(Set.of("POST", "PUT"));
        assertThat(router.allowedMethods(path("/nowhere"))).isEqualTo(Set.of());
    }

    /** The index groups by first segment; a variable pattern still has to be considered. */
    @Test
    void aVariableFirstSegmentIsWeighedAgainstLiteralOnes() {
        Router router = new Router();
        Handler byId = req -> null;
        router.add("GET", "/decks", noop);
        router.add("GET", "/{page}", byId);

        assertThat(router.find("GET", path("/about")).handler()).isEqualTo(byId);
        assertThat(router.find("GET", path("/decks"))).isNotNull();
    }

    /** Registration order decides even when the two patterns land in different buckets. */
    @Test
    void aVariablePatternRegisteredFirstStillWins() {
        Router router = new Router();
        Handler first = req -> null;
        router.add("GET", "/{page}/edit", first);
        router.add("GET", "/decks/{action}", noop);

        assertThat(router.find("GET", path("/decks/edit")).handler()).isEqualTo(first);
        assertThat(router.find("GET", path("/decks/new")).handler()).isEqualTo(noop);
    }

    /** "/decks" after "/{page}" could never run, which the other bucket does not hide. */
    @Test
    void aLiteralAfterAVariableThatCoversItIsRefusedAcrossBuckets() {
        Router router = new Router();
        router.add("GET", "/{page}", noop);

        assertThatThrownBy(() -> router.add("GET", "/decks", noop))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("GET /decks could never run: GET /{page}, registered before it,"
                        + " matches every request it does. Register the narrower route first.");
    }

    /** "/items/new" after "/items/{id}" registered, and every request for it went to the variable. */
    @Test
    void aRouteAnEarlierVariableCoversIsRefused() {
        Router router = new Router();
        router.add("GET", "/items/{id}", noop);

        assertThatThrownBy(() -> router.add("GET", "/items/new", noop))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("GET /items/new could never run: GET /items/{id}, registered before it,"
                        + " matches every request it does. Register the narrower route first.");
        assertThatThrownBy(() -> router.add("GET", "/items/{other}", noop))
                .as("the same shape keeps its own message")
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("GET /items/{other} is already registered as /items/{id},"
                        + " which matches the same requests");
        router.add("GET", "/{section}/{id}", noop);
        assertThat(router.routes()).hasSize(2);
    }

    @Test
    void aLiteralBeforeAVariableStillRegistersAndWins() {
        Router router = new Router();
        Handler today = req -> null;
        router.add("GET", "/study/today", today);
        router.add("GET", "/study/{mode}", noop);
        router.add("GET", "/{section}/today", noop);

        assertThat(router.find("GET", path("/study/today")).handler()).isEqualTo(today);
        assertThat(router.find("GET", path("/study/review")).handler()).isEqualTo(noop);
    }

    /** A final "*" or tail covers its prefix, the empty remainder included, and everything under it. */
    @Test
    void aRouteUnderAnEarlierWildcardOrTailIsRefused() {
        Router router = new Router();
        router.add("GET", "/admin/*", noop);
        router.add("GET", "/files/{path*}", noop);

        for (String covered : new String[] {"/admin", "/admin/", "/admin/users", "/admin/{id}/edit",
                "/admin/{rest*}", "/files", "/files/a.txt", "/files/{dir}/{name}", "/files/docs/*"}) {
            assertThatThrownBy(() -> router.add("GET", covered, noop))
                    .as(covered)
                    .isInstanceOf(IllegalStateException.class);
        }
        assertThat(router.routes()).hasSize(2);
    }

    /** A tail matches the empty remainder and every depth, so no fixed-length route covers it. */
    @Test
    void aTailAfterRoutesThatLeaveSomeOfItOpenRegisters() {
        Router router = new Router();
        router.add("GET", "/files/{name}", noop);
        router.add("GET", "/files/{dir}/{name}", noop);
        router.add("GET", "/files/{path*}", noop);
        router.add("GET", "/docs/{id}/*", noop);
        router.add("GET", "/docs/{rest*}", noop);

        assertThat(router.find("GET", path("/files")).route().path()).isEqualTo("/files/{path*}");
        assertThat(router.find("GET", path("/files/a/b/c")).route().path()).isEqualTo("/files/{path*}");
        assertThat(router.find("GET", path("/docs")).route().path()).isEqualTo("/docs/{rest*}");
    }

    /** No one route covers the tail, and the two between them do: both are named. */
    @Test
    void aTailTwoEarlierRoutesCoverBetweenThemIsRefused() {
        Router router = new Router();
        router.add("GET", "/files", noop);
        router.add("GET", "/files/{name}/*", noop);

        assertThatThrownBy(() -> router.add("GET", "/files/{path*}", noop))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("GET /files/{path*} could never run: GET /files and GET /files/{name}/*,"
                        + " registered before it, match every request it does between them."
                        + " Register the narrower route first.");
    }

    @Test
    void theRootIsCoveredByAWildcardAndCoversNothingElse() {
        Router router = new Router();
        router.add("GET", "/", noop);
        router.add("GET", "/*", noop);

        Router wildcardFirst = new Router();
        wildcardFirst.add("GET", "/{path*}", noop);
        assertThatThrownBy(() -> wildcardFirst.add("GET", "/", noop))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("GET / could never run: GET /{path*}");
    }

    /** Each method is its own table, so a route of one never covers a route of another. */
    @Test
    void aRouteOfAnotherMethodCoversNothing() {
        Router router = new Router();
        router.add("GET", "/items/{id}", noop);
        router.add("POST", "/items/new", noop);
        router.add("DELETE", "/*", noop);
        router.add("PUT", "/items/new", noop);

        assertThat(router.routes()).hasSize(4);
    }

    /**
     * The servlet asks HEAD routes before it falls back to GET, so a HEAD route
     * answers whatever GET route came first, and only an earlier HEAD route can
     * leave it nothing.
     */
    @Test
    void aHeadRouteIsWeighedAgainstEarlierHeadRoutesOnly() {
        Router router = new Router();
        router.add("GET", "/items/{id}", noop);
        router.add("HEAD", "/items/new", noop);
        router.add("HEAD", "/reports/{id}", noop);
        router.add("GET", "/reports/today", noop);

        assertThatThrownBy(() -> router.add("HEAD", "/reports/latest", noop))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("HEAD /reports/latest could never run: HEAD /reports/{id}");
    }

    /** The copy a deployment serves registers the same routes again, and the check passes them again. */
    @Test
    void aCopyKeepsEveryRouteTheCheckLetThrough() {
        Router router = new Router();
        router.add("GET", "/study/today", noop);
        router.add("GET", "/study/{mode}", noop);
        router.add("GET", "/files/{name}", noop);
        router.add("GET", "/files/{path*}", noop);

        assertThat(router.copy().routes()).isEqualTo(router.routes());
    }

    @Test
    void aNullHandlerIsRefusedAtRegistration() {
        Router router = new Router();

        assertThatThrownBy(() -> router.add("GET", "/decks", null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("handler");
        assertThat(router.routes()).isEmpty();
    }

    @Test
    void theRootIsItsOwnBucket() {
        Router router = new Router();
        Handler root = req -> null;
        router.add("GET", "/", root);
        router.add("GET", "/decks", noop);

        assertThat(router.find("GET", path("/")).handler()).isEqualTo(root);
        assertThat(router.find("GET", path("/nowhere"))).isNull();
    }

    /** A pattern that matches the rest of the path can start anywhere. */
    @Test
    void aWildcardPatternMatchesAnyFirstSegment() {
        Router router = new Router();
        Handler everything = req -> null;
        router.add("GET", "/*", everything);

        assertThat(router.find("GET", path("/")).handler()).isEqualTo(everything);
        assertThat(router.find("GET", path("/anything/at/all")).handler()).isEqualTo(everything);
    }

    /** The index reads the first segment, which a tail at the end does not touch. */
    @Test
    void aNamedTailIsIndexedByItsFirstSegment() {
        Router router = new Router();
        Handler files = req -> null;
        router.add("GET", "/files/{path*}", files);
        router.add("GET", "/decks", noop);

        Router.Match match = router.find("GET", path("/files/docs/a.txt"));
        assertThat(match.handler()).isEqualTo(files);
        assertThat(match.pathParams().get("path")).isEqualTo("docs/a.txt");

        assertThat(router.find("GET", path("/files")).pathParams().get("path")).isEmpty();
        assertThat(router.find("GET", path("/elsewhere/a.txt"))).isNull();
    }

    /** A tail as the whole pattern can start anywhere, the way a bare "*" does. */
    @Test
    void aNamedTailAtTheRootMatchesAnyFirstSegment() {
        Router router = new Router();
        Handler everything = req -> null;
        router.add("GET", "/{path*}", everything);

        assertThat(router.find("GET", path("/")).pathParams().get("path")).isEmpty();
        assertThat(router.find("GET", path("/anything/at/all")).pathParams().get("path"))
                .isEqualTo("anything/at/all");
    }

    /** A literal route registered first still wins over a tail that also covers it. */
    @Test
    void registrationOrderStillDecidesAgainstANamedTail() {
        Router router = new Router();
        Handler index = req -> null;
        router.add("GET", "/files/index.html", index);
        router.add("GET", "/files/{path*}", noop);

        assertThat(router.find("GET", path("/files/index.html")).handler()).isEqualTo(index);
    }

    /** Both spellings match the same requests, so the second could never run. */
    @Test
    void aNamedTailDuplicatesABareWildcardOverTheSamePrefix() {
        Router router = new Router();
        router.add("GET", "/files/*", noop);

        assertThatThrownBy(() -> router.add("GET", "/files/{path*}", noop))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("GET /files/{path*} is already registered as /files/*,"
                        + " which matches the same requests");
    }

    @Test
    void allowedMethodsSeesVariablePatternsToo() {
        Router router = new Router();
        router.add("POST", "/decks", noop);
        router.add("DELETE", "/{page}", noop);

        assertThat(router.allowedMethods(path("/decks"))).isEqualTo(Set.of("POST", "DELETE"));
    }

    /** A second route matching the same requests could never run, so it fails right away. */
    @Test
    void rejectsASecondRouteMatchingTheSameRequests() {
        Router router = new Router();
        router.add("GET", "/decks", noop);

        assertThatThrownBy(() -> router.add("GET", "/decks", noop))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("GET /decks is already registered");
    }

    /** The same shape spelled differently — renamed variable, stray slashes — is still dead. */
    @Test
    void aRenamedVariableOrAStraySlashIsStillADuplicate() {
        Router router = new Router();
        router.add("GET", "/decks/{deckId}", noop);

        assertThatThrownBy(() -> router.add("GET", "decks/{id}/", noop))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("GET decks/{id}/ is already registered as /decks/{deckId},"
                        + " which matches the same requests");
    }

    @Test
    void anotherMethodOrAMerelyOverlappingPatternIsNotADuplicate() {
        Router router = new Router();
        router.add("GET", "/decks", noop);
        router.add("POST", "/decks", noop);
        router.add("GET", "/decks/new", noop);
        router.add("GET", "/decks/{deckId}", noop);
        router.add("GET", "/{section}/new", noop);

        assertThat(router.routes()).hasSize(5);
    }
}
