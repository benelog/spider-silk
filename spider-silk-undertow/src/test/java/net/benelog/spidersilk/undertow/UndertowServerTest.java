package net.benelog.spidersilk.undertow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.GZIPInputStream;

import jakarta.servlet.MultipartConfigElement;
import jakarta.servlet.http.HttpServlet;

import io.undertow.Undertow;
import io.undertow.server.handlers.ProxyPeerAddressHandler;
import io.undertow.servlet.Servlets;
import io.undertow.servlet.api.DeploymentInfo;
import io.undertow.servlet.util.ImmediateInstanceFactory;
import org.xnio.Options;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import net.benelog.spidersilk.App;
import net.benelog.spidersilk.BodyLimits;
import net.benelog.spidersilk.Handler;
import net.benelog.spidersilk.HttpException;
import net.benelog.spidersilk.HttpStatus;
import net.benelog.spidersilk.StaticFiles;
import net.benelog.spidersilk.WebResponse;
import net.benelog.silkjson.JsonReader;

/**
 * The Jetty and Tomcat acceptance tests, run against Undertow. What core
 * promises has to hold on every server, so this file deliberately mirrors
 * {@code JettyServerTest} and {@code TomcatServerTest}.
 */
class UndertowServerTest {

    private static final JsonReader<String> NAME = JsonReader.object(object -> object.getString("name"));

    private final HttpClient client = HttpClient.newHttpClient();
    private App app;
    private UndertowServer server;

    @AfterEach
    void stopApp() {
        if (app != null) {
            app.stop();
            app = null;
        }
        if (server != null) {
            server.stop();
            server = null;
        }
    }

    private App startOnUndertow(App app) {
        this.app = app.server(UndertowServer::new).start(0);
        return this.app;
    }

    @Test
    void servesRoutesOverHttp() throws Exception {
        startOnUndertow(new App()
                .get("/hello/{name}", req -> WebResponse.text("Hello " + req.pathParam("name"))));

        HttpResponse<String> response = get("/hello/spider");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("Hello spider");
    }

    /** The tail of a wildcard route reaches the handler with its slashes intact. */
    @Test
    void aNamedTailCarriesTheRestOfThePath() throws Exception {
        startOnUndertow(new App()
                .get("/files/{path*}", req -> WebResponse.text("file " + req.pathParam("path"))));

        assertThat(get("/files/docs/2026/report.pdf").body())
                .isEqualTo("file docs/2026/report.pdf");
        assertThat(get("/files").body()).isEqualTo("file ");
    }

    @Test
    void pickedPortIsReadable() {
        startOnUndertow(new App());

        assertThat(app.port()).as("port 0 should be replaced by the bound port").isPositive();
    }

    /** The constructor's signature is the factory's, so the constructor reference is the whole factory. */
    @Test
    void theConstructorReferenceBindsThePortStartWasGiven() throws Exception {
        int free = freePort();
        app = new App()
                .get("/", req -> WebResponse.text("ok"))
                .server(UndertowServer::new)
                .start(free);

        assertThat(app.port()).isEqualTo(free);
        assertThat(get("/").body()).isEqualTo("ok");
    }

    /**
     * A factory that tunes the server binds the port start was given, 0
     * included, so two such apps started on 0 each get a free port of their
     * own. Before the port moved into the constructor, a factory could leave
     * {@code .port(port)} out, and both bound 8080.
     */
    @Test
    void aTunedFactoryBindsThePortStartWasGiven() throws Exception {
        app = new App()
                .get("/", req -> WebResponse.text("first"))
                .server((a, port) -> new UndertowServer(a, port).stopTimeout(Duration.ofSeconds(1)))
                .start(0);
        App second = new App()
                .get("/", req -> WebResponse.text("second"))
                .server((a, port) -> new UndertowServer(a, port).stopTimeout(Duration.ofSeconds(1)))
                .start(0);
        try {
            assertThat(app.port()).isPositive().isNotEqualTo(second.port());
            assertThat(get("/").body()).isEqualTo("first");
            assertThat(getFrom(second.port(), "/").body()).isEqualTo("second");
        } finally {
            second.stop();
        }
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    @Test
    void unmatchedPathFallsBackToNotFound() throws Exception {
        startOnUndertow(new App());

        assertThat(get("/nope").statusCode()).isEqualTo(404);
    }

    /**
     * Compression is a transform over the {@link WebResponse}, not a feature of
     * the container, and the streamed body is where that claim is testable: it
     * wraps the servlet output stream this server handed over rather than
     * writing a byte array that was finished beforehand.
     */
    @Test
    void gzipCompressesAStreamedBodyOverHttp() throws Exception {
        String csv = "front,back\n".repeat(200);
        startOnUndertow(new App().gzip()
                .get("/export", req -> WebResponse.stream("text/csv; charset=UTF-8",
                        out -> out.write(csv.getBytes(StandardCharsets.UTF_8)))));

        HttpRequest request = HttpRequest
                .newBuilder(URI.create("http://localhost:" + app.port() + "/export"))
                .header("Accept-Encoding", "gzip")
                .build();
        HttpResponse<byte[]> response =
                client.send(request, HttpResponse.BodyHandlers.ofByteArray());

        assertThat(response.headers().firstValue("Content-Encoding")).hasValue("gzip");
        assertThat(response.body().length).isLessThan(csv.length());
        try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(response.body()))) {
            assertThat(new String(in.readAllBytes(), StandardCharsets.UTF_8)).isEqualTo(csv);
        }
    }

    /**
     * A streamed body that fails before anything is sent is still a 500, with
     * or without compression: nothing about the failure reached the client, so
     * nothing about it has to be taken back.
     */
    @Test
    void aStreamThatFailsBeforeCommittingIsA500() throws Exception {
        startOnUndertow(failingStreams());

        for (String encoding : List.of("gzip", "identity")) {
            HttpResponse<String> response = client.send(HttpRequest
                    .newBuilder(URI.create("http://localhost:" + app.port() + "/broken"))
                    .header("Accept-Encoding", encoding)
                    .build(), HttpResponse.BodyHandlers.ofString());

            assertThat(response.statusCode()).as(encoding).isEqualTo(500);
            assertThat(response.headers().firstValue("Content-Encoding")).as(encoding).isEmpty();
            assertThat(response.body()).as(encoding).isEqualTo("Internal Server Error");
        }
    }

    /**
     * A streamed body that fails after the status went out cannot become a 500,
     * so the container aborts the transfer: the client sees a chunked body with
     * no last chunk, or fewer bytes than {@code Content-Length} announced, and
     * never a truncated body that reads as complete.
     */
    @Test
    void aStreamThatFailsAfterCommittingAbortsTheTransfer() {
        startOnUndertow(failingStreams());

        for (String path : List.of("/partial", "/partial-with-length")) {
            for (String encoding : List.of("gzip", "identity")) {
                HttpRequest request = HttpRequest
                        .newBuilder(URI.create("http://localhost:" + app.port() + path))
                        .header("Accept-Encoding", encoding)
                        .build();

                assertThatThrownBy(() -> client.send(request, HttpResponse.BodyHandlers.ofByteArray()))
                        .as(path + " with " + encoding)
                        .isInstanceOf(IOException.class);
            }
        }
    }

    private static App failingStreams() {
        byte[] partial = "partial".getBytes(StandardCharsets.UTF_8);
        return new App().gzip()
                .get("/broken", req -> WebResponse.stream("text/plain", out -> {
                    throw new IOException("planned writer failure");
                }))
                .get("/partial", req -> WebResponse.stream("text/plain", out -> {
                    out.write(partial);
                    out.flush();
                    throw new IOException("planned committed failure");
                }))
                .get("/partial-with-length", req -> WebResponse.stream("text/plain", out -> {
                    out.write(partial);
                    out.flush();
                    throw new IOException("planned committed failure");
                }).header("Content-Length", "1000"));
    }

    /** Sessions come with Undertow's deployment, so flash works with no configuration. */
    @Test
    void sessionsWork() throws Exception {
        startOnUndertow(new App().get("/flash", req -> {
            req.flash("message", "saved");
            return WebResponse.text("ok");
        }));

        assertThat(get("/flash").statusCode()).isEqualTo(200);
    }

    /**
     * A request attribute is the container's own request attribute, so a value
     * written before routing reaches the handler, a status page, and a response
     * filter on Undertow too, each of which holds a WebRequest of its own.
     */
    @Test
    void aRequestAttributeReachesEveryStageOfTheRequest() throws Exception {
        startOnUndertow(new App()
                .beforeRequest(req -> {
                    req.attributes().set("user", "Ada");
                    return null;
                })
                .get("/me", req -> WebResponse.text("me " + req.attributes().get("user")))
                .get("/hidden", req -> WebResponse.empty(HttpStatus.NOT_FOUND))
                .statusPage(HttpStatus.NOT_FOUND, req -> WebResponse.text("page " + req.attributes().get("user")))
                .responseFilter((req, res) -> res.header("X-User", req.attributes().get("user"))));

        HttpResponse<String> me = get("/me");
        assertThat(me.body()).isEqualTo("me Ada");
        assertThat(me.headers().firstValue("X-User")).hasValue("Ada");
        assertThat(get("/hidden").body()).isEqualTo("page Ada");
        assertThat(get("/nope").body()).isEqualTo("page Ada");
    }

    /**
     * One status page registered for every error status answers each with the
     * status it fills, on Undertow as on the others: the router's 404 and 405, the
     * framework's own 400, the 500, and a handler's bare status.
     */
    @Test
    void oneStatusPageAnswersEachStatusItFills() throws Exception {
        App configured = new App()
                .get("/search", req -> WebResponse.text(req.param("q")))
                .get("/secret", req -> WebResponse.empty(HttpStatus.FORBIDDEN))
                .get("/boom", req -> {
                    throw new IllegalStateException("a bug");
                });
        for (HttpStatus status : HttpStatus.values()) {
            if (status.code() >= 400) {
                configured.statusPage(status, req -> WebResponse.text(req.errorStatus().code() + " " + req.errorMessage()));
            }
        }
        startOnUndertow(configured);

        HttpResponse<String> notAllowed = client.send(HttpRequest
                .newBuilder(URI.create("http://localhost:" + app.port() + "/search")).DELETE().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(get("/nope").body()).isEqualTo("404 Not Found: /nope");
        assertThat(notAllowed.statusCode()).isEqualTo(405);
        assertThat(notAllowed.body()).isEqualTo("405 Method Not Allowed: DELETE /search");
        assertThat(notAllowed.headers().firstValue("Allow")).hasValue("GET, HEAD, OPTIONS");
        assertThat(get("/search").body()).isEqualTo("400 Missing required parameter: q");
        assertThat(get("/boom").body()).isEqualTo("500 Internal Server Error");
        assertThat(get("/secret").body()).isEqualTo("403 null");
    }

    /** req.file(...) needs a MultipartConfig on the servlet; the default supplies one. */
    @Test
    void multipartUploadsWorkOutOfTheBox() throws Exception {
        startOnUndertow(new App()
                .post("/upload", req -> WebResponse.text(req.file("csv").text())));

        String boundary = "spidersilkboundary";
        String body = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"csv\"; filename=\"deck.csv\"\r\n"
                + "Content-Type: text/csv\r\n\r\n"
                + "front,back\r\n"
                + "--" + boundary + "--\r\n";
        HttpRequest request = HttpRequest
                .newBuilder(URI.create("http://localhost:" + app.port() + "/upload"))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> response =
                client.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("front,back");
    }

    /** writeTo and files(name) are core's promises about an upload, on this container. */
    @Test
    void anUploadIsWrittenToDiskAndOneFieldCarriesSeveral(@TempDir Path dir) throws Exception {
        Path saved = dir.resolve("saved.csv");
        startOnUndertow(new App()
                .post("/upload", req -> {
                    req.files("csv").get(1).writeTo(saved);
                    return WebResponse.text(
                            req.files("csv").size() + " " + req.file("csv").fileName());
                }));

        HttpResponse<String> response = client.send(upload(), HttpResponse.BodyHandlers.ofString());

        assertThat(response.body()).isEqualTo("2 one.csv");
        assertThat(Files.readString(saved)).isEqualTo("hola,hello");
    }

    /**
     * An upload the container will not take is a failed upload, not a missing
     * file: a part over {@code maxFileSize} is a 413, and a body cut off before
     * its closing boundary is a 400, whichever of the three reads asks. Each
     * container reports the two in its own way, so this is the claim that core
     * reads them alike.
     */
    @Test
    void anUploadTheContainerRefusesIsNotAMissingFile() throws Exception {
        MultipartConfigElement tenBytes =
                new MultipartConfigElement(System.getProperty("java.io.tmpdir"), 10, 100_000, 0);
        app = new App()
                .post("/file", req -> WebResponse.text(req.file("csv").fileName()))
                .post("/fileOrNull", req -> WebResponse.text(req.fileOrNull("csv") == null ? "none" : "one"))
                .post("/files", req -> WebResponse.text(req.files("csv").size() + " files"))
                .server((a, port) -> new UndertowServer(a, port).multipart(tenBytes))
                .start(0);

        for (String path : List.of("/file", "/fileOrNull", "/files")) {
            assertThat(multipart(path, "front,back is more than ten bytes\r\n--spidersilkboundary--\r\n")
                    .statusCode())
                    .as("a part over maxFileSize, through " + path)
                    .isEqualTo(413);
            assertThat(multipart(path, "front,back").statusCode())
                    .as("a body cut off before its closing boundary, through " + path)
                    .isEqualTo(400);
        }
    }

    /** One file part named "csv", followed by whatever the test wants to end the body with. */
    private HttpResponse<String> multipart(String path, String rest) throws Exception {
        String body = "--spidersilkboundary\r\n"
                + "Content-Disposition: form-data; name=\"csv\"; filename=\"deck.csv\"\r\n"
                + "Content-Type: text/csv\r\n\r\n"
                + rest;
        return sendOnItsOwnConnection(HttpRequest.newBuilder(URI.create("http://localhost:" + app.port() + path))
                .header("Content-Type", "multipart/form-data; boundary=spidersilkboundary")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build());
    }

    /**
     * A request a refused body came before must not reuse that connection. The
     * container answers without reading the rest of the body and then closes the
     * connection, and a POST that the client's pool puts on it meanwhile fails
     * with an EOF, which the client does not retry for a POST.
     */
    private static HttpResponse<String> sendOnItsOwnConnection(HttpRequest request) throws Exception {
        try (HttpClient fresh = HttpClient.newHttpClient()) {
            return fresh.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    /** Two files under one field name, the shape {@code files("csv")} reads. */
    private HttpRequest upload() {
        String boundary = "spidersilkboundary";
        String body = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"csv\"; filename=\"one.csv\"\r\n"
                + "Content-Type: text/csv\r\n\r\n"
                + "front,back\r\n"
                + "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"csv\"; filename=\"two.csv\"\r\n"
                + "Content-Type: text/csv\r\n\r\n"
                + "hola,hello\r\n"
                + "--" + boundary + "--\r\n";
        return HttpRequest.newBuilder(URI.create("http://localhost:" + app.port() + "/upload"))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }

    /**
     * A form body is read once, as fields or as bytes. The container parses the
     * form by reading the body, so the stream answers nothing after a parameter
     * read rather than throwing, and a body read as bytes first leaves no fields.
     * {@code TestRequest} answers both orders the same way.
     */
    @Test
    void aFormBodyIsReadAsFieldsOrAsBytesNotBoth() throws Exception {
        startOnUndertow(new App()
                .post("/fields-first", req -> WebResponse.text(
                        req.param("name") + "|" + bytesOf(req.bodyStream())))
                .post("/bytes-first", req -> WebResponse.text(
                        bytesOf(req.bodyStream()) + "|" + req.formParamOrNull("name"))));

        assertThat(postForm("/fields-first").body()).isEqualTo("English|");
        assertThat(postForm("/bytes-first").body()).isEqualTo("name=English|null");
    }

    /**
     * The body read as text is kept, so a filter that reads it leaves it for the
     * handler, and handing it over unread afterwards is refused rather than
     * answered with an empty stream. The container hands back one reader, already
     * at its end, so this is the claim that core keeps the text and not that the
     * container reads the body twice.
     */
    @Test
    void theBodyReadAsTextIsKeptForTheRestOfTheRequest() throws Exception {
        startOnUndertow(new App()
                .beforeRoute(req -> {
                    req.body();
                    return null;
                })
                .post("/text-twice", req -> WebResponse.text(req.body() + "|" + req.body()))
                .post("/text-then-bytes", req -> WebResponse.text(bytesOf(req.bodyStream()))));

        assertThat(postForm("/text-twice").body()).isEqualTo("name=English|name=English");
        assertThat(postForm("/text-then-bytes").statusCode()).isEqualTo(500);
    }

    /**
     * The body limits are the framework's, counted in bytes as the body arrives,
     * so they hold on Undertow as they do on any server: a body at the limit is
     * read, one byte over is a 413 whether or not it declared its length, and a
     * refused body stays refused rather than handing on what is left of it.
     */
    @Test
    void theBodyLimitsHoldOnUndertow() throws Exception {
        startOnUndertow(new App()
                .bodyLimits(BodyLimits.defaults().maxBytes(4).maxNdjsonLineBytes(16))
                .post("/body", req -> WebResponse.text(req.body().length() + ""))
                .post("/retry", req -> {
                    try {
                        req.body();
                    } catch (HttpException refused) {
                        // A handler that ignores the refusal and reads again.
                    }
                    return WebResponse.text("read " + bytesOf(req.bodyStream()));
                })
                .post("/ndjson", req -> WebResponse.text(req.bodyNdjson(NAME).count() + "")));

        assertThat(postBody("/body", "éé", false).body()).isEqualTo("2");
        assertThat(postBody("/body", "éé", true).body()).isEqualTo("2");
        assertThat(postBody("/body", "ééa", false).statusCode()).isEqualTo(413);
        assertThat(postBody("/body", "ééa", true).statusCode()).isEqualTo(413);
        assertThat(postBody("/retry", "abcdefgh", true).statusCode()).isEqualTo(413);
    }

    /**
     * An NDJSON line over its limit is a 413 naming the line, and a body of many
     * small records, far longer than either limit, is read to its end.
     */
    @Test
    void theNdjsonLineLimitHoldsOnUndertow() throws Exception {
        startOnUndertow(new App()
                .bodyLimits(BodyLimits.defaults().maxBytes(4).maxNdjsonLineBytes(16))
                .post("/body", req -> WebResponse.text(req.body().length() + ""))
                .post("/retry", req -> {
                    try {
                        req.body();
                    } catch (HttpException refused) {
                        // A handler that ignores the refusal and reads again.
                    }
                    return WebResponse.text("read " + bytesOf(req.bodyStream()));
                })
                .post("/ndjson", req -> WebResponse.text(req.bodyNdjson(NAME).count() + "")));

        HttpResponse<String> tooLong = postBody("/ndjson", "{\"name\":\"a\"}\n{\"name\":\"abcdef\"}\n", true);
        assertThat(tooLong.statusCode()).isEqualTo(413);
        assertThat(tooLong.body()).contains("Line 2");
        String records = "{\"name\":\"abcde\"}\r\n".repeat(5_000);
        assertThat(postBody("/ndjson", records, false).body()).isEqualTo("5000");
        assertThat(postBody("/ndjson", records, true).body()).isEqualTo("5000");
    }

    /** A body sent from a stream carries no Content-Length and goes chunked. */
    private HttpResponse<String> postBody(String path, String body, boolean chunked)
            throws IOException, InterruptedException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest
                .newBuilder(URI.create("http://localhost:" + app.port() + path))
                .POST(chunked
                        ? HttpRequest.BodyPublishers.ofInputStream(() -> new ByteArrayInputStream(bytes))
                        : HttpRequest.BodyPublishers.ofByteArray(bytes))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> postForm(String path) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest
                .newBuilder(URI.create("http://localhost:" + app.port() + path))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("name=English"))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static String bytesOf(InputStream in) throws IOException {
        return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }

    /** SSE is framing over the servlet response, so it travels to a third server too. */
    @Test
    void serverSentEventsStreamOverUndertow() throws Exception {
        startOnUndertow(new App().get("/events", req -> WebResponse.sse(stream -> {
            stream.event("tick").send("1");
            stream.event("tick").send("2");
            stream.close();
        })));

        HttpResponse<String> response = get("/events");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type").orElse("").replace(" ", "").toLowerCase(Locale.ROOT))
                .isEqualTo("text/event-stream;charset=utf-8");
        assertThat(response.body()).contains("event: tick");
        assertThat(response.body()).contains("data: 1");
        assertThat(response.body()).contains("data: 2");
    }

    /** A HEAD that gzip would compress carries the GET's headers, and no length it cannot know. */
    @Test
    void aHeadForACompressedStreamCarriesNoLength() throws Exception {
        startOnUndertow(new App().gzip().get("/big.css", req -> WebResponse.stream("text/css",
                out -> out.write("body{color:red}".repeat(300).getBytes(StandardCharsets.UTF_8)))));

        HttpResponse<Void> head = client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + app.port() + "/big.css"))
                .header("Accept-Encoding", "gzip")
                .method("HEAD", HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.discarding());

        assertThat(head.statusCode()).isEqualTo(200);
        assertThat(head.headers().firstValue("Content-Encoding")).hasValue("gzip");
        assertThat(head.headers().firstValue("Content-Length")).isEmpty();
    }

    /**
     * Jetty and Tomcat refuse an encoded slash, and Undertow handed it to the
     * path variable undecoded, where it read the same as an encoded "%2F".
     */
    @Test
    void anEncodedSlashIsA400AndAnEncodedPercentStillDecodes() throws Exception {
        startOnUndertow(new App().get("/v/{v}", req -> WebResponse.text(req.pathParam("v"))));

        assertThat(get("/v/a%2Fb").statusCode()).isEqualTo(400);
        assertThat(get("/v/a%2fb").statusCode()).isEqualTo(400);
        assertThat(get("/v/a%252Fb").body()).isEqualTo("a%2Fb");
        assertThat(get("/v/a%20b").body()).isEqualTo("a b");
    }

    /**
     * The same form limits on every server: a thousand parts, text fields
     * included, and 8KB of headers per part. Tomcat's own defaults were 50
     * parts and 512 bytes, and refused an ordinary form with a meaningless 413.
     */
    @Test
    void aFormOfManyFieldsOrALongFileNameIsTakenAsOnEveryServer() throws Exception {
        startOnUndertow(new App().post("/up", req ->
                WebResponse.text(req.params("f").size() + " " + req.files("file").size())));

        assertThat(multipart(fields(60) + file("a.txt")).body()).isEqualTo("60 1");
        assertThat(multipart(file("n".repeat(600) + ".txt")).body()).isEqualTo("0 1");
        assertThat(multipart(fields(1001)).statusCode()).isEqualTo(400);
    }

    private static String fields(int count) {
        return "--X\r\nContent-Disposition: form-data; name=\"f\"\r\n\r\nv\r\n".repeat(count);
    }

    private static String file(String name) {
        return "--X\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + name
                + "\"\r\nContent-Type: text/plain\r\n\r\nhi\r\n";
    }

    private HttpResponse<String> multipart(String parts) throws IOException, InterruptedException {
        return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + app.port() + "/up"))
                .header("Content-Type", "multipart/form-data; boundary=X")
                .POST(HttpRequest.BodyPublishers.ofString(parts + "--X--\r\n")).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    /** A query string that is not UTF-8 is the same 400 from a query read and a param read. */
    @Test
    void aQueryStringThatIsNotUtf8IsA400() throws Exception {
        startOnUndertow(new App()
                .get("/query", req -> WebResponse.text(String.valueOf(req.queryParamOrNull("a"))))
                .get("/param", req -> WebResponse.text(String.valueOf(req.paramOrNull("a")))));

        for (String path : List.of("/query?a=%FF", "/param?a=%FF")) {
            HttpResponse<String> response = get(path);
            assertThat(response.statusCode()).isEqualTo(400);
            assertThat(response.body()).startsWith("Query string is not UTF-8");
        }
        assertThat(get("/param?a=%ED%95%9C").body()).isEqualTo("한");
    }

    /** A redirect to a path outside ASCII goes out percent-encoded, the same on every server. */
    @Test
    void aNonAsciiRedirectIsPercentEncoded() throws Exception {
        startOnUndertow(new App().get("/go", req -> WebResponse.redirect("/decks/한국어")));

        assertThat(get("/go").headers().firstValue("Location"))
                .hasValue("/decks/%ED%95%9C%EA%B5%AD%EC%96%B4");
    }

    /** A body the client cut short is the request's fault: 400, not a 500 from the read. */
    @Test
    void aBodyCutShortIsA400() throws Exception {
        startOnUndertow(new App().post("/echo", req -> WebResponse.text(req.body())));

        try (Socket socket = new Socket("localhost", app.port())) {
            socket.getOutputStream().write(("POST /echo HTTP/1.1\r\nHost: localhost\r\n"
                    + "Content-Length: 100\r\nConnection: close\r\n\r\nhello").getBytes(StandardCharsets.UTF_8));
            socket.shutdownOutput();
            String response = new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

            assertThat(response).startsWith("HTTP/1.1 400");
            assertThat(response).contains("Request body could not be read");
        }
    }

    /**
     * A client that stops reading leaves the handler blocked in a flush, and
     * the stop still ends within the stop timeout instead of waiting for the
     * connector to give up on the write.
     */
    @Test
    void aClientThatStopsReadingDelaysTheStopNoLongerThanTheStopTimeout() throws Exception {
        AtomicInteger sent = new AtomicInteger();
        String event = "x".repeat(64 * 1024);
        this.app = new App()
                .server((a, port) -> new UndertowServer(a, port).stopTimeout(Duration.ofSeconds(1)))
                .get("/events", req -> WebResponse.sse(stream -> {
                    while (stream.isOpen()) {
                        stream.send(event);
                        sent.incrementAndGet();
                    }
                }))
                .start(0);
        try (Socket socket = new Socket()) {
            socket.setReceiveBufferSize(4096);
            socket.connect(new InetSocketAddress("localhost", app.port()));
            socket.getOutputStream().write("GET /events HTTP/1.1\r\nHost: localhost\r\n\r\n"
                    .getBytes(StandardCharsets.UTF_8));
            int last = -1;
            while (sent.get() == 0 || sent.get() != last) {
                last = sent.get();
                Thread.sleep(300);
            }

            long startedAt = System.nanoTime();
            app.stop();
            long millis = (System.nanoTime() - startedAt) / 1_000_000;

            assertThat(millis).as("the stop should end with its one-second timeout").isLessThan(3_000);
        }
    }

    /** Static files are read off the classpath by core, so they travel too. */
    @Test
    void staticFilesAreServed() throws Exception {
        startOnUndertow(new App());

        HttpResponse<String> response = get("/hello.txt");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body().strip()).isEqualTo("a static file");
    }

    /** A directory root travels too, and so does the guard that keeps it enclosed. */
    @Test
    void aDirectoryRootIsServedAndCannotBeWalkedOutOf(@TempDir Path parent) throws Exception {
        Path root = Files.createDirectory(parent.resolve("uploads"));
        Files.writeString(root.resolve("avatar.txt"), "an upload\n");
        Files.writeString(parent.resolve("secret.txt"), "not yours\n");
        startOnUndertow(new App().staticFiles(StaticFiles.directory(root)));

        assertThat(get("/avatar.txt").body().strip()).isEqualTo("an upload");
        assertThat(get("/missing.txt").statusCode()).isEqualTo(404);

        HttpResponse<String> traversal = get("/../secret.txt");
        assertThat(traversal.statusCode()).isGreaterThanOrEqualTo(400);
        assertThat(traversal.body()).doesNotContain("not yours");
    }

    /**
     * A query string that will not decode is a 400 through the merged readers
     * too. Undertow decodes the query string while it parses the request, so
     * here the 400 is its own and the handler never runs; the status is what
     * core promises, and it holds.
     */
    @Test
    void aMalformedQueryStringIsA400ThroughParamAndParams() {
        startOnUndertow(new App()
                .get("/param", req -> WebResponse.text(req.param("q")))
                .get("/params", req -> WebResponse.text(req.params("q").toString()))
                .get("/paramOrNull", req -> WebResponse.text(String.valueOf(req.paramOrNull("q")))));

        for (String path : List.of("/param", "/params", "/paramOrNull")) {
            assertThat(rawGet(path + "?q=%zz")).as(path).startsWith("HTTP/1.1 400");
        }
    }

    /** Decoding the query string first leaves a form body to the container, as before. */
    @Test
    void aFormBodyIsStillReadThroughParam() throws Exception {
        startOnUndertow(new App()
                .post("/submit", req -> WebResponse.text(req.param("name") + " " + req.params("tag"))));

        HttpRequest request = HttpRequest
                .newBuilder(URI.create("http://localhost:" + app.port() + "/submit?tag=a"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("name=Ada&tag=b"))
                .build();

        assertThat(client.send(request, HttpResponse.BodyHandlers.ofString()).body())
                .isEqualTo("Ada [a, b]");
    }

    /**
     * A body the container will not parse is the client's fault, whichever
     * parameter read reaches it. A multipart body is refused as it is for
     * {@code file(name)}: 413 for a part over {@code maxFileSize}, 400 for one
     * cut off before its closing boundary. A form body is refused with a 400.
     */
    @Test
    void aBodyTheContainerCannotParseIsA4xxThroughTheParameterReads() throws Exception {
        MultipartConfigElement tenBytes =
                new MultipartConfigElement(System.getProperty("java.io.tmpdir"), 10, 100_000, 0);
        app = new App()
                .post("/param", req -> WebResponse.text(req.param("a")))
                .post("/params", req -> WebResponse.text(req.params("a").toString()))
                .post("/formParam", req -> WebResponse.text(req.formParam("a")))
                .server((a, port) -> new UndertowServer(a, port).multipart(tenBytes))
                .start(0);

        for (String path : List.of("/param", "/params", "/formParam")) {
            // Undertow drops a field whose escape will not decode, so the field is absent.
            assertThat(form(path, "a=%zz").statusCode())
                    .as("a form field whose escape will not decode, through " + path)
                    .isEqualTo(path.equals("/params") ? 200 : 400);
            assertThat(multipart(path, "front,back is more than ten bytes\r\n--spidersilkboundary--\r\n")
                    .statusCode())
                    .as("a part over maxFileSize, through " + path)
                    .isEqualTo(413);
            assertThat(multipart(path, "front,back").statusCode())
                    .as("a multipart body cut off before its closing boundary, through " + path)
                    .isEqualTo(400);
        }

        // A form body is held to 2MB, Tomcat's maxPostSize, and Undertow refuses a larger one before the app runs.
        assertThat(statusLineOfUnsentPost("/param", "application/x-www-form-urlencoded", 3_000_002))
                .as("a form body over the container's limit")
                .startsWith("HTTP/1.1 413");
    }

    private HttpResponse<String> form(String path, String body) throws Exception {
        return sendOnItsOwnConnection(HttpRequest.newBuilder(URI.create("http://localhost:" + app.port() + path))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build());
    }

    /**
     * Declares a body of {@code contentLength} bytes, sends none of it, and
     * returns the status line. Undertow refuses a body for its size on the
     * declared length and closes the connection, and a client still writing
     * then fails with a broken pipe before it reads the answer.
     */
    private String statusLineOfUnsentPost(String path, String contentType, int contentLength) throws IOException {
        String request = "POST " + path + " HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n"
                + "Content-Type: " + contentType + "\r\nContent-Length: " + contentLength + "\r\n\r\n";
        try (Socket socket = new Socket("localhost", app.port())) {
            socket.setSoTimeout(10_000);
            socket.getOutputStream().write(request.getBytes(StandardCharsets.US_ASCII));
            socket.getOutputStream().flush();
            return new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII))
                    .readLine();
        }
    }

    /** {@link #statusLineOfUnsentPost} with the length {@link #uploadOf} would send for these sizes. */
    private String statusLineOfUnsentUpload(String path, int... sizes) throws IOException {
        int length = "--spidersilkboundary--\r\n".length();
        for (int size : sizes) {
            length += UPLOAD_PART_HEAD.length() + size + "\r\n".length();
        }
        return statusLineOfUnsentPost(path, "multipart/form-data; boundary=spidersilkboundary", length);
    }

    /**
     * Sends a GET the java.net.http client cannot build, since {@link URI}
     * refuses a percent-escape that is not two hex digits. The whole response
     * is returned as text.
     */
    private String rawGet(String target) {
        String request = "GET " + target + " HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n";
        try (Socket socket = new Socket("localhost", app.port())) {
            socket.getOutputStream().write(request.getBytes(StandardCharsets.US_ASCII));
            socket.getOutputStream().flush();
            return new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Test
    void aContextPathMountsTheAppUnderIt() throws Exception {
        server = new UndertowServer(new App().get("/", req -> WebResponse.text("ok")), 0)
                .contextPath("/app");
        server.start();

        assertThat(getFrom(server.port(), "/app/").statusCode()).isEqualTo(200);
        assertThat(getFrom(server.port(), "/").statusCode()).isEqualTo(404);
    }

    @Test
    void customizersReachTheRealUndertowObjects() throws Exception {
        AtomicReference<DeploymentInfo> customizedDeployment = new AtomicReference<>();
        AtomicReference<Undertow.Builder> customizedBuilder = new AtomicReference<>();
        server = new UndertowServer(new App().get("/", req -> WebResponse.text("ok")), 0)
                .customizeDeployment(customizedDeployment::set)
                .customizeBuilder(builder -> {
                    customizedBuilder.set(builder);
                    builder.setServerOption(io.undertow.UndertowOptions.ALWAYS_SET_DATE, false);
                });
        server.start();

        HttpResponse<String> response = getFrom(server.port(), "/");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Date"))
                .as("the Builder customizer should have suppressed the Date header")
                .isEmpty();
        assertThat(customizedBuilder.get())
                .as("the Builder customizer should have run")
                .isNotNull();
        assertThat(customizedDeployment.get().getContextPath())
                .as("the Deployment customizer should have run against the real deployment")
                .isEqualTo("/");
    }

    /** Graceful shutdown: a request already running is finished, not dropped. */
    @Test
    void stopWaitsForARequestInFlight() throws Exception {
        CountDownLatch handlerEntered = new CountDownLatch(1);
        startOnUndertow(new App().get("/slow", req -> {
            handlerEntered.countDown();
            Thread.sleep(300);
            return WebResponse.text("finished");
        }));

        String url = "http://localhost:" + app.port() + "/slow";
        CompletableFuture<HttpResponse<String>> inFlight = client.sendAsync(
                HttpRequest.newBuilder(URI.create(url)).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(handlerEntered.await(2, TimeUnit.SECONDS))
                .as("the handler never started")
                .isTrue();

        app.stop();
        app = null;

        HttpResponse<String> response = inFlight.get(5, TimeUnit.SECONDS);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("finished");
    }

    /**
     * During the drain, a new request on a keep-alive connection answers 503,
     * as on Tomcat.
     */
    @Test
    void aNewRequestDuringTheDrainAnswers503() throws Exception {
        CountDownLatch handlerEntered = new CountDownLatch(1);
        startOnUndertow(new App()
                .get("/", req -> WebResponse.text("ok"))
                .get("/slow", req -> {
                    handlerEntered.countDown();
                    Thread.sleep(1_500);
                    return WebResponse.text("finished");
                }));
        try (Socket keepAlive = new Socket("localhost", app.port())) {
            InputStream in = keepAlive.getInputStream();
            keepAlive.getOutputStream().write("GET / HTTP/1.1\r\nHost: localhost\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
            assertThat(readHead(in)).startsWith("HTTP/1.1 200");
            assertThat(in.readNBytes(2)).isEqualTo("ok".getBytes(StandardCharsets.US_ASCII));

            CompletableFuture<HttpResponse<String>> inFlight = client.sendAsync(
                    HttpRequest.newBuilder(URI.create("http://localhost:" + app.port() + "/slow")).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(handlerEntered.await(2, TimeUnit.SECONDS)).as("the handler never started").isTrue();
            CompletableFuture<Void> stopping = CompletableFuture.runAsync(app::stop);
            Thread.sleep(300);

            keepAlive.getOutputStream().write("GET / HTTP/1.1\r\nHost: localhost\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
            assertThat(readHead(in)).startsWith("HTTP/1.1 503");

            stopping.get(5, TimeUnit.SECONDS);
            app = null;
            assertThat(inFlight.get(5, TimeUnit.SECONDS).body()).isEqualTo("finished");
        }
    }

    private static String readHead(InputStream in) throws IOException {
        StringBuilder head = new StringBuilder();
        while (!head.toString().endsWith("\r\n\r\n")) {
            int b = in.read();
            if (b < 0) {
                break;
            }
            head.append((char) b);
        }
        return head.toString();
    }

    /** An idle keep-alive connection must not hold the stop timeout hostage. */
    @Test
    void anIdleConnectionDoesNotDelayTheStop() throws Exception {
        startOnUndertow(new App().get("/", req -> WebResponse.text("ok")));
        assertThat(get("/").statusCode()).isEqualTo(200); // leaves a keep-alive connection behind

        long startedAt = System.nanoTime();
        app.stop();
        app = null;

        long millis = (System.nanoTime() - startedAt) / 1_000_000;
        assertThat(millis)
                .as("stopping with only an idle connection open")
                .isLessThan(2_000);
    }

    /** A suite that starts a server per test would rather not wait for the drain. */
    @Test
    void aZeroStopTimeoutStopsImmediately() throws Exception {
        server = new UndertowServer(new App().get("/", req -> WebResponse.text("ok")), 0)
                .stopTimeout(Duration.ZERO);
        server.start();
        assertThat(getFrom(server.port(), "/").statusCode()).isEqualTo(200);

        long startedAt = System.nanoTime();
        server.stop();
        server = null;

        long millis = (System.nanoTime() - startedAt) / 1_000_000;
        assertThat(millis).isLessThan(2_000);
    }

    /** Ctrl-C stops the server, and the hook goes away again with it. */
    @Test
    void theShutdownHookIsRemovedOnStop() {
        server = new UndertowServer(new App(), 0);
        server.start();
        Thread registered = server.shutdownHookThread();
        assertThat(registered).as("a shutdown hook should be registered by default").isNotNull();

        server.stop();
        server = null;

        assertThat(Runtime.getRuntime().removeShutdownHook(registered))
                .as("starting a server per test must not accumulate shutdown hooks")
                .isFalse();
    }

    @Test
    void theShutdownHookCanBeTurnedOff() {
        server = new UndertowServer(new App(), 0).shutdownHook(false);
        server.start();

        assertThat(server.shutdownHookThread()).isNull();
    }

    /**
     * The virtual-thread recipe. Unlike on Tomcat, this does not disable the
     * drain — Undertow counts requests rather than shutting a pool down.
     */
    @Test
    void handlersCanRunOnVirtualThreads() throws Exception {
        this.app = new App()
                .get("/",
                        req -> WebResponse.text(
                                Thread.currentThread().isVirtual() ? "virtual" : "platform"))
                .server((a, port) -> new UndertowServer(a, port)
                        .executor(Executors.newVirtualThreadPerTaskExecutor()))
                .start(0);

        assertThat(get("/").body()).isEqualTo("virtual");
    }

    /** Two servers in one JVM: the deployment name must not collide. */
    @Test
    void twoServersCanRunAtOnce() throws Exception {
        server = new UndertowServer(new App().get("/", req -> WebResponse.text("first")), 0);
        server.start();
        UndertowServer second =
                new UndertowServer(new App().get("/", req -> WebResponse.text("second")), 0);
        second.start();
        try {
            assertThat(getFrom(server.port(), "/").body()).isEqualTo("first");
            assertThat(getFrom(second.port(), "/").body()).isEqualTo("second");
        } finally {
            second.stop();
        }
    }

    @Test
    void theRunningUndertowIsReachable() {
        server = new UndertowServer(new App(), 0);
        server.start();

        assertThat(server.undertow())
                .as("undertow() should hand out the running server")
                .isNotNull();
        assertThat(server.undertow().getListenerInfo())
                .as("the running server should have a listener bound")
                .isNotEmpty();
    }

    /**
     * A customizer that throws fails the start after the deployment is up. The
     * deployment used to stay up, so the App refused every registration after
     * it, as though it were still being served.
     */
    @Test
    void aStartThatFailsAfterDeployingOpensRegistrationAgain() {
        App app = new App();
        UndertowServer failing = new UndertowServer(app, 0)
                .customizeBuilder(builder -> {
                    throw new IllegalArgumentException("bad setting");
                });

        assertThatThrownBy(failing::start)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to start Undertow")
                .hasRootCauseMessage("bad setting");
        assertThatCode(() -> app.get("/", req -> WebResponse.text("registered")))
                .as("the failed start undeployed, so registration is open again")
                .doesNotThrowAnyException();
    }

    /** Jetty and Tomcat take "" as the root, and Undertow's path handler refused it. */
    @Test
    void anEmptyContextPathIsTheRoot() throws Exception {
        this.app = new App().get("/hello", req -> WebResponse.text("root"))
                .server((a, port) -> new UndertowServer(a, port).contextPath(""))
                .start(0);

        assertThat(get("/hello").body()).isEqualTo("root");
    }

    /**
     * A start that fails leaves nothing behind. Were the half-started Undertow
     * left as it is, it would still hold the port when the retry came, so this
     * asserts a third server binds the port the second one could not.
     */
    @Test
    void aFailedStartDoesNotHoldThePort() throws Exception {
        server = new UndertowServer(new App().get("/", req -> WebResponse.text("first")), 0);
        server.start();
        int taken = server.port();

        App refused = new App();
        UndertowServer second = new UndertowServer(refused, taken);
        assertThatThrownBy(second::start)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to start Undertow on port " + taken);
        assertThatCode(() -> refused.get("/", req -> WebResponse.text("second")))
                .as("a start that failed never served, so registration stays open")
                .doesNotThrowAnyException();

        server.stop();
        server = null;

        UndertowServer third = new UndertowServer(
                new App().get("/", req -> WebResponse.text("third")), taken);
        third.start();
        try {
            assertThat(getFrom(third.port(), "/").body()).isEqualTo("third");
        } finally {
            third.stop();
        }
    }

    /**
     * The servlet is initialized while Undertow starts, and that is when it takes
     * the routes: registration closes then, whoever started the server, and
     * reopens once stopping has destroyed the servlet.
     */
    @Test
    void registrationClosesWhileTheServerServesTheApp() throws Exception {
        App served = new App().get("/", req -> WebResponse.text("ok"));
        server = new UndertowServer(served, 0);
        server.start();

        assertThatIllegalStateException()
                .isThrownBy(() -> served.get("/late", req -> WebResponse.text("late")));
        assertThat(getFrom(server.port(), "/").body()).isEqualTo("ok");

        server.stop();
        server = null;
        assertThatCode(() -> served.get("/late", req -> WebResponse.text("late")))
                .doesNotThrowAnyException();
    }

    private HttpResponse<String> get(String path) throws IOException, InterruptedException {
        return getFrom(app.port(), path);
    }

    private HttpResponse<String> getFrom(int port, String path)
            throws IOException, InterruptedException {
        HttpRequest request = HttpRequest
                .newBuilder(URI.create("http://localhost:" + port + path))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    /**
     * Two frames of the framework stand between {@code HttpServlet.service} and a
     * handler, on this container as on Jetty. {@code CallStackDepthTest} in core
     * names them; here the point is that the container does not change the count.
     */
    @Test
    void aHandlerStandsOnTwoFramesOfTheFramework() throws Exception {
        AtomicReference<List<StackWalker.StackFrame>> captured = new AtomicReference<>();
        startOnUndertow(new App().get("/stack", req -> {
            captured.set(StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE)
                    .walk(frames -> frames.toList()));
            return WebResponse.text("ok");
        }));

        get("/stack");

        assertThat(captured.get().stream()
                .takeWhile(frame -> !frame.getClassName().equals("jakarta.servlet.http.HttpServlet"))
                .filter(frame -> frame.getClassName().startsWith("net.benelog.spidersilk."))
                .filter(frame -> !frame.getClassName().startsWith(UndertowServerTest.class.getName()))
                .map(frame -> frame.getClassName() + "." + frame.getMethodName()))
                .containsExactly("net.benelog.spidersilk.AppServlet.dispatch",
                        "net.benelog.spidersilk.AppServlet.service");
    }

    /** Sends a POST as written, with the headers given, and answers the whole response as text. */
    private String rawPost(String path, String contentType, String body) {
        return raw("POST " + path + " HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\nContent-Type: "
                + contentType + "\r\nContent-Length: " + body.getBytes(StandardCharsets.UTF_8).length
                + "\r\n\r\n" + body);
    }

    /** Sends a request exactly as written, which must close the connection, and answers the whole response as text. */
    private String raw(String request) {
        try (Socket socket = new Socket("localhost", app.port())) {
            socket.getOutputStream().write(request.getBytes(StandardCharsets.UTF_8));
            socket.getOutputStream().flush();
            return new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * A charset this JVM cannot decode, the empty one among them, is a 415 from
     * every read of the body, parameters and files included, and never a 500
     * or the container's own page. The header itself still reads.
     */
    @Test
    void aCharsetTheJvmCannotDecodeIsA415FromEveryRead() throws Exception {
        startOnUndertow(new App()
                .post("/contentType", req -> WebResponse.text(String.valueOf(req.contentType())))
                .post("/param", req -> WebResponse.text(String.valueOf(req.paramOrNull("a"))))
                .post("/params", req -> WebResponse.text(req.params("a").toString()))
                .post("/formParam", req -> WebResponse.text(String.valueOf(req.formParamOrNull("a"))))
                .post("/file", req -> WebResponse.text(String.valueOf(req.fileOrNull("f") != null)))
                .post("/files", req -> WebResponse.text(String.valueOf(req.files("f").size())))
                .post("/body", req -> WebResponse.text(req.body())));

        String form = "application/x-www-form-urlencoded; charset=nope";
        assertThat(rawPost("/contentType", form, "a=1")).startsWith("HTTP/1.1 200").endsWith(form);
        for (String path : List.of("/param", "/params", "/formParam", "/body")) {
            assertThat(rawPost(path, form, "a=1")).as(path).startsWith("HTTP/1.1 415")
                    .contains("Unsupported charset in Content-Type: nope");
            assertThat(rawPost(path, "application/x-www-form-urlencoded; charset=", "a=1")).as(path)
                    .startsWith("HTTP/1.1 415");
        }
        for (String path : List.of("/param", "/file", "/files")) {
            assertThat(rawPost(path, "multipart/form-data; boundary=X; charset=nope", "--X--\r\n")).as(path)
                    .startsWith("HTTP/1.1 415");
        }
        assertThat(rawPost("/body", "text/plain; charset=", "hi")).startsWith("HTTP/1.1 415")
                .contains("Unsupported charset in Content-Type");
        assertThat(rawPost("/body", "text/plain; charset=\"ISO-8859-1\"", "hi")).startsWith("HTTP/1.1 200");
    }

    /**
     * A query string this parser takes answers the parameter reads alike on
     * every server. Tomcat parsed it again for them, refused the empty name,
     * and blamed a form body on a request that had none.
     */
    @Test
    void aQueryStringWithAnEmptyNameReadsAlikeThroughEveryParameterRead() throws Exception {
        startOnUndertow(new App()
                .get("/query", req -> WebResponse.text("q=" + req.queryParams("a") + " p=" + req.params("a")
                        + " one=" + req.paramOrNull("a") + " form=" + req.formParams("a")))
                .post("/query", req -> WebResponse.text("q=" + req.queryParams("a") + " p=" + req.params("a"))));

        assertThat(get("/query?=a&a=b=c").body()).isEqualTo("q=[b=c] p=[b=c] one=b=c form=[]");
        String posted = rawPost("/query?=a&a=b=c", "application/x-www-form-urlencoded", "a=d");
        assertThat(posted).doesNotContain("Form body");
    }

    /**
     * A form body reads on POST, PUT, and PATCH, form-encoded or multipart, on
     * every server, and a form on DELETE is left unread on every server. Each
     * container gated the form by a set of methods of its own.
     */
    @Test
    void aFormBodyReadsOnPostPutAndPatchAlike() throws Exception {
        Handler echo = req -> WebResponse.text("a=" + req.paramOrNull("a") + " form=" + req.formParamOrNull("a"));
        startOnUndertow(new App().post("/form", echo).put("/form", echo).patch("/form", echo).delete("/form", echo));

        for (String method : List.of("POST", "PUT", "PATCH")) {
            assertThat(rawForm(method, "application/x-www-form-urlencoded", "a=1")).as(method)
                    .startsWith("HTTP/1.1 200").endsWith("a=1 form=1");
            assertThat(rawForm(method, "multipart/form-data; boundary=X",
                    "--X\r\nContent-Disposition: form-data; name=\"a\"\r\n\r\n1\r\n--X--\r\n")).as(method)
                    .startsWith("HTTP/1.1 200").endsWith("a=1 form=1");
        }
        assertThat(rawForm("DELETE", "application/x-www-form-urlencoded", "a=1"))
                .startsWith("HTTP/1.1 200").endsWith("a=null form=null");
    }

    private String rawForm(String method, String contentType, String body) {
        return raw(method + " /form HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\nContent-Type: "
                + contentType + "\r\nContent-Length: " + body.length() + "\r\n\r\n" + body);
    }

    /**
     * A multipart part whose Content-Disposition names no field is skipped by
     * the file reads. Undertow answers a null name for it, which was a 500.
     */
    @Test
    void aPartWithNoNameIsSkippedByTheFileReads() throws Exception {
        startOnUndertow(new App()
                .post("/files", req -> WebResponse.text("files=" + req.files("f").size()))
                .post("/fileOrNull", req -> WebResponse.text("file=" + (req.fileOrNull("f") != null)))
                .post("/file", req -> WebResponse.text("file=" + req.file("f").fileName())));

        String parts = "--B\r\nContent-Disposition: form-data\r\n\r\nnoname\r\n"
                + "--B\r\nContent-Disposition: form-data; name=\"t\"\r\n\r\nv\r\n";
        String type = "multipart/form-data; boundary=B";
        String withFile = parts + "--B\r\nContent-Disposition: form-data; name=\"f\"; filename=\"a.txt\"\r\n"
                + "Content-Type: text/plain\r\n\r\nhi\r\n--B--\r\n";

        assertThat(rawPost("/files", type, parts + "--B--\r\n")).startsWith("HTTP/1.1 200").endsWith("files=0");
        assertThat(rawPost("/fileOrNull", type, parts + "--B--\r\n")).startsWith("HTTP/1.1 200").endsWith("file=false");
        assertThat(rawPost("/file", type, parts + "--B--\r\n")).startsWith("HTTP/1.1 400");
        assertThat(rawPost("/files", type, withFile)).startsWith("HTTP/1.1 200").endsWith("files=1");
        assertThat(rawPost("/file", type, withFile)).startsWith("HTTP/1.1 200").endsWith("file=a.txt");
    }

    /**
     * An empty, {@code .}, or {@code ..} segment in a request path, literal or
     * percent-encoded, is the app's 400 on every server, through its status
     * page, and never reaches a variable. Undertow bound {@code /a//b} to
     * {@code ""} and {@code /files/../secret} to a tail of {@code ../secret},
     * Tomcat collapsed and resolved them, and Jetty answered {@code //} and
     * {@code %2e} with its own 400, which the status page never saw.
     */
    @Test
    void anEmptyOrDotSegmentInThePathIsA400() throws Exception {
        startOnUndertow(new App()
                .get("/files/{path*}", req -> WebResponse.text("tail=[" + req.pathParam("path") + "]"))
                .get("/a/{x}/b", req -> WebResponse.text("x=[" + req.pathParam("x") + "]"))
                .get("/decks/{id}", req -> WebResponse.text("deck=[" + req.pathParam("id") + "]"))
                .statusPage(HttpStatus.BAD_REQUEST, req -> WebResponse.text("bad path")));

        for (String path : List.of("/files//etc/passwd", "/a//b", "/files/../secret", "/files/%2e%2e/secret",
                "/files/.%2E/secret", "/a/./b", "/a/%2e/b", "/decks/.", "//decks/1", "/files/a/..")) {
            assertThat(rawGet(path)).as(path).startsWith("HTTP/1.1 400").endsWith("bad path");
        }
        assertThat(rawGet("/decks/1/")).endsWith("deck=[1]");
        assertThat(rawGet("/files/a/b.txt")).endsWith("tail=[a/b.txt]");
        assertThat(rawGet("/files/..a/.b")).endsWith("tail=[..a/.b]");
    }

    /** A path escape whose bytes are not UTF-8 is a 400 on every server, and a UTF-8 one still decodes. */
    @Test
    void aPathEscapeThatIsNotUtf8IsA400() throws Exception {
        startOnUndertow(new App().get("/hello/{name}", req -> WebResponse.text("Hello " + req.pathParam("name"))));

        assertThat(rawGet("/hello/a%FF")).startsWith("HTTP/1.1 400");
        assertThat(rawGet("/hello/a%C3")).startsWith("HTTP/1.1 400");
        assertThat(get("/hello/sp%C3%A4der").body()).isEqualTo("Hello späder");
    }

    /**
     * {@code OPTIONS *} answers 404, as on Jetty. Undertow's servlet path
     * matcher threw for it: a bare 500 and a stack trace logged at ERROR.
     */
    @Test
    void anAsteriskRequestTargetIsA404() throws Exception {
        startOnUndertow(new App().get("/", req -> WebResponse.text("root")));

        assertThat(raw("OPTIONS * HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n"))
                .startsWith("HTTP/1.1 404");
        assertThat(raw("GET http://localhost/ HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n"))
                .startsWith("HTTP/1.1 200").endsWith("root");
    }

    /** An IPv6 literal in the Host header keeps its brackets in host(), so an absolute URL built from it is valid. */
    @Test
    void anIpv6HostKeepsItsBrackets() throws Exception {
        startOnUndertow(new App().get("/host", req -> WebResponse.text(req.host())));

        assertThat(raw("GET /host HTTP/1.1\r\nHost: [::1]:9\r\nConnection: close\r\n\r\n")).endsWith("\r\n[::1]:9");
        assertThat(raw("GET /host HTTP/1.1\r\nHost: [::1]\r\nConnection: close\r\n\r\n")).endsWith("\r\n[::1]");
    }

    /** The session cookie is HttpOnly on every server, at the root and under a context path. */
    @Test
    void theSessionCookieIsHttpOnly() throws Exception {
        startOnUndertow(new App().get("/session", req -> {
            req.session().set("k", "v");
            return WebResponse.text("set");
        }));

        assertThat(get("/session").headers().allValues("Set-Cookie"))
                .anySatisfy(cookie -> assertThat(cookie).startsWith("JSESSIONID=").containsIgnoringCase("; HttpOnly"));
    }

    /** The session cookie under a context path is HttpOnly as well, with the context as its path. */
    @Test
    void theSessionCookieUnderAContextPathIsHttpOnly() throws Exception {
        app = new App()
                .get("/session", req -> {
                    req.session().set("k", "v");
                    return WebResponse.text("set");
                })
                .server((a, port) -> new UndertowServer(a, port).contextPath("/app"))
                .start(0);

        assertThat(get("/app/session").headers().allValues("Set-Cookie"))
                .anySatisfy(cookie -> assertThat(cookie).startsWith("JSESSIONID=")
                        .containsIgnoringCase("; Path=/app").containsIgnoringCase("; HttpOnly"));
    }

    /**
     * A cookie carries its SameSite attribute on every server: Lax by default,
     * and None when the cookie says so. Undertow dropped the attribute.
     */
    @Test
    void aCookieCarriesItsSameSiteAttribute() throws Exception {
        startOnUndertow(new App()
                .get("/default", req -> WebResponse.text("ok").cookie("a", "b"))
                .get("/timed", req -> WebResponse.text("ok").cookie("a", "b", Duration.ofMinutes(5)))
                .get("/expire", req -> WebResponse.text("ok").expireCookie("a"))
                .get("/none", req -> {
                    jakarta.servlet.http.Cookie cookie = new jakarta.servlet.http.Cookie("x", "y");
                    cookie.setPath("/");
                    cookie.setSecure(true);
                    cookie.setHttpOnly(true);
                    cookie.setAttribute("SameSite", "None");
                    cookie.setAttribute("Partitioned", "");
                    return WebResponse.text("ok").cookie(cookie);
                }));

        for (String path : List.of("/default", "/timed", "/expire")) {
            assertThat(get(path).headers().firstValue("Set-Cookie")).as(path).hasValueSatisfying(
                    cookie -> assertThat(cookie).containsIgnoringCase("; HttpOnly").contains("SameSite=Lax"));
        }
        assertThat(get("/none").headers().firstValue("Set-Cookie")).hasValueSatisfying(
                cookie -> assertThat(cookie).contains("SameSite=None").containsIgnoringCase("Secure")
                        .contains("Partitioned"));
    }

    /**
     * The session cookie is SameSite=Lax on every server, the attribute
     * {@code cookie(name, value)} sets, so a cross-site form POST does not
     * carry it. Each container sent it with no SameSite at all.
     */
    @Test
    void theSessionCookieIsSameSiteLax() {
        startOnUndertow(new App().get("/session", req -> {
            req.session().set("k", "v");
            return WebResponse.text("set");
        }));

        assertThat(sessionCookieLine(rawGet("/session"))).containsIgnoringCase("; HttpOnly").contains("SameSite=Lax");
    }

    /** An application states another SameSite for the session cookie through a customizer: Strict here. */
    @Test
    void aCustomizerStatesAnotherSameSiteForTheSessionCookie() {
        app = new App()
                .get("/session", req -> {
                    req.session().set("k", "v");
                    return WebResponse.text("set");
                })
                .server((a, port) -> new UndertowServer(a, port)
                        .customizeDeployment(info -> info.getServletSessionConfig().setAttribute("SameSite", "Strict")))
                .start(0);

        assertThat(sessionCookieLine(rawGet("/session"))).contains("SameSite=Strict").doesNotContain("SameSite=Lax");
    }

    /** SameSite=None, for a page embedded on another site, is stated the same way. */
    @Test
    void aCustomizerStatesSameSiteNoneForTheSessionCookie() {
        app = new App()
                .get("/session", req -> {
                    req.session().set("k", "v");
                    return WebResponse.text("set");
                })
                .server((a, port) -> new UndertowServer(a, port)
                        .customizeDeployment(info -> info.getServletSessionConfig().setAttribute("SameSite", "None")))
                .start(0);

        assertThat(sessionCookieLine(rawGet("/session"))).contains("SameSite=None").doesNotContain("SameSite=Lax");
    }

    /** The one Set-Cookie line of a raw response that sets the session cookie. */
    private static String sessionCookieLine(String response) {
        return response.lines()
                .filter(line -> line.regionMatches(true, 0, "Set-Cookie: JSESSIONID=", 0, 23))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no session cookie in " + response));
    }

    /**
     * The default multipart configuration caps a file and a whole request at
     * 10MB on every server, and an upload over it is a 413 through every read
     * of the form, as a limit the application configured is. A file under the
     * cap is read. The default used to have no cap at all.
     */
    @Test
    void anUploadOverTheDefaultTenMegabytesIsA413() throws Exception {
        startOnUndertow(new App()
                .post("/file", req -> WebResponse.text(req.file("csv").size() + " bytes"))
                .post("/fileOrNull", req -> WebResponse.text(req.fileOrNull("csv") == null ? "none" : "one"))
                .post("/files", req -> WebResponse.text(req.files("csv").size() + " files"))
                .post("/param", req -> WebResponse.text(String.valueOf(req.paramOrNull("a"))))
                .post("/params", req -> WebResponse.text(req.params("a").toString()))
                .post("/formParam", req -> WebResponse.text(String.valueOf(req.formParamOrNull("a")))));
        int tenMegabytes = 10 * 1024 * 1024;

        assertThat(uploadOf("/file", tenMegabytes - 1024).body()).isEqualTo((tenMegabytes - 1024) + " bytes");
        for (String path : List.of("/file", "/fileOrNull", "/files", "/param", "/params", "/formParam")) {
            assertThat(statusLineOfUnsentUpload(path, tenMegabytes + 1))
                    .as("a file one byte over the default, through " + path)
                    .startsWith("HTTP/1.1 413");
        }
        assertThat(statusLineOfUnsentUpload("/files", tenMegabytes / 2, tenMegabytes / 2))
                .as("two files each under the default whose request is over it")
                .startsWith("HTTP/1.1 413");
    }

    private static final String UPLOAD_PART_HEAD = """
            --spidersilkboundary\r
            Content-Disposition: form-data; name="csv"; filename="big.csv"\r
            Content-Type: text/csv\r
            \r
            """;

    /** A multipart body of one file part named "csv" per size given, each that many bytes long. */
    private HttpResponse<String> uploadOf(String path, int... sizes) throws Exception {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        for (int size : sizes) {
            body.writeBytes(UPLOAD_PART_HEAD.getBytes(StandardCharsets.US_ASCII));
            body.writeBytes(new byte[size]);
            body.writeBytes("\r\n".getBytes(StandardCharsets.US_ASCII));
        }
        body.writeBytes("--spidersilkboundary--\r\n".getBytes(StandardCharsets.US_ASCII));
        return sendOnItsOwnConnection(HttpRequest.newBuilder(URI.create("http://localhost:" + app.port() + path))
                .header("Content-Type", "multipart/form-data; boundary=spidersilkboundary")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                .build());
    }

    /** A context path given without its leading slash is mounted as if it had one, on every server. */
    @Test
    void aContextPathWithoutItsLeadingSlashIsMountedUnderIt() throws Exception {
        app = new App()
                .get("/", req -> WebResponse.text("root"))
                .server((a, port) -> new UndertowServer(a, port).contextPath("app"))
                .start(0);

        assertThat(get("/app/").body()).isEqualTo("root");
        assertThat(get("/").statusCode()).isEqualTo(404);
    }

    /** An Error thrown by the request logger leaves the finished answer as it was, not the container's 500. */
    @Test
    void anErrorFromTheRequestLoggerLeavesTheAnswer() throws Exception {
        startOnUndertow(new App()
                .requestLogger((req, completion) -> {
                    throw new AssertionError("logger assertion");
                })
                .get("/", req -> WebResponse.text("ok"))
                .get("/redirect", req -> WebResponse.redirect("/")));

        HttpResponse<String> response = get("/");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("ok");
        assertThat(rawGet("/redirect")).startsWith("HTTP/1.1 302").containsIgnoringCase("Location: /\r\n");
    }

    /** Under gzip, what a streamed writer flushed reaches the client, decodable, before the writer returns. */
    @Test
    void aFlushUnderGzipDeliversWhatWasWritten() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        startOnUndertow(new App().gzip().get("/log", req -> WebResponse.stream("text/plain; charset=UTF-8", out -> {
            out.write("first chunk\n".getBytes(StandardCharsets.UTF_8));
            out.flush();
            release.await(5, TimeUnit.SECONDS);
            out.write("second chunk\n".getBytes(StandardCharsets.UTF_8));
        })));

        HttpResponse<InputStream> response = client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + app.port() + "/log"))
                        .header("Accept-Encoding", "gzip").build(),
                HttpResponse.BodyHandlers.ofInputStream());
        assertThat(response.headers().firstValue("Content-Encoding")).hasValue("gzip");
        try (InputStream body = new GZIPInputStream(response.body())) {
            byte[] first = CompletableFuture.supplyAsync(() -> {
                try {
                    return body.readNBytes("first chunk\n".length());
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }).get(3, TimeUnit.SECONDS);
            assertThat(new String(first, StandardCharsets.UTF_8)).isEqualTo("first chunk\n");
            release.countDown();
            assertThat(new String(body.readAllBytes(), StandardCharsets.UTF_8)).isEqualTo("second chunk\n");
        } finally {
            release.countDown();
        }
    }

    /**
     * A body over 2MB reaches the handler, through bodyStream() and through
     * body() under raised body limits, and so does an upload over 2MB.
     * Undertow's own default refused all three with a bare 413.
     */
    @Test
    void aBodyOverTwoMegabytesReachesTheHandler() throws Exception {
        startOnUndertow(new App()
                .bodyLimits(BodyLimits.defaults().maxBytes(8 * 1024 * 1024))
                .post("/stream", req -> WebResponse.text(
                        req.bodyStream().transferTo(OutputStream.nullOutputStream()) + ""))
                .post("/body", req -> WebResponse.text(req.body().length() + ""))
                .post("/up", req -> WebResponse.text(req.file("file").size() + "")));
        String body = "a".repeat(3 * 1024 * 1024);

        for (boolean chunked : List.of(false, true)) {
            assertThat(postBody("/stream", body, chunked).body()).as("chunked " + chunked).isEqualTo("3145728");
            assertThat(postBody("/body", body, chunked).body()).as("chunked " + chunked).isEqualTo("3145728");
        }
        HttpResponse<String> upload = client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + app.port() + "/up"))
                .header("Content-Type", "multipart/form-data; boundary=X")
                .POST(HttpRequest.BodyPublishers.ofString("--X\r\nContent-Disposition: form-data; name=\"file\"; filename=\"a.txt\""
                        + "\r\nContent-Type: text/plain\r\n\r\n" + body + "\r\n--X--\r\n")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(upload.body()).isEqualTo("3145728");
    }

    /**
     * A handler blocked on something other than I/O holds the stop no longer
     * than the stop timeout. Undertow waited for its worker with no limit, so
     * the stop lasted as long as the handler did.
     */
    @Test
    void aHandlerBlockedOnOtherWorkDelaysTheStopNoLongerThanTheStopTimeout() throws Exception {
        CountDownLatch handlerEntered = new CountDownLatch(1);
        this.app = new App()
                .server((a, port) -> new UndertowServer(a, port).stopTimeout(Duration.ofSeconds(1)))
                .get("/slow", req -> {
                    handlerEntered.countDown();
                    Thread.sleep(15_000);
                    return WebResponse.text("finished");
                })
                .start(0);
        var _ = client.sendAsync(HttpRequest.newBuilder(URI.create("http://localhost:" + app.port() + "/slow")).build(),
                HttpResponse.BodyHandlers.discarding());
        assertThat(handlerEntered.await(2, TimeUnit.SECONDS)).as("the handler never started").isTrue();

        long startedAt = System.nanoTime();
        app.stop();
        app = null;
        long millis = (System.nanoTime() - startedAt) / 1_000_000;

        assertThat(millis).as("the stop should end with its one-second timeout").isLessThan(4_000);
    }

    /**
     * A client that sends the headers and then stalls mid-body does not hold a
     * worker for good: the read timeout closes the connection and the read
     * fails. The default is 30 seconds, and a builder customizer replaces it.
     */
    @Test
    void aClientThatStallsMidBodyIsCutOffByTheReadTimeout() throws Exception {
        CountDownLatch readFailed = new CountDownLatch(1);
        this.app = new App()
                .server((a, port) -> new UndertowServer(a, port)
                        .customizeBuilder(builder -> builder.setSocketOption(Options.READ_TIMEOUT, 500)))
                .post("/echo", req -> {
                    try {
                        return WebResponse.text(req.body());
                    } catch (RuntimeException e) {
                        // Undertow's servlet stream fails the read with an IOException, or, when
                        // the connection closes under it, a NullPointerException of its own.
                        readFailed.countDown();
                        throw e;
                    }
                })
                .start(0);

        try (Socket socket = new Socket("localhost", app.port())) {
            socket.getOutputStream().write(("POST /echo HTTP/1.1\r\nHost: localhost\r\n"
                    + "Content-Length: 100\r\n\r\nhello").getBytes(StandardCharsets.UTF_8));
            socket.getOutputStream().flush();

            assertThat(readFailed.await(5, TimeUnit.SECONDS)).as("the stalled read should fail").isTrue();
        }
    }

    /**
     * A client that stops reading the response does not hold a worker for
     * good either: the write timeout closes the connection and the stream ends.
     * An SSE stream that keeps sending to a client that reads is not cut off.
     */
    @Test
    void aClientThatStopsReadingIsCutOffByTheWriteTimeout() throws Exception {
        CountDownLatch streamEnded = new CountDownLatch(1);
        String event = "x".repeat(64 * 1024);
        this.app = new App()
                .server((a, port) -> new UndertowServer(a, port)
                        .customizeBuilder(builder -> builder
                                .setSocketOption(Options.READ_TIMEOUT, 500)
                                .setSocketOption(Options.WRITE_TIMEOUT, 500)))
                .get("/flood", req -> WebResponse.sse(stream -> {
                    try {
                        while (stream.isOpen()) {
                            stream.send(event);
                        }
                    } finally {
                        streamEnded.countDown();
                    }
                }))
                .get("/ticks", req -> WebResponse.sse(stream -> {
                    for (int i = 0; i < 8; i++) {
                        stream.send("tick " + i);
                        Thread.sleep(200);
                    }
                }))
                .start(0);

        assertThat(get("/ticks").body()).as("a stream longer than both timeouts").contains("tick 7");
        try (Socket socket = new Socket()) {
            socket.setReceiveBufferSize(4096);
            socket.connect(new InetSocketAddress("localhost", app.port()));
            socket.getOutputStream().write("GET /flood HTTP/1.1\r\nHost: localhost\r\n\r\n"
                    .getBytes(StandardCharsets.UTF_8));
            socket.getOutputStream().flush();

            assertThat(streamEnded.await(5, TimeUnit.SECONDS)).as("the blocked write should fail").isTrue();
        }
    }

    /**
     * A start that fails while the deployment starts, after AppServlet was
     * initialized, opens the App's registration again. Undertow destroys the
     * servlets only of a deployment that finished starting.
     */
    @Test
    void aStartThatFailsWhileTheDeploymentStartsOpensRegistrationAgain() {
        App app = new App();
        UndertowServer failing = new UndertowServer(app, 0)
                .customizeDeployment(info -> info.addServlet(Servlets
                        .servlet("broken", HttpServlet.class, new ImmediateInstanceFactory<>(new HttpServlet() {
                            @Override
                            public void init() {
                                throw new IllegalStateException("broken servlet");
                            }
                        }))
                        .addMapping("/broken")
                        .setLoadOnStartup(5)));

        assertThatThrownBy(failing::start)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to start Undertow");
        assertThatCode(() -> app.get("/", req -> WebResponse.text("registered")))
                .as("the failed start destroyed AppServlet, so registration is open again")
                .doesNotThrowAnyException();
    }

    /**
     * The session cookie is Secure when the request that made the session is
     * secure, here by a proxy's X-Forwarded-Proto, and not over plain HTTP.
     */
    @Test
    void theSessionCookieIsSecureOverHttps() throws Exception {
        this.app = new App()
                .server((a, port) -> new UndertowServer(a, port)
                        .customizeDeployment(info -> info.addInitialHandlerChainWrapper(ProxyPeerAddressHandler::new)))
                .get("/session", req -> {
                    req.session().set("k", "v");
                    return WebResponse.text("set");
                })
                .start(0);

        HttpResponse<String> secure = client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + app.port() + "/session"))
                .header("X-Forwarded-Proto", "https").build(), HttpResponse.BodyHandlers.ofString());
        assertThat(secure.headers().allValues("Set-Cookie"))
                .anySatisfy(cookie -> assertThat(cookie).startsWith("JSESSIONID=").containsIgnoringCase("; Secure"));
        assertThat(get("/session").headers().allValues("Set-Cookie"))
                .anySatisfy(cookie -> assertThat(cookie).startsWith("JSESSIONID=").doesNotContainIgnoringCase("Secure"));
    }

    /** A session is found by its cookie only, as on Jetty: a ";jsessionid=" in the URL does not reach it. */
    @Test
    void aSessionIdInTheUrlIsIgnored() throws Exception {
        startOnUndertow(new App()
                .get("/set", req -> {
                    req.session().set("k", "v");
                    return WebResponse.text("set");
                })
                .get("/read", req -> WebResponse.text(String.valueOf(req.session().<String>get("k")))));

        String cookie = get("/set").headers().allValues("Set-Cookie").stream()
                .filter(value -> value.startsWith("JSESSIONID="))
                .findFirst().orElseThrow();
        String id = cookie.substring("JSESSIONID=".length(), cookie.indexOf(';'));

        assertThat(client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + app.port() + "/read"))
                .header("Cookie", "JSESSIONID=" + id).build(), HttpResponse.BodyHandlers.ofString()).body())
                .isEqualTo("v");
        assertThat(get("/read;jsessionid=" + id).body()).isEqualTo("null");
    }

    /**
     * An encoded NUL or backslash in the path is a 400, as on Jetty and Tomcat.
     * Undertow decoded %00 into the path variable, and left %5C undecoded, so
     * that a%5Cb and a%255Cb read as one value.
     */
    @Test
    void anEncodedNulOrBackslashInThePathIsA400() throws Exception {
        startOnUndertow(new App().get("/tail/{v}", req -> WebResponse.text(req.pathParam("v"))));

        for (String path : List.of("/tail/a%00b", "/tail/a%5Cb", "/tail/a%5cb")) {
            assertThat(rawGet(path)).as(path).startsWith("HTTP/1.1 400");
        }
        assertThat(get("/tail/a%255Cb").body()).isEqualTo("a%5Cb");
        assertThat(get("/tail/a%2500b").body()).isEqualTo("a%00b");
    }
}
