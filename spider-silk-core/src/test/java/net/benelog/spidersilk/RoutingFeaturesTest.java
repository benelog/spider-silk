package net.benelog.spidersilk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;

import net.benelog.spidersilk.test.WebTest;

/** Path-scoped filters, route groups, and status-code error handlers, end to end. */
class RoutingFeaturesTest {

    @Test
    void pathScopedFilterRunsOnlyOnMatchingPaths() {
        List<String> visited = new ArrayList<>();
        App app = new App()
                .beforeRoute("/admin/*", req -> {
                    visited.add("filter:" + req.path());
                    return null;
                })
                .get("/admin", req -> WebResponse.text("admin"))
                .get("/admin/users", req -> WebResponse.text("users"))
                .get("/public", req -> WebResponse.text("public"));

        WebTest.test(app, client -> {
            client.get("/admin");
            client.get("/admin/users");
            client.get("/public");
        });

        assertThat(visited).isEqualTo(List.of("filter:/admin", "filter:/admin/users"));
    }

    /** A guard that answered the request must stop the handler from also answering it. */
    @Test
    void aFilterThatAnswersEndsTheRequest() {
        App app = new App()
                .beforeRoute("/admin/*", req -> WebResponse.text("Unauthorized").status(HttpStatus.UNAUTHORIZED))
                .get("/admin/users", req -> WebResponse.text("secret"));

        WebTest.test(app, client -> {
            var response = client.get("/admin/users");
            assertThat(response.statusCode()).isEqualTo(401);
            assertThat(response.body()).isEqualTo("Unauthorized");
        });
    }

    @Test
    void aRedirectingFilterAlsoEndsTheRequest() {
        App app = new App()
                .beforeRoute("/admin/*", req -> WebResponse.redirect("/login"))
                .get("/admin/users", req -> WebResponse.text("secret"));

        WebTest.test(app, client -> {
            var response = client.get("/admin/users");
            assertThat(response.statusCode()).isEqualTo(302);
            assertThat(response.body()).isEmpty();
        });
    }

    /** Rejecting without a body of its own: throw, and let the error handler render it. */
    @Test
    void aFilterCanRejectByThrowingHttpException() {
        App app = new App()
                .statusPage(HttpStatus.UNAUTHORIZED, req -> WebResponse.text("login required"))
                .beforeRoute("/admin/*", req -> {
                    throw new HttpException(HttpStatus.UNAUTHORIZED, "no session");
                })
                .get("/admin/users", req -> WebResponse.text("secret"));

        WebTest.test(app, client -> {
            var response = client.get("/admin/users");
            assertThat(response.statusCode()).isEqualTo(401);
            assertThat(response.body()).isEqualTo("login required");
        });
    }

    /** A before-filter continues with null; an after-filter keeps the response by returning it. */
    @Test
    void globalFiltersStillRunOnEveryRoute() {
        List<String> visited = new ArrayList<>();
        App app = new App()
                .beforeRoute(req -> {
                    visited.add("before");
                    return null;
                })
                .afterRoute((req, res) -> {
                    visited.add("after");
                    return res;
                })
                .get("/", req -> WebResponse.text("ok"));

        WebTest.test(app, client -> assertThat(client.get("/").body()).isEqualTo("ok"));

        assertThat(visited).isEqualTo(List.of("before", "after"));
    }

    /** An after-filter answers with what it returns, which is how it rewrites a response. */
    @Test
    void anAfterFilterCanReplaceTheResponse() {
        App app = new App()
                .afterRoute((req, res) -> res.header("X-Served-By", "spider-silk"))
                .get("/", req -> WebResponse.text("ok"));

        WebTest.test(app, client -> {
            var response = client.get("/");
            assertThat(response.body()).isEqualTo("ok");
            assertThat(response.headers().firstValue("X-Served-By").orElseThrow())
                    .isEqualTo("spider-silk");
        });
    }

    @Test
    void routeGroupPrefixesEveryRegistration() {
        App app = new App().path("/api/decks", decks -> {
            decks.get("", req -> WebResponse.text("list"));
            decks.post("", req -> WebResponse.text("created"));
            decks.get("/{deckId}", req -> WebResponse.text("deck " + req.pathParam("deckId")));
        });

        WebTest.test(app, client -> {
            assertThat(client.get("/api/decks").body()).isEqualTo("list");
            assertThat(client.post("/api/decks").body()).isEqualTo("created");
            assertThat(client.get("/api/decks/7").body()).isEqualTo("deck 7");
        });
    }

    /** The duplicate is caught at registration, before a request could read the wrong {id}. */
    @Test
    void aRouteRepeatingAVariableNameFailsAtRegistration() {
        App app = new App();

        assertThatThrownBy(() -> app.get("/tenants/{id}/items/{id}", req -> WebResponse.text("")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("/tenants/{id}/items/{id}")
                .hasMessageContaining("repeats {id}");
        assertThatThrownBy(() -> app.get("/files/{id}/{id*}", req -> WebResponse.text("")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("repeats {id}");
    }

    /** The prefix and the route are checked as the one pattern they register. */
    @Test
    void aGroupPrefixRepeatingARouteVariableFailsAtRegistration() {
        assertThatThrownBy(() -> new App().path("/tenants/{id}",
                tenants -> tenants.get("/items/{id}", req -> WebResponse.text(""))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("/tenants/{id}/items/{id}");
        assertThatThrownBy(() -> new App().path("/tenants/{id}", tenants -> tenants.path("/items",
                items -> items.get("/{id*}", req -> WebResponse.text("")))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("/tenants/{id}/items/{id*}");
        assertThatThrownBy(() -> new App().path("/tenants/{id}",
                tenants -> tenants.beforeRoute("/items/{id}", req -> null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("repeats {id}");
    }

    /** Filters and CORS compile their paths the same way routes do. */
    @Test
    void everyPathPatternRejectsARepeatedVariableName() {
        assertThatThrownBy(() -> new App().beforeRoute("/{id}/{id}", req -> null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("repeats {id}");
        assertThatThrownBy(() -> new App().afterRoute("/{id}/{id*}", (req, res) -> res))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("repeats {id}");
        assertThatThrownBy(() -> Cors.anyOrigin().forPath("/{id}/{id}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("repeats {id}");
    }

    @Test
    void distinctVariablesInAGroupStillBindEachValue() {
        App app = new App().path("/tenants/{tenantId}",
                tenants -> tenants.get("/items/{itemId}",
                        req -> WebResponse.text(req.pathParam("tenantId") + "/" + req.pathParam("itemId"))));

        WebTest.test(app, client ->
                assertThat(client.get("/tenants/7/items/99").body()).isEqualTo("7/99"));
    }

    @Test
    void nestedGroupsAppendPrefixes() {
        App app = new App().path("/api", api -> api.path("/decks",
                decks -> decks.get("/{deckId}/cards", req -> WebResponse.text("cards"))));

        WebTest.test(app, client ->
                assertThat(client.get("/api/decks/3/cards").body()).isEqualTo("cards"));
    }

    @Test
    void aGroupFilterCoversThePrefixAndEverythingUnderIt() {
        List<String> visited = new ArrayList<>();
        App app = new App().path("/api", api -> {
            api.beforeRoute(req -> {
                visited.add(req.path());
                return null;
            });
            api.get("", req -> WebResponse.text("root"));
            api.get("/decks", req -> WebResponse.text("decks"));
        });
        app.get("/other", req -> WebResponse.text("other"));

        WebTest.test(app, client -> {
            client.get("/api");
            client.get("/api/decks");
            client.get("/other");
        });

        assertThat(visited).isEqualTo(List.of("/api", "/api/decks"));
    }

    @Test
    void errorHandlerRendersTheNotFoundBody() {
        App app = new App()
                .statusPage(HttpStatus.NOT_FOUND, req -> WebResponse.html("<h1>no such page: " + req.path() + "</h1>"))
                .get("/", req -> WebResponse.text("ok"));

        WebTest.test(app, client -> {
            var response = client.get("/missing");
            assertThat(response.statusCode()).isEqualTo(404);
            assertThat(response.body()).isEqualTo("<h1>no such page: /missing</h1>");
        });
    }

    @Test
    void errorHandlerAlsoCoversAStatusSetByAHandler() {
        App app = new App()
                .statusPage(HttpStatus.FORBIDDEN, req -> WebResponse.text("forbidden page"))
                .get("/secret", req -> WebResponse.empty(HttpStatus.FORBIDDEN));

        WebTest.test(app, client ->
                assertThat(client.get("/secret").body()).isEqualTo("forbidden page"));
    }

    @Test
    void errorHandlerCoversHttpExceptionAndSeesItsMessage() {
        App app = new App()
                .statusPage(HttpStatus.BAD_REQUEST, req -> WebResponse.text("bad request: " + req.errorMessage()))
                .get("/decks/{deckId}",
                        req -> WebResponse.text("deck " + req.pathParamLong("deckId")));

        WebTest.test(app, client -> {
            var response = client.get("/decks/abc");
            assertThat(response.statusCode()).isEqualTo(400);
            assertThat(response.body())
                    .startsWith("bad request: Path variable {deckId}");
        });
    }

    @Test
    void aHandlerThatAnsweredWithABodyIsLeftAlone() {
        App app = new App()
                .statusPage(HttpStatus.NOT_FOUND, req -> WebResponse.text("replaced"))
                .get("/gone", req -> WebResponse.text("my own 404").status(HttpStatus.NOT_FOUND));

        WebTest.test(app, client -> assertThat(client.get("/gone").body()).isEqualTo("my own 404"));
    }

    @Test
    void defaultBodiesSurviveWithoutErrorHandlers() {
        App app = new App().get("/", req -> WebResponse.text("ok"));

        WebTest.test(app, client -> {
            assertThat(client.get("/missing").body()).isEqualTo("Not Found: /missing");

            var notAllowed = client.post("/");
            assertThat(notAllowed.statusCode()).isEqualTo(405);
            assertThat(notAllowed.headers().firstValue("Allow").orElseThrow())
                    .isEqualTo("GET, HEAD, OPTIONS");
            assertThat(notAllowed.body()).isEqualTo("Method Not Allowed: POST /");
        });
    }

    /** The Allow header the framework worked out survives the error handler's body. */
    @Test
    void anErrorHandlerKeepsTheHeadersTheFrameworkAlreadySet() {
        App app = new App()
                .statusPage(HttpStatus.METHOD_NOT_ALLOWED, req -> WebResponse.text("no such method here"))
                .get("/", req -> WebResponse.text("ok"));

        WebTest.test(app, client -> {
            var response = client.post("/");
            assertThat(response.statusCode()).isEqualTo(405);
            assertThat(response.body()).isEqualTo("no such method here");
            assertThat(response.headers().firstValue("Allow").orElseThrow())
                    .isEqualTo("GET, HEAD, OPTIONS");
        });
    }

    @Test
    void errorHandlerCoversUncaughtExceptions() {
        App app = new App()
                .statusPage(HttpStatus.INTERNAL_SERVER_ERROR, req -> WebResponse.text("something broke"))
                .get("/boom", req -> {
                    throw new IllegalStateException("kaboom");
                });

        WebTest.test(app, client -> {
            var response = client.get("/boom");
            assertThat(response.statusCode()).isEqualTo(500);
            assertThat(response.body()).isEqualTo("something broke");
        });
    }

    @Test
    void wildcardIsOnlyAllowedAsTheLastSegment() {
        assertThatThrownBy(() -> new App().beforeRoute("/*/edit", req -> null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /**
     * Each of these registered as a literal no request spells, so a guard
     * written this way answered 200 where it meant 403.
     */
    @Test
    void aFilterPathTheRouterWouldReadAsALiteralFailsAtRegistration() {
        assertThatThrownBy(() -> new App().beforeRoute("/admin/**", req -> null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("write \"/admin/*\", which covers /admin and everything under it");
        assertThatThrownBy(() -> new App().beforeRequest("/admin*", req -> null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("\"/admin*\"");
        assertThatThrownBy(() -> new App().afterRoute("/admin/*.json", (req, res) -> res))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("\"/admin/*.json\"");
        assertThatThrownBy(() -> Cors.anyOrigin().forPath("/api/**"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("write \"/api/*\"");
        assertThatThrownBy(() -> new App().path("/admin", admin -> admin.beforeRoute("/**", req -> null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("write \"/admin/*\"");
        assertThatThrownBy(() -> new App().get("/y/{id", req -> WebResponse.text("")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("\"/y/{id\"");
    }

    /** The guard the Ant-style spelling meant still covers the prefix and what is under it. */
    @Test
    void theSingleStarGuardsWhatTheDoubleStarMeant() {
        App app = new App()
                .get("/admin/users", req -> WebResponse.text("OPEN"))
                .beforeRequest("/admin/*", req -> WebResponse.empty(HttpStatus.FORBIDDEN));

        WebTest.test(app, client -> {
            assertThat(client.get("/admin/users").statusCode()).isEqualTo(403);
            assertThat(client.get("/admin").statusCode()).isEqualTo(403);
        });
    }

    /**
     * "/items/new" after "/items/{id}" registered, and its requests went to the
     * variable, which answered 400 for "new".
     */
    @Test
    void aRouteAnEarlierRouteCoversFailsAtRegistration() {
        App app = new App().get("/items/{id}", req -> WebResponse.text("item " + req.pathParamLong("id")));

        assertThatThrownBy(() -> app.get("/items/new", req -> WebResponse.text("new form")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("GET /items/new could never run: GET /items/{id}");
        assertThatThrownBy(() -> app.path("/items", items -> items.get("/new", req -> WebResponse.text(""))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("GET /items/new could never run");
        assertThat(app.routes()).containsExactly(new Route("GET", "/items/{id}"));
    }

    @Test
    void theNarrowerRouteRegisteredFirstAnswersItsOwnPath() {
        App app = new App()
                .get("/items/new", req -> WebResponse.text("new form"))
                .get("/items/{id}", req -> WebResponse.text("item " + req.pathParamLong("id")));

        WebTest.test(app, client -> {
            assertThat(client.get("/items/new").body()).isEqualTo("new form");
            assertThat(client.get("/items/7").body()).isEqualTo("item 7");
        });
    }

    /** A HEAD route is asked before any GET route, so a GET route covering its path leaves it its HEADs. */
    @Test
    void aHeadRouteUnderAGetRouteThatCoversItStillAnswersHead() {
        App app = new App()
                .get("/items/{id}", req -> WebResponse.text("item " + req.pathParam("id")))
                .head("/items/new", req -> WebResponse.empty().header("X-Form", "new"));

        WebTest.test(app, client -> {
            assertThat(client.head("/items/new").headers().firstValue("X-Form")).contains("new");
            assertThat(client.head("/items/7").headers().firstValue("X-Form")).isEmpty();
            assertThat(client.get("/items/new").body()).isEqualTo("item new");
        });
    }

    /** A null handler registered, and the request it was meant for answered 500. */
    @Test
    void aNullHandlerFailsAtRegistrationOnEveryRouteMethod() {
        Handler none = null;
        List<Consumer<App>> appRegistrations = List.of(
                app -> app.get("/n", none), app -> app.get("/n", "d", none),
                app -> app.post("/n", none), app -> app.post("/n", "d", none),
                app -> app.put("/n", none), app -> app.put("/n", "d", none),
                app -> app.patch("/n", none), app -> app.patch("/n", "d", none),
                app -> app.delete("/n", none), app -> app.delete("/n", "d", none),
                app -> app.head("/n", none), app -> app.head("/n", "d", none),
                app -> app.options("/n", none), app -> app.options("/n", "d", none));
        List<Consumer<RouteGroup>> groupRegistrations = List.of(
                group -> group.get("/n", none), group -> group.get("/n", "d", none),
                group -> group.post("/n", none), group -> group.post("/n", "d", none),
                group -> group.put("/n", none), group -> group.put("/n", "d", none),
                group -> group.patch("/n", none), group -> group.patch("/n", "d", none),
                group -> group.delete("/n", none), group -> group.delete("/n", "d", none),
                group -> group.head("/n", none), group -> group.head("/n", "d", none),
                group -> group.options("/n", none), group -> group.options("/n", "d", none));

        for (var registration : appRegistrations) {
            App app = new App();
            assertThatThrownBy(() -> registration.accept(app))
                    .isInstanceOf(NullPointerException.class)
                    .hasMessage("handler");
            assertThat(app.routes()).isEmpty();
        }
        for (var registration : groupRegistrations) {
            App app = new App();
            assertThatThrownBy(() -> app.path("/g", registration))
                    .isInstanceOf(NullPointerException.class)
                    .hasMessage("handler");
            assertThat(app.routes()).isEmpty();
        }
    }

    /** A named tail hands the handler what a bare "*" only matched. */
    @Test
    void aNamedTailReachesTheHandlerAsAPathVariable() {
        App app = new App()
                .get("/files/{path*}", req -> WebResponse.text("[" + req.pathParam("path") + "]"));

        WebTest.test(app, client -> {
            assertThat(client.get("/files/docs/2026/report.pdf").body())
                    .isEqualTo("[docs/2026/report.pdf]");
            assertThat(client.get("/files/report.pdf").body()).isEqualTo("[report.pdf]");
            assertThat(client.get("/files").body()).isEqualTo("[]");
            assertThat(client.get("/elsewhere/report.pdf").statusCode()).isEqualTo(404);
        });
    }

    /** A tail is one variable in the route's path template, reported as written. */
    @Test
    void aNamedTailIsReportedByRoutesAsItWasWritten() {
        App app = new App().get("/files/{path*}", "Anything under /files",
                req -> WebResponse.text("file"));

        assertThat(app.routes()).containsExactly(
                new Route("GET", "/files/{path*}", "Anything under /files"));
    }
}
