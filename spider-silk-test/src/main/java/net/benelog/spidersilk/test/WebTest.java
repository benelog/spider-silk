package net.benelog.spidersilk.test;

import java.net.CookieManager;
import java.net.http.HttpClient;

import net.benelog.spidersilk.App;

/**
 * Runs an {@link App} on a free port for the duration of a test.
 *
 * <pre>{@code
 * @Test
 * void listsDecks() {
 *     WebTest.test(app, client -> {
 *         HttpResponse<String> response = client.get("/api/decks");
 *         assertThat(response.statusCode()).isEqualTo(200);
 *     });
 * }
 * }</pre>
 *
 * <p>The port is 0, so tests never collide and never need one configured. The
 * client keeps cookies, so a login in one call is still in effect for the next.
 * The server is stopped even when the body throws, and even when it leaves a
 * streamed response open, such as an SSE stream it read one event from.
 *
 * <p>The body may throw a checked exception, as a test method that declares
 * {@code throws Exception} may. It reaches the caller unchanged, so the test
 * fails with the body's own exception rather than a wrapper around it.
 * {@code test} declares none, so a test method that calls it needs no
 * {@code throws} clause of its own.
 */
public final class WebTest {

    private WebTest() {
    }

    /** What a test runs against the app: anything a test method body would do. */
    @FunctionalInterface
    public interface Body {

        /** Sends requests through the client and asserts on the answers. */
        void run(TestClient client) throws Exception;
    }

    /** Starts the app, runs the body against it, and stops it again. */
    public static void test(App app, Body body) {
        app.start(0);
        HttpClient httpClient = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        try {
            body.run(new TestClient(httpClient, "http://localhost:" + app.port()));
        } catch (Exception e) {
            WebTest.<RuntimeException>rethrow(e);
        } finally {
            // The app first: closing the client waits for every response to
            // complete, and a stream the body left open ends only when the app
            // stops, so closing it first waited for good.
            try {
                app.stop();
            } finally {
                httpClient.shutdownNow();
                httpClient.close();
            }
        }
    }

    /**
     * Throws the exception as it is. The cast is to a type variable, which
     * erases to its bound, so the compiler checks nothing and the caller gets
     * the checked exception the body threw.
     */
    @SuppressWarnings("unchecked")
    private static <E extends Exception> void rethrow(Exception e) throws E {
        throw (E) e;
    }
}
