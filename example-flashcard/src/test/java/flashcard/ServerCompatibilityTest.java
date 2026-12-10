package flashcard;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import jakarta.servlet.MultipartConfigElement;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import net.benelog.spidersilk.App;
import net.benelog.spidersilk.server.JettyServer;
import net.benelog.spidersilk.server.WebServerFactory;
import net.benelog.spidersilk.test.TestForm;
import net.benelog.spidersilk.test.WebTest;
import net.benelog.spidersilk.tomcat.TomcatServer;
import net.benelog.spidersilk.undertow.UndertowServer;

/**
 * The example app, served by each of the three servers in turn.
 *
 * <p>The server modules carry their own acceptance tests for what core
 * promises. What this one adds is a whole application on top: templates,
 * static files, a form post through a redirect, JSON, and the upload limit
 * `main` actually configures. If a server only looked interchangeable, this is
 * where it would stop being so.
 */
class ServerCompatibilityTest {

    static Object[][] servers() {
        return new Object[][] {
            {"Jetty", (WebServerFactory) (a, port) ->
                    new JettyServer(a, port).multipart(uploadLimits())},
            {"Tomcat", (WebServerFactory) (a, port) ->
                    new TomcatServer(a, port).multipart(uploadLimits())},
            {"Undertow", (WebServerFactory) (a, port) ->
                    new UndertowServer(a, port).multipart(uploadLimits())},
        };
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("servers")
    void theExampleAppRunsOn(String name, WebServerFactory factory) {
        App app = new FlashcardContext(FlashcardDatabase.inMemory()).createApp().server(factory);

        WebTest.test(app, client -> {
            // A jte template, rendered.
            HttpResponse<String> home = client.get("/");
            assertThat(home.statusCode()).as(name + " failed to render the home page").isEqualTo(200);
            assertThat(home.body()).as(name + " served no HTML: " + home.body()).contains("<html");

            // A static file off the classpath, with the cache headers StaticFiles adds.
            HttpResponse<String> stylesheet = client.get("/style.css");
            assertThat(stylesheet.statusCode())
                    .as(name + " failed to serve the stylesheet")
                    .isEqualTo(200);
            assertThat(stylesheet.headers().firstValue("ETag"))
                    .as(name + " served the stylesheet without an ETag")
                    .isPresent();

            // A form post that answers with a redirect, then the page it points at.
            HttpResponse<String> created = client.postForm("/decks", Map.of("name", "Servers"));
            assertThat(created.statusCode())
                    .as(name + " did not redirect after the form post")
                    .isEqualTo(302);
            String location = created.headers().firstValue("Location").orElseThrow();
            assertThat(client.get(location).statusCode())
                    .as(name + " failed to serve " + location)
                    .isEqualTo(200);

            // JSON, over the route group.
            HttpResponse<String> decks = client.get("/api/decks");
            assertThat(decks.statusCode()).as(name + " failed on the JSON API").isEqualTo(200);
            assertThat(decks.body())
                    .as(name + " did not list the deck just created: " + decks.body())
                    .contains("\"Servers\"");

            // Route introspection, which is the same list on every server.
            assertThat(client.get("/openapi.json").statusCode())
                    .as(name + " failed on /openapi.json")
                    .isEqualTo(200);
            assertThat(client.get("/_routes").statusCode()).as(name + " failed on /_routes").isEqualTo(200);

            // A CSV upload, which is what the multipart config above is for. A failed
            // import also redirects — to "/" with a flash — so the deck is what says
            // the upload was actually read, and the cards prove it was parsed.
            HttpResponse<String> imported = client.postForm(location + "/import", new TestForm()
                    .file("file", "deck.csv", "text/csv",
                            "front,back\nhello,안녕\n".getBytes(StandardCharsets.UTF_8)));
            assertThat(imported.statusCode()).as(name + " failed on the CSV import").isEqualTo(302);
            assertThat(imported.headers().firstValue("Location").orElseThrow())
                    .as(name + " bounced the CSV import to the error page")
                    .isEqualTo(location);
            HttpResponse<String> cards = client.get("/api/decks/" + deckId(location) + "/cards");
            assertThat(cards.body())
                    .as(name + " did not import the card, or mangled its encoding: " + cards.body())
                    .contains("안녕");
        });
    }

    private static String deckId(String deckPath) {
        return deckPath.substring(deckPath.lastIndexOf('/') + 1);
    }

    /** The same limits {@code FlashcardContext.start} sets, so this covers that path too. */
    private static MultipartConfigElement uploadLimits() {
        return new MultipartConfigElement(
                System.getProperty("java.io.tmpdir"), 10 * 1024 * 1024L, 10 * 1024 * 1024L,
                1024 * 1024);
    }
}
