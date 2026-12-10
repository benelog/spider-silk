package net.benelog.spidersilk;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Set;

import org.junit.jupiter.api.Test;

import net.benelog.silkjson.JsonReader;
import net.benelog.spidersilk.test.TestClient;
import net.benelog.spidersilk.test.WebTest;

/**
 * The cross-site request forgery filter the Sessions and Flash page prints,
 * run here as printed, and the {@code bodyJson} behaviour that page states.
 */
class CrossSiteRequestTest {

    private static final JsonReader<String> NAME = JsonReader.object(object -> object.getString("name"));

    /** The filter of sessions-and-flash.adoc#csrf, verbatim. */
    private static App refusingCrossSiteRequests(App app) {
        app.beforeRequest(req -> {
            if (Set.of("GET", "HEAD", "OPTIONS").contains(req.method())) {
                return null; // a safe method changes nothing
            }
            String site = req.header("Sec-Fetch-Site");
            String origin = req.header("Origin");
            boolean sameOrigin = site != null
                    ? site.equals("same-origin") || site.equals("none")
                    : origin == null || origin.equalsIgnoreCase(req.scheme() + "://" + req.host());
            if (!sameOrigin) {
                throw new HttpException(HttpStatus.FORBIDDEN, "Cross-site request refused");
            }
            return null;
        });
        return app;
    }

    private static App app() {
        return refusingCrossSiteRequests(new App()
                .get("/decks", req -> WebResponse.text("decks"))
                .post("/decks", req -> WebResponse.text("created").status(HttpStatus.CREATED))
                .delete("/decks", req -> WebResponse.text("deleted"))
                .post("/api/decks", req -> WebResponse.text(req.bodyJson(NAME)).status(HttpStatus.CREATED)));
    }

    /** A browser marks the request with Sec-Fetch-Site, and only its own origin, or the visitor, gets through. */
    @Test
    void aBrowserRequestFromAnotherOriginIsRefused() {
        WebTest.test(app(), client -> {
            assertThat(post(client, "/decks", "Sec-Fetch-Site", "cross-site").statusCode()).isEqualTo(403);
            assertThat(post(client, "/decks", "Sec-Fetch-Site", "same-site").statusCode())
                    .as("a sibling origin on the same site, which SameSite=Lax lets through")
                    .isEqualTo(403);
            assertThat(post(client, "/decks", "Sec-Fetch-Site", "same-origin").statusCode()).isEqualTo(201);
            assertThat(post(client, "/decks", "Sec-Fetch-Site", "none").statusCode())
                    .as("a request the visitor started")
                    .isEqualTo(201);
            assertThat(client.send(request -> request.uri(URI.create(client.url("/decks")))
                    .header("Sec-Fetch-Site", "cross-site")
                    .DELETE()).statusCode()).isEqualTo(403);
        });
    }

    /** Sec-Fetch-Site decides when it is there, even against an Origin that matches. */
    @Test
    void secFetchSiteDecidesWhenItIsSent() {
        WebTest.test(app(), client -> {
            String self = client.url("").replaceAll("/$", "");

            assertThat(client.send(request -> request.uri(URI.create(client.url("/decks")))
                    .header("Sec-Fetch-Site", "cross-site")
                    .header("Origin", self)
                    .POST(HttpRequest.BodyPublishers.noBody())).statusCode()).isEqualTo(403);
        });
    }

    /** A browser older than Sec-Fetch-Site is judged by its Origin, against the request's own scheme and host. */
    @Test
    void withoutSecFetchSiteTheOriginDecides() {
        WebTest.test(app(), client -> {
            String self = client.url("").replaceAll("/$", "");

            assertThat(post(client, "/decks", "Origin", self).statusCode()).isEqualTo(201);
            assertThat(post(client, "/decks", "Origin", "https://evil.example").statusCode()).isEqualTo(403);
            assertThat(post(client, "/decks", "Origin", "null").statusCode())
                    .as("an opaque origin, such as a sandboxed frame's")
                    .isEqualTo(403);
        });
    }

    /** What a non-browser client sends, neither header, is let through, and so is every safe method. */
    @Test
    void aClientThatIsNotABrowserAndASafeMethodGetThrough() {
        WebTest.test(app(), client -> {
            assertThat(client.post("/decks").statusCode()).isEqualTo(201);
            assertThat(client.send(request -> request.uri(URI.create(client.url("/decks")))
                    .header("Sec-Fetch-Site", "cross-site")).body()).isEqualTo("decks");
        });
    }

    /**
     * {@code bodyJson} reads a body whatever its Content-Type says, text/plain
     * and none at all included: the two a page on another site sends without a
     * CORS preflight. The filter refuses it when a browser marks it cross-site.
     */
    @Test
    void bodyJsonReadsAPlainTextBodyWhichTheFilterRefusesFromAnotherSite() {
        WebTest.test(app(), client -> {
            assertThat(client.send(request -> request.uri(URI.create(client.url("/api/decks")))
                    .header("Content-Type", "text/plain")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"Spanish\"}"))).body())
                    .isEqualTo("Spanish");
            assertThat(client.post("/api/decks", "{\"name\":\"Spanish\"}").body())
                    .as("a body with no Content-Type")
                    .isEqualTo("Spanish");
            assertThat(client.send(request -> request.uri(URI.create(client.url("/api/decks")))
                    .header("Content-Type", "text/plain")
                    .header("Sec-Fetch-Site", "cross-site")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"Spanish\"}"))).statusCode())
                    .isEqualTo(403);
        });
    }

    private static HttpResponse<String> post(TestClient client, String path, String header, String value) {
        return client.send(request -> request.uri(URI.create(client.url(path)))
                .header(header, value)
                .POST(HttpRequest.BodyPublishers.noBody()));
    }
}
