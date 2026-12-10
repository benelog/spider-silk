package net.benelog.spidersilk.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPInputStream;

import jakarta.servlet.MultipartConfigElement;

import org.eclipse.jetty.http.HttpCookie;
import org.eclipse.jetty.util.VirtualThreads;
import org.eclipse.jetty.util.thread.QueuedThreadPool;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import net.benelog.spidersilk.App;
import net.benelog.spidersilk.BodyLimits;
import net.benelog.spidersilk.Handler;
import net.benelog.spidersilk.HttpException;
import net.benelog.spidersilk.HttpStatus;
import net.benelog.spidersilk.WebResponse;
import net.benelog.silkjson.JsonReader;

class JettyServerTest {

    private static final JsonReader<String> NAME = JsonReader.object(object -> object.getString("name"));

    private final HttpClient client = HttpClient.newHttpClient();
    private App app;

    @AfterEach
    void stopApp() {
        if (app != null) {
            app.stop();
        }
    }

    @Test
    void servesRoutesOverHttp() throws Exception {
        app = new App()
                .get("/hello/{name}", req -> WebResponse.text("Hello " + req.pathParam("name")))
                .start(0);

        HttpResponse<String> response = get("/hello/spider");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("Hello spider");
    }

    /**
     * The same form limits on every server: a thousand parts, text fields
     * included, and 8KB of headers per part. Tomcat's own defaults were 50
     * parts and 512 bytes, and refused an ordinary form with a meaningless 413.
     */
    @Test
    void aFormOfManyFieldsOrALongFileNameIsTakenAsOnEveryServer() throws Exception {
        start(new App().post("/up", req ->
                WebResponse.text(req.params("f").size() + " " + req.files("file").size())));

        assertThat(multipart(fields(60) + file("a.txt")).body()).isEqualTo("60 1");
        assertThat(multipart(file("n".repeat(600) + ".txt")).body()).isEqualTo("0 1");
        assertThat(multipart(fields(1001)).statusCode()).isEqualTo(413);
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

    /**
     * With multipart turned off, a parameter read of a multipart request goes
     * to getParameter, as on Tomcat and Undertow. Jetty reported the missing
     * configuration the way it reports an upload over its limits, a 413.
     */
    @Test
    void withMultipartOffAQueryParameterOfAMultipartRequestStillReads() throws Exception {
        app = new App()
                .server((a, port) -> new JettyServer(a, port).multipart(null))
                .post("/up", req -> WebResponse.text(req.param("page")))
                .start(0);

        HttpResponse<String> response = client.send(HttpRequest.newBuilder(
                        URI.create("http://localhost:" + app.port() + "/up?page=2"))
                .header("Content-Type", "multipart/form-data; boundary=X")
                .POST(HttpRequest.BodyPublishers.ofString(fields(1) + "--X--\r\n")).build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("2");
    }

    private void start(App configured) {
        app = configured.start(0);
    }

    /** The tail of a wildcard route reaches the handler with its slashes intact. */
    @Test
    void aNamedTailCarriesTheRestOfThePath() throws Exception {
        app = new App()
                .get("/files/{path*}", req -> WebResponse.text("file " + req.pathParam("path")))
                .start(0);

        assertThat(get("/files/docs/2026/report.pdf").body())
                .isEqualTo("file docs/2026/report.pdf");
        assertThat(get("/files").body()).isEqualTo("file ");
    }

    @Test
    void pickedPortIsReadable() {
        app = new App().start(0);

        assertThat(app.port()).as("port 0 should be replaced by the bound port").isPositive();
    }

    @Test
    void unmatchedPathFallsBackToNotFound() throws Exception {
        app = new App().start(0);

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
        app = new App().gzip()
                .get("/export", req -> WebResponse.stream("text/csv; charset=UTF-8",
                        out -> out.write(csv.getBytes(StandardCharsets.UTF_8))))
                .start(0);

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
        app = failingStreams().start(0);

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
        app = failingStreams().start(0);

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

    /** Sessions are on by default, so flash works without any extra configuration. */
    @Test
    void sessionsAreEnabledByDefault() throws Exception {
        app = new App()
                .get("/flash", req -> {
                    req.flash("message", "saved");
                    return WebResponse.text("ok");
                })
                .start(0);

        assertThat(get("/flash").statusCode()).isEqualTo(200);
    }

    /**
     * A request attribute is the container's own request attribute, so a value
     * written before routing reaches the handler, a status page, and a response
     * filter on Jetty too, each of which holds a WebRequest of its own.
     */
    @Test
    void aRequestAttributeReachesEveryStageOfTheRequest() throws Exception {
        start(new App()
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
     * status it fills, on Jetty as on the others: the router's 404 and 405, the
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
        start(configured);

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
        app = new App()
                .post("/upload", req -> WebResponse.text(req.file("csv").text()))
                .start(0);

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
        app = new App()
                .post("/upload", req -> {
                    req.files("csv").get(1).writeTo(saved);
                    return WebResponse.text(
                            req.files("csv").size() + " " + req.file("csv").fileName());
                })
                .start(0);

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
                .server((a, port) -> new JettyServer(a, port).multipart(tenBytes))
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
     * A query string that will not decode is a 400 through the merged readers
     * too. Jetty's own parser fails on it differently, so this is the claim
     * that core decodes the query string before the container does.
     */
    @Test
    void aMalformedQueryStringIsA400ThroughParamAndParams() {
        app = new App()
                .get("/param", req -> WebResponse.text(req.param("q")))
                .get("/params", req -> WebResponse.text(req.params("q").toString()))
                .get("/paramOrNull", req -> WebResponse.text(String.valueOf(req.paramOrNull("q"))))
                .start(0);

        for (String path : List.of("/param", "/params", "/paramOrNull")) {
            String response = rawGet(path + "?q=%zz");

            assertThat(response).as(path).startsWith("HTTP/1.1 400");
            assertThat(response).as(path).contains("Query string is not valid URL encoding");
        }
    }

    /**
     * A character outside the BMP sent as raw UTF-8 in the query string reads
     * as itself. Decoding one char at a time split its surrogate pair, and each
     * half became a '?'.
     */
    @Test
    void aRawSupplementaryCharacterInTheQueryStringReadsAsItself() {
        start(new App().get("/q", req -> WebResponse.text(req.queryParam("q") + "|" + req.param("q"))));

        assertThat(raw("GET /q?q=😀+x HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n"))
                .startsWith("HTTP/1.1 200")
                .endsWith("😀 x|😀 x");
    }

    /** Decoding the query string first leaves a form body to the container, as before. */
    @Test
    void aFormBodyIsStillReadThroughParam() throws Exception {
        app = new App()
                .post("/submit", req -> WebResponse.text(req.param("name") + " " + req.params("tag")))
                .start(0);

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
                .server((a, port) -> new JettyServer(a, port).multipart(tenBytes))
                .start(0);

        for (String path : List.of("/param", "/params", "/formParam")) {
            assertThat(form(path, "a=%zz").statusCode())
                    .as("a form field whose escape will not decode, through " + path)
                    .isEqualTo(400);
            assertThat(multipart(path, "front,back is more than ten bytes\r\n--spidersilkboundary--\r\n")
                    .statusCode())
                    .as("a part over maxFileSize, through " + path)
                    .isEqualTo(413);
            assertThat(multipart(path, "front,back").statusCode())
                    .as("a multipart body cut off before its closing boundary, through " + path)
                    .isEqualTo(400);
        }

        // Jetty takes 200,000 bytes of form, and names no size refusal the servlet API defines.
        // Jetty refuses on the declared length once the first byte of the body arrives.
        assertThat(statusLineOfPartialPost("/param", "application/x-www-form-urlencoded", 300_002, "a"))
                .as("a form body over the container's limit")
                .startsWith("HTTP/1.1 400");
    }

    private HttpResponse<String> form(String path, String body) throws Exception {
        return sendOnItsOwnConnection(HttpRequest.newBuilder(URI.create("http://localhost:" + app.port() + path))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build());
    }

    /**
     * Declares a body of {@code contentLength} bytes, sends only the start of
     * it, and returns the status line. A server that refuses a body for its
     * size closes the connection without reading the rest, and a client still
     * writing then fails with a broken pipe before it reads the answer.
     */
    private String statusLineOfPartialPost(String path, String contentType, int contentLength, String start)
            throws IOException {
        String request = "POST " + path + " HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n"
                + "Content-Type: " + contentType + "\r\nContent-Length: " + contentLength + "\r\n\r\n" + start;
        try (Socket socket = new Socket("localhost", app.port())) {
            socket.setSoTimeout(10_000);
            socket.getOutputStream().write(request.getBytes(StandardCharsets.US_ASCII));
            socket.getOutputStream().flush();
            return new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII))
                    .readLine();
        }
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

    /**
     * A form body is read once, as fields or as bytes. The container parses the
     * form by reading the body, so the stream answers nothing after a parameter
     * read rather than throwing, and a body read as bytes first leaves no fields.
     * {@code TestRequest} answers both orders the same way.
     */
    @Test
    void aFormBodyIsReadAsFieldsOrAsBytesNotBoth() throws Exception {
        app = new App()
                .post("/fields-first", req -> WebResponse.text(
                        req.param("name") + "|" + bytesOf(req.bodyStream())))
                .post("/bytes-first", req -> WebResponse.text(
                        bytesOf(req.bodyStream()) + "|" + req.formParamOrNull("name")))
                .start(0);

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
        app = new App()
                .beforeRoute(req -> {
                    req.body();
                    return null;
                })
                .post("/text-twice", req -> WebResponse.text(req.body() + "|" + req.body()))
                .post("/text-then-bytes", req -> WebResponse.text(bytesOf(req.bodyStream())))
                .start(0);

        assertThat(postForm("/text-twice").body()).isEqualTo("name=English|name=English");
        assertThat(postForm("/text-then-bytes").statusCode()).isEqualTo(500);
    }

    /**
     * The body limits are the framework's, counted in bytes as the body arrives,
     * so they hold on Jetty as they do on any server: a body at the limit is
     * read, one byte over is a 413 whether or not it declared its length, and a
     * refused body stays refused rather than handing on what is left of it.
     */
    @Test
    void theBodyLimitsHoldOnJetty() throws Exception {
        app = new App()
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
                .post("/ndjson", req -> WebResponse.text(req.bodyNdjson(NAME).count() + "")).start(0);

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
    void theNdjsonLineLimitHoldsOnJetty() throws Exception {
        app = new App()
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
                .post("/ndjson", req -> WebResponse.text(req.bodyNdjson(NAME).count() + "")).start(0);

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

    @Test
    void customizersReachTheRealJettyObjects() throws Exception {
        JettyServer jetty = new JettyServer(new App().get("/", req -> WebResponse.text("ok")), 0)
                .customizeHttpConfiguration(http -> http.setSendServerVersion(false))
                .customizeServer(server -> server.setAttribute("customized", true));
        jetty.start();
        try {
            HttpResponse<String> response = client.send(
                    HttpRequest.newBuilder(URI.create("http://localhost:" + jetty.port() + "/"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());

            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.headers().firstValue("Server"))
                    .as("Server header should be suppressed by the HttpConfiguration customizer")
                    .isEmpty();
            assertThat(jetty.jetty().getAttribute("customized"))
                    .as("the Server customizer should have run against the real Server")
                    .isEqualTo(true);
        } finally {
            jetty.stop();
        }
    }

    /** Graceful shutdown: a request already running is finished, not dropped. */
    @Test
    void stopWaitsForARequestInFlight() throws Exception {
        CountDownLatch handlerEntered = new CountDownLatch(1);
        app = new App().get("/slow", req -> {
            handlerEntered.countDown();
            Thread.sleep(300);
            return WebResponse.text("finished");
        }).start(0);

        String url = "http://localhost:" + app.port() + "/slow";
        CompletableFuture<HttpResponse<String>> inFlight = client.sendAsync(
                HttpRequest.newBuilder(URI.create(url)).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(handlerEntered.await(2, TimeUnit.SECONDS))
                .as("the handler never started")
                .isTrue();

        app.stop();

        HttpResponse<String> response = inFlight.get(2, TimeUnit.SECONDS);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("finished");
    }

    @Test
    void gracefulShutdownIsOnByDefault() {
        JettyServer jetty = new JettyServer(new App(), 0);
        jetty.start();
        try {
            assertThat(jetty.jetty().getStopTimeout())
                    .isEqualTo(JettyServer.DEFAULT_STOP_TIMEOUT.toMillis());
        } finally {
            jetty.stop();
        }
    }

    /** A suite that starts a server per test would rather not wait for the drain. */
    @Test
    void aZeroStopTimeoutTurnsGracefulShutdownOff() {
        JettyServer jetty = new JettyServer(new App(), 0).stopTimeout(Duration.ZERO);
        jetty.start();
        try {
            assertThat(jetty.jetty().getStopTimeout()).isEqualTo(0);
        } finally {
            jetty.stop();
        }
    }

    /** Customizers run last, so they can still overrule a setting method. */
    @Test
    void customizeServerOverrulesTheStopTimeout() {
        JettyServer jetty = new JettyServer(new App(), 0)
                .stopTimeout(Duration.ofSeconds(2))
                .customizeServer(server -> server.setStopTimeout(7_000));
        jetty.start();
        try {
            assertThat(jetty.jetty().getStopTimeout()).isEqualTo(7_000);
        } finally {
            jetty.stop();
        }
    }

    /** Ctrl-C stops the server: Jetty's own hook, one per JVM rather than one per server. */
    @Test
    void aShutdownHookIsRegisteredByDefault() {
        JettyServer jetty = new JettyServer(new App(), 0);
        jetty.start();
        try {
            assertThat(jetty.jetty().getStopAtShutdown()).isTrue();
        } finally {
            jetty.stop();
        }
    }

    @Test
    void theShutdownHookCanBeTurnedOff() {
        JettyServer jetty = new JettyServer(new App(), 0).shutdownHook(false);
        jetty.start();
        try {
            assertThat(jetty.jetty().getStopAtShutdown()).isFalse();
        } finally {
            jetty.stop();
        }
    }

    /** An idle keep-alive connection must not hold the stop timeout hostage. */
    @Test
    void anIdleConnectionDoesNotDelayTheStop() throws Exception {
        app = new App().get("/", req -> WebResponse.text("ok")).start(0);
        assertThat(get("/").statusCode()).isEqualTo(200); // leaves a keep-alive connection behind

        long startedAt = System.nanoTime();
        app.stop();
        app = null;

        long millis = (System.nanoTime() - startedAt) / 1_000_000;
        assertThat(millis)
                .as("stopping with only an idle connection open")
                .isLessThan(1_000);
    }

    /**
     * The virtual-thread recipe: platform threads keep running the selectors,
     * handlers run on virtual ones. No API of our own — just a thread pool.
     */
    @Test
    void handlersCanRunOnVirtualThreads() throws Exception {
        QueuedThreadPool threadPool = new QueuedThreadPool();
        threadPool.setVirtualThreadsExecutor(VirtualThreads.getDefaultVirtualThreadsExecutor());
        app = new App()
                .get("/",
                        req -> WebResponse.text(
                                Thread.currentThread().isVirtual() ? "virtual" : "platform"))
                .server((a, port) -> new JettyServer(a, port).threadPool(threadPool))
                .start(0);

        assertThat(get("/").body()).isEqualTo("virtual");
    }

    @Test
    void anotherServerCanBePluggedIn() {
        RecordingServer recording = new RecordingServer();
        app = new App().server((a, port) -> recording).start(1234);

        assertThat(recording.started).isTrue();
        assertThat(app.port()).isEqualTo(1234);
    }

    /** {@code start()} hands the factory {@link App#DEFAULT_PORT}, whichever server it builds. */
    @Test
    void startWithNoPortHandsTheFactoryTheDefault() {
        RecordingServer recording = new RecordingServer();
        int[] given = {-1};
        app = new App().server((a, port) -> {
            given[0] = port;
            return recording;
        }).start();

        assertThat(given[0]).isEqualTo(App.DEFAULT_PORT).isEqualTo(8080);
    }

    /** The constructor's signature is the factory's, so the constructor reference is the whole factory. */
    @Test
    void theConstructorReferenceBindsThePortStartWasGiven() throws Exception {
        int free = freePort();
        app = new App()
                .get("/", req -> WebResponse.text("ok"))
                .server(JettyServer::new)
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
                .server((a, port) -> new JettyServer(a, port).sessions(false))
                .start(0);
        App second = new App()
                .get("/", req -> WebResponse.text("second"))
                .server((a, port) -> new JettyServer(a, port).sessions(false))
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
    void portBeforeStartIsRejected() {
        assertThatThrownBy(() -> new App().port()).isInstanceOf(IllegalStateException.class);
    }

    /**
     * A start that fails leaves nothing behind: no bound port, no threads. Were
     * the half-started server left as it is, the port would still be held when
     * the retry came and its pool threads would keep the JVM alive.
     */
    @Test
    void aFailedStartHoldsNeitherThePortNorItsThreads() throws Exception {
        JettyServer first = new JettyServer(new App().get("/", req -> WebResponse.text("first")), 0);
        first.start();
        int taken = first.port();

        QueuedThreadPool pool = new QueuedThreadPool();
        pool.setName("failed-start");
        JettyServer second = new JettyServer(new App(), taken).threadPool(pool);
        assertThatThrownBy(second::start)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to start Jetty on port " + taken);
        assertThat(threadNamesStartingWith("failed-start"))
                .as("the pool of a start that failed should be stopped, not left running")
                .isEmpty();

        first.stop();

        JettyServer third = new JettyServer(new App().get("/", req -> WebResponse.text("third")), taken);
        third.start();
        try {
            assertThat(getFrom(third.port(), "/").body()).isEqualTo("third");
        } finally {
            third.stop();
        }
    }

    /**
     * A start that fails late stops the thread pool the caller passed in but
     * leaves it able to start again, so a retry can hand the same pool over.
     * Destroying it, as the cleanup did, left a pool that refused to start.
     */
    @Test
    void aFailedStartLeavesTheCallersThreadPoolUsable() throws Exception {
        JettyServer first = new JettyServer(new App(), 0);
        first.start();
        QueuedThreadPool pool = new QueuedThreadPool();
        JettyServer second = new JettyServer(new App(), first.port()).threadPool(pool);
        assertThatThrownBy(second::start).isInstanceOf(IllegalStateException.class);
        first.stop();

        JettyServer retry = new JettyServer(new App().get("/", req -> WebResponse.text("retry")), 0)
                .threadPool(pool);
        retry.start();
        try {
            assertThat(getFrom(retry.port(), "/").body()).isEqualTo("retry");
        } finally {
            retry.stop();
        }
    }

    /**
     * A request that outlasts the stop timeout is dropped, and the stop returns
     * rather than throwing, as on Tomcat and Undertow, so cleanup written after
     * {@code app.stop()} still runs.
     */
    @Test
    void aRequestThatOutlastsTheStopTimeoutDoesNotFailTheStop() throws Exception {
        CountDownLatch handlerEntered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        app = new App()
                .get("/slow", req -> {
                    handlerEntered.countDown();
                    release.await(5, TimeUnit.SECONDS);
                    return WebResponse.text("late");
                })
                .server((a, port) -> new JettyServer(a, port).stopTimeout(Duration.ofMillis(200)))
                .start(0);
        CompletableFuture<HttpResponse<String>> dropped = client.sendAsync(
                HttpRequest.newBuilder(URI.create("http://localhost:" + app.port() + "/slow")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(handlerEntered.await(2, TimeUnit.SECONDS)).as("the handler never started").isTrue();

        try {
            App stopping = app;
            app = null;
            assertThatCode(stopping::stop).doesNotThrowAnyException();
        } finally {
            release.countDown();
        }
        dropped.handle((response, failure) -> null).get(5, TimeUnit.SECONDS);
    }

    /**
     * An upload still arriving when the stop begins is given the stop timeout
     * to finish. The drain used to shorten every connection's idle timeout to
     * a tenth of a second, which cut off a body that paused for longer.
     */
    @Test
    void aSlowUploadInFlightIsGivenTheStopTimeoutToFinish() throws Exception {
        CountDownLatch handlerEntered = new CountDownLatch(1);
        app = new App().post("/upload", req -> {
            handlerEntered.countDown();
            return WebResponse.text("read " + req.body().length());
        }).start(0);

        try (Socket socket = new Socket("localhost", app.port())) {
            OutputStream out = socket.getOutputStream();
            out.write(("POST /upload HTTP/1.1\r\nHost: localhost\r\nContent-Type: text/plain\r\n"
                    + "Content-Length: 10\r\n\r\nhello").getBytes(StandardCharsets.US_ASCII));
            out.flush();
            assertThat(handlerEntered.await(2, TimeUnit.SECONDS)).as("the handler never started").isTrue();

            App stopping = app;
            app = null;
            CompletableFuture<Void> stopped = CompletableFuture.runAsync(stopping::stop);
            Thread.sleep(500); // five times the idle connections' timeout
            out.write("world".getBytes(StandardCharsets.US_ASCII));
            out.flush();

            String response = new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            assertThat(response).startsWith("HTTP/1.1 200").endsWith("read 10");
            stopped.get(5, TimeUnit.SECONDS);
        }
    }

    /**
     * A session expires after thirty minutes with no request, as on Tomcat and
     * Undertow. Jetty's own default outside a webapp is never, and its default
     * cache does not evict, so every session stayed on the heap.
     */
    @Test
    void aSessionExpiresAfterThirtyMinutesOfInactivity() throws Exception {
        start(new App().get("/session", req -> {
            req.session().set("k", "v");
            return WebResponse.text(String.valueOf(req.raw().getSession().getMaxInactiveInterval()));
        }));

        assertThat(get("/session").body()).isEqualTo("1800");
    }

    private static List<String> threadNamesStartingWith(String prefix) {
        return Thread.getAllStackTraces().keySet().stream()
                .map(Thread::getName)
                .filter(name -> name.startsWith(prefix))
                .toList();
    }

    private HttpResponse<String> getFrom(int port, String path)
            throws IOException, InterruptedException {
        HttpRequest request = HttpRequest
                .newBuilder(URI.create("http://localhost:" + port + path))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String path) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest
                .newBuilder(URI.create("http://localhost:" + app.port() + path))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static final class RecordingServer implements WebServer {

        boolean started;

        @Override
        public void start() {
            started = true;
        }

        @Override
        public void stop() {
            started = false;
        }

        @Override
        public void join() {
        }

        @Override
        public int port() {
            return 1234;
        }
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
        start(new App()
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
        start(new App()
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
        start(new App().post("/form", echo).put("/form", echo).patch("/form", echo).delete("/form", echo));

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
     * An empty, {@code .}, or {@code ..} segment in a request path, literal or
     * percent-encoded, is the app's 400 on every server, through its status
     * page, and never reaches a variable. Undertow bound {@code /a//b} to
     * {@code ""} and {@code /files/../secret} to a tail of {@code ../secret},
     * Tomcat collapsed and resolved them, and Jetty answered {@code //} and
     * {@code %2e} with its own 400, which the status page never saw.
     */
    @Test
    void anEmptyOrDotSegmentInThePathIsA400() throws Exception {
        start(new App()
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

    /**
     * An encoded percent decodes to a percent on every server, and an encoded
     * slash is still a 400. Jetty refused {@code %25} as an ambiguous encoding.
     */
    @Test
    void anEncodedPercentDecodesAndAnEncodedSlashIsA400() throws Exception {
        start(new App().get("/one/{v}", req -> WebResponse.text(req.pathParam("v"))));

        assertThat(get("/one/100%25").body()).isEqualTo("100%");
        assertThat(get("/one/a%252Fb").body()).isEqualTo("a%2Fb");
        assertThat(rawGet("/one/a%2Fb")).startsWith("HTTP/1.1 400");
    }

    /** A path escape whose bytes are not UTF-8 is a 400 on every server, and a UTF-8 one still decodes. */
    @Test
    void aPathEscapeThatIsNotUtf8IsA400() throws Exception {
        start(new App().get("/hello/{name}", req -> WebResponse.text("Hello " + req.pathParam("name"))));

        assertThat(rawGet("/hello/a%FF")).startsWith("HTTP/1.1 400");
        assertThat(rawGet("/hello/a%C3")).startsWith("HTTP/1.1 400");
        assertThat(get("/hello/sp%C3%A4der").body()).isEqualTo("Hello späder");
    }

    /** An IPv6 literal in the Host header keeps its brackets in host(), so an absolute URL built from it is valid. */
    @Test
    void anIpv6HostKeepsItsBrackets() throws Exception {
        start(new App().get("/host", req -> WebResponse.text(req.host())));

        assertThat(raw("GET /host HTTP/1.1\r\nHost: [::1]:9\r\nConnection: close\r\n\r\n")).endsWith("\r\n[::1]:9");
        assertThat(raw("GET /host HTTP/1.1\r\nHost: [::1]\r\nConnection: close\r\n\r\n")).endsWith("\r\n[::1]");
    }

    /** The session cookie is HttpOnly on every server, at the root and under a context path. */
    @Test
    void theSessionCookieIsHttpOnly() throws Exception {
        start(new App().get("/session", req -> {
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
                .server((a, port) -> new JettyServer(a, port).contextPath("/app"))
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
        start(new App()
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
        start(new App().get("/session", req -> {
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
                .server((a, port) -> new JettyServer(a, port)
                        .customizeContext(context -> context.getSessionHandler().setSameSite(HttpCookie.SameSite.STRICT)))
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
                .server((a, port) -> new JettyServer(a, port)
                        .customizeContext(context -> context.getSessionHandler().setSameSite(HttpCookie.SameSite.NONE)))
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
        start(new App()
                .post("/file", req -> WebResponse.text(req.file("csv").size() + " bytes"))
                .post("/fileOrNull", req -> WebResponse.text(req.fileOrNull("csv") == null ? "none" : "one"))
                .post("/files", req -> WebResponse.text(req.files("csv").size() + " files"))
                .post("/param", req -> WebResponse.text(String.valueOf(req.paramOrNull("a"))))
                .post("/params", req -> WebResponse.text(req.params("a").toString()))
                .post("/formParam", req -> WebResponse.text(String.valueOf(req.formParamOrNull("a")))));
        int tenMegabytes = 10 * 1024 * 1024;

        assertThat(uploadOf("/file", tenMegabytes - 1024).body()).isEqualTo((tenMegabytes - 1024) + " bytes");
        for (String path : List.of("/file", "/fileOrNull", "/files", "/param", "/params", "/formParam")) {
            assertThat(uploadOf(path, tenMegabytes + 1).statusCode())
                    .as("a file one byte over the default, through " + path)
                    .isEqualTo(413);
        }
        assertThat(uploadOf("/files", tenMegabytes / 2, tenMegabytes / 2).statusCode())
                .as("two files each under the default whose request is over it")
                .isEqualTo(413);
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
                .server((a, port) -> new JettyServer(a, port).contextPath("app"))
                .start(0);

        assertThat(get("/app/").body()).isEqualTo("root");
        assertThat(get("/").statusCode()).isEqualTo(404);
    }

    /** An Error thrown by the request logger leaves the finished answer as it was, not the container's 500. */
    @Test
    void anErrorFromTheRequestLoggerLeavesTheAnswer() throws Exception {
        start(new App()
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
        start(new App().gzip().get("/log", req -> WebResponse.stream("text/plain; charset=UTF-8", out -> {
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
}
