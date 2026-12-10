package net.benelog.spidersilk;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Test;

import net.benelog.silkjson.Json;
import net.benelog.spidersilk.test.TestRequest;
import net.benelog.spidersilk.test.WebTest;

/**
 * {@code req.errorStatus()}: the status a status page is filling, whatever set
 * it, so that one handler answers several statuses. The static methods named
 * "verbatim" are the blocks the manual prints under "One error shape for a JSON
 * API".
 */
class ErrorStatusTest {

    /** The manual's first block, verbatim: one JSON shape for every error status. */
    static void oneErrorShape(App app) {
        Handler problem = req -> WebResponse.json(Json.object()
                .put("status", req.errorStatus().code())
                .put("message", req.errorMessage()));
        for (HttpStatus status : HttpStatus.values()) {
            if (status.code() >= 400) {
                app.statusPage(status, problem);
            }
        }
    }

    /** The manual's second block, verbatim: JSON under /api and an HTML page everywhere else. */
    static void jsonUnderApiAndPagesElsewhere(App app) {
        Handler problem = req -> WebResponse.json(Json.object()
                .put("status", req.errorStatus().code())
                .put("message", req.errorMessage()));
        Handler errorPage = req -> req.path().startsWith("/api/")
                ? problem.handle(req)
                : WebResponse.template("error", Model.of("status", req.errorStatus().code(), "message", req.errorMessage()));
        for (HttpStatus status : HttpStatus.values()) {
            if (status.code() >= 400) {
                app.statusPage(status, errorPage);
            }
        }
    }

    static final class NoSuchDeckException extends RuntimeException {

        NoSuchDeckException(String message) {
            super(message);
        }
    }

    /** The manual's third block, verbatim: an application's exception mapped to a status, in the same shape. */
    static void mapAnException(App app) {
        app.exception(NoSuchDeckException.class, (req, e) -> {
            throw new HttpException(HttpStatus.NOT_FOUND, e.getMessage());
        });
    }

    @Test
    void anExceptionMappedToAStatusTakesTheSameShape() {
        App app = new App().get("/api/decks/{id}", req -> {
            throw new NoSuchDeckException("No deck " + req.pathParam("id"));
        });
        oneErrorShape(app);
        mapAnException(app);

        WebTest.test(app, client ->
                assertJson(client.get("/api/decks/7"), 404, "{\"status\":404,\"message\":\"No deck 7\"}"));
    }

    /** Routes that end on an error each way a status page can be reached. */
    private static App errors() {
        return new App()
                .get("/api/decks/{id}", req -> WebResponse.text("deck " + req.pathParamLong("id")))
                .get("/api/search", req -> WebResponse.text(req.param("q")))
                .get("/api/locked", req -> {
                    throw new HttpException(HttpStatus.CONFLICT, "Deck 7 is locked");
                })
                .get("/api/boom", req -> {
                    throw new IllegalStateException("a bug");
                })
                .get("/api/secret", req -> WebResponse.empty(HttpStatus.FORBIDDEN))
                .get("/decks/{id}", req -> WebResponse.text("deck " + req.pathParamLong("id")));
    }

    @Test
    void oneHandlerAnswersEveryErrorInOneJsonShape() {
        App app = errors();
        oneErrorShape(app);

        WebTest.test(app, client -> {
            assertJson(client.get("/api/nope"), 404, "{\"status\":404,\"message\":\"Not Found: /api/nope\"}");
            assertJson(client.post("/api/search"), 405,
                    "{\"status\":405,\"message\":\"Method Not Allowed: POST /api/search\"}");
            assertJson(client.get("/api/search"), 400,
                    "{\"status\":400,\"message\":\"Missing required parameter: q\"}");
            assertJson(client.get("/api/decks/seven"), 400, null);
            assertJson(client.get("/api/locked"), 409, "{\"status\":409,\"message\":\"Deck 7 is locked\"}");
            assertJson(client.get("/api/boom"), 500, "{\"status\":500,\"message\":\"Internal Server Error\"}");
            assertJson(client.get("/api/secret"), 403, "{\"status\":403,\"message\":null}");
        });
    }

    /** A 405 answered by the status page keeps the Allow header the router worked out. */
    @Test
    void theStatusPageOfA405KeepsTheAllowHeader() {
        App app = errors();
        oneErrorShape(app);

        WebTest.test(app, client -> {
            HttpResponse<String> response = client.delete("/api/search");

            assertThat(response.statusCode()).isEqualTo(405);
            assertThat(response.headers().firstValue("Allow")).hasValue("GET, HEAD, OPTIONS");
            assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
                    type -> assertThat(type).startsWith("application/json"));
        });
    }

    /** Branching on the path gives JSON to the API and a rendered page to everything else. */
    @Test
    void htmlPagesAndJsonUnderApiShareOneApplication() {
        App app = errors();
        jsonUnderApiAndPagesElsewhere(app);

        WebTest.test(app, client -> {
            assertJson(client.get("/api/nope"), 404, "{\"status\":404,\"message\":\"Not Found: /api/nope\"}");

            HttpResponse<String> page = client.get("/nope");
            assertThat(page.statusCode()).isEqualTo(404);
            assertThat(page.headers().firstValue("Content-Type")).hasValueSatisfying(
                    type -> assertThat(type).startsWith("text/html"));
            assertThat(page.body()).contains("<h1>404</h1>").contains("<p>Not Found: /nope</p>");
        });
    }

    /** The status is reported in each case a status page runs for, and the message beside it. */
    @Test
    void theStatusIsReportedWhateverSetIt() {
        List<String> seen = new CopyOnWriteArrayList<>();
        App app = errors()
                .beforeRequest("/guarded", req -> WebResponse.empty(HttpStatus.UNAUTHORIZED))
                .exception(IllegalArgumentException.class, (req, e) -> {
                    throw new HttpException(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage());
                })
                .get("/api/invalid", req -> {
                    throw new IllegalArgumentException("Name is empty");
                });
        for (HttpStatus status : List.of(HttpStatus.BAD_REQUEST, HttpStatus.UNAUTHORIZED, HttpStatus.FORBIDDEN,
                HttpStatus.NOT_FOUND, HttpStatus.METHOD_NOT_ALLOWED, HttpStatus.CONFLICT,
                HttpStatus.UNPROCESSABLE_CONTENT, HttpStatus.INTERNAL_SERVER_ERROR)) {
            app.statusPage(status, req -> {
                seen.add(req.errorStatus() + " " + req.errorMessage());
                return WebResponse.text("page");
            });
        }

        WebTest.test(app, client -> {
            client.get("/nope"); // the router's 404
            client.post("/api/search"); // the router's 405
            client.get("/api/search"); // the framework's own HttpException
            client.get("/api/locked"); // a handler's HttpException
            client.get("/api/invalid"); // an exception handler's HttpException
            client.get("/api/boom"); // the framework's 500
            client.get("/api/secret"); // a handler's bare status
            client.get("/guarded"); // a filter's bare status, before routing
        });

        assertThat(seen).containsExactly(
                "NOT_FOUND Not Found: /nope",
                "METHOD_NOT_ALLOWED Method Not Allowed: POST /api/search",
                "BAD_REQUEST Missing required parameter: q",
                "CONFLICT Deck 7 is locked",
                "UNPROCESSABLE_CONTENT Name is empty",
                "INTERNAL_SERVER_ERROR Internal Server Error",
                "FORBIDDEN null",
                "UNAUTHORIZED null");
    }

    /** A status page answering a response filter's failure reports the 500 it fills. */
    @Test
    void theStatusIsReportedForAResponseFiltersFailure() {
        List<HttpStatus> seen = new CopyOnWriteArrayList<>();
        App app = new App()
                .get("/ok", req -> WebResponse.text("ok"))
                .responseFilter((req, res) -> {
                    throw new IllegalStateException("filter bug");
                })
                .statusPage(HttpStatus.INTERNAL_SERVER_ERROR, req -> {
                    seen.add(req.errorStatus());
                    return WebResponse.text("broken");
                });

        WebTest.test(app, client -> assertThat(client.get("/ok").body()).isEqualTo("broken"));

        assertThat(seen).containsExactly(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    /**
     * Outside a status page there is no status being filled: not in a handler,
     * a filter, or the request logger, even on a request a status page answered.
     */
    @Test
    void theStatusIsNullOutsideAStatusPage() {
        List<String> seen = new CopyOnWriteArrayList<>();
        App app = new App()
                .beforeRequest(req -> {
                    seen.add("request:" + req.errorStatus());
                    return null;
                })
                .get("/secret", req -> {
                    seen.add("handler:" + req.errorStatus());
                    return WebResponse.empty(HttpStatus.FORBIDDEN);
                })
                .statusPage(HttpStatus.FORBIDDEN, req -> {
                    seen.add("page:" + req.errorStatus());
                    return WebResponse.text("no");
                })
                .responseFilter((req, res) -> {
                    seen.add("response:" + req.errorStatus());
                    return res;
                })
                .requestLogger((req, completion) -> seen.add("log:" + req.errorStatus()));

        WebTest.test(app, client -> assertThat(client.get("/secret").body()).isEqualTo("no"));

        assertThat(seen).containsExactly("request:null", "handler:null", "page:FORBIDDEN",
                "response:null", "log:null");
        assertThat(TestRequest.get("/secret").build().errorStatus()).isNull();
    }

    /**
     * {@code req.accepts(...)} inside a status page answers 406 to a caller that
     * takes none of the offered types, and a status page that throws answers a
     * plain-text 500. A page that negotiates offers a type every caller takes.
     */
    @Test
    void aStatusPageThatCannotNegotiateAnswersAPlain500() {
        App app = new App().statusPage(HttpStatus.NOT_FOUND, req -> switch (req.accepts("application/json")) {
            default -> WebResponse.json(Json.object().put("status", req.errorStatus().code()));
        });

        WebTest.test(app, client -> {
            HttpResponse<String> json = client.send(request -> request
                    .uri(URI.create(client.url("/nope"))).header("Accept", "application/json"));
            assertThat(json.statusCode()).isEqualTo(404);
            assertThat(json.body()).isEqualTo("{\"status\":404}");

            HttpResponse<String> image = client.send(request -> request
                    .uri(URI.create(client.url("/nope"))).header("Accept", "image/png"));
            assertThat(image.statusCode()).isEqualTo(500);
            assertThat(image.body()).isEqualTo("Internal Server Error");
        });
    }

    /** What the manual names for a status page that negotiates: acceptedTypes() reads any Accept, a malformed one included. */
    @Test
    void acceptedTypesInAStatusPageAnswersForEveryCaller() {
        App app = new App().statusPage(HttpStatus.NOT_FOUND, req -> req.acceptedTypes().contains("text/html")
                ? WebResponse.html("<h1>" + req.errorStatus().code() + "</h1>")
                : WebResponse.json(Json.object().put("status", req.errorStatus().code())));

        WebTest.test(app, client -> {
            for (String accept : List.of("image/png", "text/html;q=x, ,;;", "*/*;q=0", "text/html")) {
                HttpResponse<String> response = client.send(request -> request
                        .uri(URI.create(client.url("/nope"))).header("Accept", accept));
                assertThat(response.statusCode()).as(accept).isEqualTo(404);
            }
        });
    }

    /**
     * A body that fails while it is written is past the status pages: the 500
     * that replaces it is the framework's plain text, whatever shape the
     * application gave its errors.
     */
    @Test
    void aBodyThatFailsWhileItIsWrittenAnswersAPlain500() {
        App app = new App().get("/api/export", req -> WebResponse.stream("application/json", out -> {
            throw new IllegalStateException("export broke");
        }));
        oneErrorShape(app);

        WebTest.test(app, client -> {
            HttpResponse<String> response = client.get("/api/export");

            assertThat(response.statusCode()).isEqualTo(500);
            assertThat(response.body()).isEqualTo("Internal Server Error");
        });
    }

    private static void assertJson(HttpResponse<String> response, int status, String body) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
                type -> assertThat(type).startsWith("application/json"));
        if (body != null) {
            assertThat(response.body()).isEqualTo(body);
        } else {
            assertThat(response.body()).startsWith("{\"status\":" + status + ",\"message\":\"");
        }
    }
}
