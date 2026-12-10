package net.benelog.spidersilk.test;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import net.benelog.spidersilk.App;
import net.benelog.spidersilk.WebResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** What WebTest.test does with the body it runs. */
class WebTestTest {

    /** A body calls what declares a checked exception without wrapping it. */
    @Test
    void aBodyCallsWhatThrowsACheckedException(@TempDir Path dir) {
        Path saved = dir.resolve("deck.txt");
        App app = new App().get("/deck", req -> WebResponse.text("Spanish"));

        WebTest.test(app, client -> {
            Files.writeString(saved, client.get("/deck").body());
            assertThat(Files.readString(saved)).isEqualTo("Spanish");
        });
    }

    /**
     * A checked exception from the body reaches the caller as it is, not
     * wrapped, and the server is stopped all the same.
     */
    @Test
    void aCheckedExceptionFromTheBodyReachesTheCallerAndTheServerStops() {
        AtomicReference<String> url = new AtomicReference<>();
        App app = new App().get("/", req -> WebResponse.text("up"));

        assertThatThrownBy(() -> WebTest.test(app, client -> {
            url.set(client.url("/"));
            assertThat(client.get("/").body()).isEqualTo("up");
            throw new IOException("the disk is full");
        }))
                .isExactlyInstanceOf(IOException.class)
                .hasMessage("the disk is full");

        assertThatThrownBy(() -> get(url.get())).isInstanceOf(ConnectException.class);
    }

    /** An assertion failure is still the failure, with nothing around it. */
    @Test
    void anAssertionErrorFromTheBodyReachesTheCallerAsItIs() {
        App app = new App().get("/", req -> WebResponse.text("up"));

        assertThatThrownBy(() -> WebTest.test(app, client ->
                assertThat(client.get("/").body()).isEqualTo("down")))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("down");
    }

    private static HttpResponse<String> get(String url) throws IOException, InterruptedException {
        try (HttpClient fresh = HttpClient.newHttpClient()) {
            return fresh.send(HttpRequest.newBuilder(URI.create(url)).build(),
                    HttpResponse.BodyHandlers.ofString());
        }
    }
}
