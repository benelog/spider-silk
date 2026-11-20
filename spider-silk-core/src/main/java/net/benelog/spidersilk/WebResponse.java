package net.benelog.spidersilk;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import jakarta.servlet.http.Cookie;

import com.google.errorprone.annotations.CanIgnoreReturnValue;
import com.google.errorprone.annotations.CheckReturnValue;
import org.jspecify.annotations.Nullable;

import net.benelog.silkjson.JsonOutput;
import net.benelog.silkjson.JsonValue;
import net.benelog.silkjson.JsonWriter;

/**
 * The answer a {@link Handler} returns: a status, headers, cookies, and a body.
 *
 * <pre>{@code
 * app.get("/decks/{deckId}", req -> WebResponse.template("deck",
 *         Model.of("deck", service.deck(req.pathParamLong("deckId")))));
 *
 * app.post("/decks", req ->
 *         WebResponse.redirect("/decks/" + service.create(req.param("name")).id()));
 *
 * app.get("/api/decks", req -> WebResponse.json(service.decks(), Codecs::writeDecks));
 * }</pre>
 *
 * <p>A response is an immutable value. Every {@code with}-style method —
 * {@link #status(HttpStatus)}, {@link #header(String, String)}, {@link #cookie(String, String)} —
 * returns a new response rather than changing this one, which is what lets an
 * {@link AfterFilter} take a response and hand back a different one.
 *
 * <p>Every builder method therefore answers a new response, and a call whose
 * result is dropped changes nothing: {@code res.header("X-Trace", id); return res;}
 * sends no {@code X-Trace}. A filter returns what it built,
 * {@code return res.header("X-Trace", id);}. The class carries Error Prone's
 * {@link CheckReturnValue}, so Error Prone and IntelliJ flag a dropped result at
 * compile time.
 *
 * <p>The immutability covers the envelope and what is cheap to copy: the status,
 * the headers, the cookies, and the template model's entries. A cookie is copied
 * when it is added and again when {@link #cookies()} hands it out, and a
 * {@link Model} cannot be changed once built, so nothing a caller still holds
 * changes a response already made. A model value that is itself mutable is
 * still the object the caller passed. The
 * bytes of a {@link Bytes} body, the value of a {@link Json} one, and the writer
 * of a streamed one are handed over rather than copied, as their own
 * descriptions say.
 *
 * <p>The envelope is always the same; what differs between an HTML page, a JSON
 * document, a file download, and an SSE stream is the {@link Body}. That is a
 * sealed type, so {@link AppServlet} answers each kind exhaustively and an
 * application can pattern-match over one without a default case:
 *
 * <pre>{@code
 * String describe(WebResponse response) {
 *     return switch (response.body()) {
 *         case WebResponse.Empty ignored -> "no body";
 *         case WebResponse.Text text -> text.content();
 *         case WebResponse.Bytes bytes -> bytes.data().length + " bytes";
 *         case WebResponse.Json<?> json -> json.toJson();
 *         case WebResponse.Template template -> "template " + template.name();
 *         case WebResponse.Streamed ignored -> "a stream";
 *         case WebResponse.Sse ignored -> "an event stream";
 *         case WebResponse.Raw ignored -> "written by hand";
 *     };
 * }
 * }</pre>
 */
@CheckReturnValue
public final class WebResponse {

    /** The kinds of body a response can carry. Sealed, so the list is the whole list. */
    public sealed interface Body {
    }

    /** No body at all: a redirect, a 204, an OPTIONS answer, an error not yet filled in. */
    public record Empty() implements Body {
    }

    /**
     * Text written as UTF-8. HTML, plain text, and JSON all arrive here. A null
     * is refused where it is passed, inside the handler, where an exception
     * handler sees it; while the body was written it was a bare 500.
     */
    public record Text(String content) implements Body {

        public Text {
            Objects.requireNonNull(content, "content");
        }
    }

    /**
     * Bytes written as they are. The array is held, not copied — a download is
     * exactly the case where a second copy is what you were avoiding — so it
     * belongs to the response once handed over. Two bodies are equal only when
     * they hold the same array, which is the identity a held-not-copied array
     * has; nothing compares bodies by content.
     */
    @SuppressWarnings("ArrayRecordComponent")
    public record Bytes(byte[] data) implements Body {

        public Bytes {
            Objects.requireNonNull(data, "data");
        }
    }

    /**
     * A value and the writer that states it as JSON, written when the answer
     * goes out rather than when it is built. {@link AppServlet} writes it into
     * the thread's kept buffer once every filter has answered, while exception
     * handling still applies, so a writer that throws reaches
     * {@link App#exception} as a handler that throws does. It then sends that
     * buffer as it is, after a {@code Content-Length}, and hands it back: no
     * array the size of the document is allocated on the way to the client.
     *
     * <p>The buffer never leaves the servlet. A response held as a constant, or
     * kept by a filter, carries the value and the writer, and is written again
     * for each request it answers. The value is held, not copied, so it is read
     * as it stands when the answer is written: a list the handler changes after
     * returning it changes the answer.
     *
     * <p>{@link #toBytes()} and {@link #toJson()} write the document anew, for
     * a test or a filter that reads it.
     */
    public record Json<T>(T value, JsonWriter<T> writer) implements Body {

        public Json {
            Objects.requireNonNull(writer, "writer");
        }

        /** The document as UTF-8, written now, in an array of its own. */
        public byte[] toBytes() {
            return writer.toJsonBytes(value);
        }

        /** The document as text, written now. */
        public String toJson() {
            return writer.toJson(value);
        }

        /**
         * The document in the thread's kept buffer, for {@link AppServlet} to
         * send and release. A writer that throws, or leaves a container open,
         * has the buffer handed back before the failure goes on.
         */
        JsonOutput render() {
            JsonOutput out = JsonOutput.inMemory();
            try {
                writer.write(value, out);
                out.length(); // throws for a container left open, while the failure can still be answered
            } catch (Throwable failure) {
                out.release();
                throw failure;
            }
            return out;
        }
    }

    /**
     * A template and its model, rendered by the engine set through
     * {@link App#templates(TemplateRenderer)}. Rendering happens while the
     * handler's exception handling still applies, so a template that throws is
     * routed to {@link App#exception} like any other failure.
     *
     * <p>The model is a {@link Model}, which is immutable, so nothing a caller
     * still holds changes the page.
     */
    public record Template(String name, Model model) implements Body {

        public Template {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(model, "model");
        }
    }

    /** A body written straight to the output stream, for content too big to hold. */
    public record Streamed(StreamWriter writer) implements Body {
    }

    /** A Server-Sent Events stream, filled for as long as it should last. */
    public record Sse(SseWriter writer) implements Body {
    }

    /** The escape hatch: the raw servlet request and response, written by hand. */
    public record Raw(ServletWriter writer) implements Body {
    }

    private static final Empty EMPTY_BODY = new Empty();

    /** Null means "not set", which answers 200 and lets {@link App#statusPage} fill in a status. */
    private final @Nullable HttpStatus status;
    private final Headers headers;
    private final List<Cookie> cookies;
    private final Body body;

    private WebResponse(@Nullable HttpStatus status, Headers headers, List<Cookie> cookies, Body body) {
        this.status = status;
        this.headers = headers;
        this.cookies = cookies;
        this.body = body;
    }

    // ---- Bodies ----

    /** An HTML page. */
    public static WebResponse html(String content) {
        return of(new Text(content)).contentType("text/html; charset=UTF-8");
    }

    /** Plain text. */
    public static WebResponse text(String content) {
        return of(new Text(content)).contentType("text/plain; charset=UTF-8");
    }

    /**
     * A JSON document that is already serialized, sent as it is.
     *
     * <pre>{@code
     * app.get("/health", req -> WebResponse.rawJson("{\"status\":\"up\"}"));
     * }</pre>
     *
     * <p>The name says that the text is JSON already. A Java string meant as a
     * JSON string value is {@code json(Json.object().put("message", text))}: sent
     * here, {@code hi} would go out as {@code hi}, which is not JSON.
     */
    public static WebResponse rawJson(String json) {
        return of(new Text(json)).contentType("application/json");
    }

    /**
     * A JSON document built as a tree. The body is {@link Json}, written as
     * UTF-8 when the answer goes out: a document goes to the client as it was
     * written, with no string and no copy between the tree and the socket. A
     * test reads it back with {@code ((WebResponse.Json<?>) response.body()).toJson()}.
     */
    public static WebResponse json(JsonValue value) {
        return of(new Json<>(Objects.requireNonNull(value, "value"), TREE)).contentType("application/json");
    }

    /**
     * A value written as JSON through its writer, when the answer goes out. The
     * body is {@link Json}, which says when that is and what it means for a
     * value changed afterwards.
     */
    public static <T> WebResponse json(T value, JsonWriter<T> writer) {
        return of(new Json<>(value, writer)).contentType("application/json");
    }

    /** The writer of a tree: the tree is its own mapping. */
    private static final JsonWriter<JsonValue> TREE = (tree, out) -> out.value(tree);

    /**
     * A JSON array written one element at a time, for an answer too big to hold
     * as a tree. The brackets and the commas are this method's; the writer says
     * only what the next element is.
     *
     * <pre>{@code
     * app.get("/api/decks/{deckId}/cards", req -> {
     *     long deckId = req.pathParamLong("deckId");
     *     return WebResponse.jsonArray(sink -> service.eachCard(deckId,
     *             card -> sink.write(card, Codecs.CARD)));
     * });
     * }</pre>
     *
     * <p>What this buys is memory: {@code json(list, JsonWriter.list(w))} builds
     * every element as a tree and then one byte array holding all of them, so a
     * large answer is held twice before a byte of it is sent. Here the largest
     * thing alive is one element.
     *
     * <p>It is a {@link #stream(String, StreamWriter)} body underneath, so the
     * same rule applies: the writer runs outside handler exception handling.
     * A failure before commitment gets a generic 500; after commitment the
     * status cannot change and the client may receive an incomplete document. It also means a HEAD runs the writer to find the
     * length, and that gzip covers it like any other JSON.
     */
    public static WebResponse jsonArray(JsonStreamWriter writer) {
        Objects.requireNonNull(writer, "writer");
        return stream("application/json", out -> {
            ArraySink sink = new ArraySink(JsonOutput.to(out));
            writer.write(sink);
            sink.close();
        });
    }

    /**
     * Newline-delimited JSON: one complete JSON value per line,
     * {@code application/x-ndjson}. A reader can act on each line as it lands
     * without waiting for the end, and can stop reading without having parsed a
     * document that was never closed — which a truncated JSON array cannot
     * offer.
     *
     * <pre>{@code
     * app.get("/api/decks/{deckId}/cards.ndjson", req -> {
     *     long deckId = req.pathParamLong("deckId");
     *     return WebResponse.ndjson(sink -> service.eachCard(deckId,
     *             card -> sink.write(card, Codecs.CARD)));
     * });
     * }</pre>
     *
     * <p>This is bulk transfer, not live events: it ends when the data ends, and
     * nothing flushes between lines beyond what the container's buffer decides.
     * A stream that stays open because more will happen later is
     * {@link #sse(SseWriter)}, which flushes per event and reconnects.
     *
     * <p>A value written here must not contain a newline of its own, and none
     * can: {@code JsonOutput} escapes one inside a string as {@code \n} and puts no
     * whitespace between members.
     */
    public static WebResponse ndjson(JsonStreamWriter writer) {
        Objects.requireNonNull(writer, "writer");
        return stream("application/x-ndjson", out -> {
            JsonOutput json = JsonOutput.to(out);
            writer.write(new LinesSink(json));
            json.flush();
        });
    }

    /**
     * Bytes already in memory — a generated PDF, an image, an export small
     * enough to build before answering. The content type comes first, as it
     * does on {@link #stream(String, StreamWriter)}.
     *
     * <pre>{@code
     * app.get("/decks/{deckId}/sheet.pdf", req -> WebResponse
     *         .bytes("application/pdf", service.sheet(req.pathParamLong("deckId")))
     *         .attachment("deck.pdf"));
     * }</pre>
     *
     * <p>A body that is written as it goes, rather than held whole, is
     * {@link #stream(String, StreamWriter)}.
     */
    public static WebResponse bytes(String contentType, byte[] data) {
        return of(new Bytes(data)).contentType(contentType);
    }

    /** A template with nothing to pass in. */
    public static WebResponse template(String template) {
        return template(template, Model.of());
    }

    /**
     * A template rendered with the engine set via
     * {@link App#templates(TemplateRenderer)} — by default jte over
     * {@code classpath:/jte}, which turns {@code "deck"} into
     * {@code classpath:/jte/deck.jte}. The name carries no extension: the
     * engine appends its own, so a switch of engine does not rewrite every
     * handler.
     *
     * <pre>{@code
     * return WebResponse.template("deck", Model.of("deck", deck, "message", req.flashed("message")));
     * }</pre>
     */
    public static WebResponse template(String template, Model model) {
        return of(new Template(Objects.requireNonNull(template, "template"), model))
                .contentType("text/html; charset=UTF-8");
    }

    /**
     * A body written straight to the output stream — a large download, or
     * anything generated as it goes rather than held in memory first.
     *
     * <pre>{@code
     * app.get("/decks/{deckId}/export", req -> WebResponse
     *         .stream("text/csv; charset=UTF-8", out -> service.writeCsv(deckId, out))
     *         .attachment("deck.csv"));
     * }</pre>
     *
     * <p>The writer runs after handler exception handling has finished. A failure
     * before commitment gets a generic 500; after commitment the status cannot
     * change. {@link RequestCompletion} reports the write failure in either case. Anything that can
     * fail in a way the client should hear about belongs before the response is
     * returned, not inside the writer.
     */
    public static WebResponse stream(String contentType, StreamWriter writer) {
        return of(new Streamed(Objects.requireNonNull(writer, "writer"))).contentType(contentType);
    }

    /**
     * A file on disk, answered with the content type its name implies, its size
     * as {@code Content-Length}, and a {@link Streamed} body.
     *
     * <pre>{@code
     * app.get("/decks/{deckId}/export", req ->
     *         WebResponse.file(service.writeExport(req.pathParamLong("deckId")))
     *                 .attachment("deck.csv"));
     * }</pre>
     *
     * <p>The type comes from the extension, and a name whose extension is not in
     * the table answers {@code application/octet-stream}. A file whose name says
     * nothing useful about its content is answered with
     * {@code .contentType(...)}, which overrides what was worked out here.
     *
     * <p>A path that is not a readable regular file throws
     * {@link UncheckedIOException} rather than answering 404. The framework
     * cannot tell an export that was cleaned up from a path the handler built
     * wrong, and the handler can: it checks the file is there and answers 404
     * itself when that is what a missing one means. The check happens here
     * rather than while the body is written, so the failure is still inside the
     * handler's {@code try} and an {@link App#exception} handler can see it.
     *
     * <p>Validators and conditional requests are {@link StaticFiles}' business,
     * not this one's. A file a handler chose is not a static file, and only the
     * handler knows whether it can change.
     */
    public static WebResponse file(Path path) {
        Objects.requireNonNull(path, "path");
        BasicFileAttributes attributes;
        try {
            attributes = Files.readAttributes(path, BasicFileAttributes.class);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read file: " + path, e);
        }
        if (!attributes.isRegularFile()) {
            throw new UncheckedIOException(
                    new IOException("Not a regular file: " + path));
        }
        return of(new Streamed(out -> Files.copy(path, out)))
                .contentType(ContentTypes.byPath(path.getFileName().toString()))
                .header("Content-Length", Long.toString(attributes.size()));
    }

    /**
     * Answers with a Server-Sent Events stream: {@code text/event-stream}, one
     * event per {@link SseStream#send} call, flushed as it goes.
     *
     * <pre>{@code
     * app.get("/decks/{deckId}/events", req -> {
     *     long deckId = req.pathParamLong("deckId");
     *     return WebResponse.sse(stream -> {
     *         while (stream.isOpen()) {
     *             stream.event("due").send(Json.object().put("count", service.due(deckId)).toJson());
     *             Thread.sleep(1000);
     *         }
     *     });
     * });
     * }</pre>
     *
     * <p>This is an ordinary route answering in a different shape — not a
     * registration of its own — so {@link App#routes()} lists it, filters cover
     * it, and {@link App#requestLogger} reports it when the stream ends.
     *
     * <p>The request occupies its thread for the life of the stream, which is
     * what keeps SSE working through a plain servlet container. Many concurrent
     * streams are what the virtual-thread executor on the Jetty thread pool is
     * for.
     *
     * <p>The writer returning closes the stream, and so does {@link App#stop()}.
     * A client that disconnects is not an error: the write that discovers it
     * throws {@link SseStream.Closed}, which ends the writer here rather than at
     * an exception handler.
     *
     * <p>A HEAD of an SSE route answers with the headers and never runs the
     * writer — a stream with the body thrown away would never end.
     */
    public static WebResponse sse(SseWriter writer) {
        return of(new Sse(Objects.requireNonNull(writer, "writer")))
                .contentType("text/event-stream; charset=UTF-8")
                .header("Cache-Control", "no-cache");
    }

    /**
     * The escape hatch: write the raw servlet response by hand. Nothing in this
     * framework inspects what comes out, so the status and headers set on this
     * response are applied first and everything after that is yours.
     */
    public static WebResponse raw(ServletWriter writer) {
        return of(new Raw(Objects.requireNonNull(writer, "writer")));
    }

    /**
     * A redirect, by default a 302. The {@code Location} header goes out as
     * given: a path like {@code "/decks/3"} is what an application normally
     * wants, and is what HTTP allows.
     *
     * <p>302 rather than 301 because a redirect is reversible only while it is
     * temporary. A 301 is cached by browsers and intermediaries — often
     * indefinitely — so a wrong one keeps sending visitors to the wrong place
     * long after the code is fixed, and there is no way to call it back. It is
     * also what the servlet API's own {@code sendRedirect} sends, and what
     * Javalin, Spark, Spring Web MVC, Express, Rails, and Django all default to; a
     * framework that defaulted to 301 would be surprising in the one direction
     * that cannot be undone.
     *
     * <p>Say {@link #redirect(String, HttpStatus)} when the answer is something
     * else: {@code MOVED_PERMANENTLY} once a URL really has moved for good,
     * {@code SEE_OTHER} after a POST — the status 303 exists for exactly that
     * and is what 302 is doing in practice — or {@code TEMPORARY_REDIRECT} /
     * {@code PERMANENT_REDIRECT} when the method must survive the redirect.
     */
    public static WebResponse redirect(String location) {
        return redirect(location, HttpStatus.FOUND);
    }

    /**
     * A redirect at the status you name.
     *
     * <p>A character a header cannot carry is percent-encoded as UTF-8, which
     * is what a browser does with the same text in an {@code href}: anything
     * outside ASCII, a space, and a control character. Everything else goes out
     * as given, so an escape already in the location stays one escape, and
     * {@code redirect("/decks/한국어")} sends {@code /decks/%ED%95%9C%EA%B5%AD%EC%96%B4}.
     * Left as it was, each container mangled such a character differently, and
     * Tomcat dropped the header altogether.
     *
     * @throws IllegalArgumentException if the status is not a 3xx, since a
     *         {@code Location} header on anything else is not a redirect
     */
    public static WebResponse redirect(String location, HttpStatus status) {
        Objects.requireNonNull(location, "location");
        Objects.requireNonNull(status, "status");
        if (status.code() < 300 || status.code() > 399) {
            throw new IllegalArgumentException("A redirect needs a 3xx status, not " + status);
        }
        return empty(status).header("Location", headerSafe(location));
    }

    /** The location with each character a header cannot carry percent-encoded as UTF-8. */
    private static String headerSafe(String location) {
        StringBuilder safe = null;
        for (int i = 0; i < location.length(); ) {
            int codePoint = location.codePointAt(i);
            int next = i + Character.charCount(codePoint);
            if (codePoint > 0x20 && codePoint < 0x7F) {
                if (safe != null) {
                    safe.append((char) codePoint);
                }
            } else {
                if (safe == null) {
                    safe = new StringBuilder(location.length() + 16).append(location, 0, i);
                }
                // A lone surrogate has no UTF-8 form, so it goes out as U+FFFD. The
                // test is on the whole code point: cast to a char, a supplementary
                // one such as U+1D800 keeps only its low 16 bits and looks like one.
                boolean loneSurrogate = codePoint >= Character.MIN_SURROGATE && codePoint <= Character.MAX_SURROGATE;
                String character = loneSurrogate ? "\uFFFD" : location.substring(i, next);
                for (byte b : character.getBytes(StandardCharsets.UTF_8)) {
                    safe.append('%').append(HEX[(b >> 4) & 0xF]).append(HEX[b & 0xF]);
                }
            }
            i = next;
        }
        return safe == null ? location : safe.toString();
    }

    /** No body, and no status of its own — 200 unless something sets one. */
    public static WebResponse empty() {
        return of(EMPTY_BODY);
    }

    /** No body, at this status. */
    public static WebResponse empty(HttpStatus status) {
        return empty().status(status);
    }

    /** 204 No Content. */
    public static WebResponse noContent() {
        return empty(HttpStatus.NO_CONTENT);
    }

    private static WebResponse of(Body body) {
        return new WebResponse(null, Headers.EMPTY, List.of(), body);
    }

    // ---- Reading ----

    /** The status this answers with. {@code OK} when nothing set one. */
    public HttpStatus status() {
        return status == null ? HttpStatus.OK : status;
    }

    /** Whether a status was set explicitly, which {@link App#statusPage} needs to know. */
    boolean hasStatus() {
        return status != null;
    }

    /**
     * The value of a header, whatever spelling it was set under. Field names are
     * case-insensitive in HTTP, so {@code header("content-type")} answers what
     * {@link #contentType(String)} set. Null when nothing set it.
     */
    public @Nullable String header(String name) {
        return headers.get(name);
    }

    /**
     * Every header set on this response, read-only and in the order they were
     * set. A response is built by replacement — {@link #header(String, String)}
     * returns a new one — so there is nothing here for a caller to alter.
     *
     * <p>The keys are case-insensitive, the way HTTP compares field names, and
     * each holds the spelling it was first set under. One field therefore has one
     * value here however many spellings set it, and a repeated header — several
     * {@code Link} lines in one answer — is not something this can carry.
     * Cookies have {@link #cookies()} of their own, and anything else that has to
     * be sent twice is written through {@link #raw(ServletWriter)}.
     */
    public Map<String, String> headers() {
        return headers;
    }

    /**
     * The cookies this response sets, read-only and in the order they were
     * added.
     *
     * <p>Each {@link Cookie} is a copy. The servlet API's cookie is a mutable
     * object, so altering one taken from here changes that copy and not what this
     * response sends. Setting one is {@link #cookie(Cookie)}, which returns a new
     * response.
     */
    public List<Cookie> cookies() {
        if (cookies.isEmpty()) {
            return cookies;
        }
        List<Cookie> copies = new ArrayList<>(cookies.size());
        for (Cookie cookie : cookies) {
            copies.add((Cookie) cookie.clone());
        }
        return Collections.unmodifiableList(copies);
    }

    /** The cookies themselves, for the writer, which sends them and hands them to nobody. */
    List<Cookie> cookiesToSend() {
        return cookies;
    }

    public Body body() {
        return body;
    }

    // ---- Building on ----

    public WebResponse status(HttpStatus status) {
        return new WebResponse(Objects.requireNonNull(status, "status"), headers, cookies, body);
    }

    /**
     * Sets a header, replacing whatever spelling of that name was there before.
     * The field keeps the name and the position it was first set under, so
     * {@code header("content-type", ...)} over a {@code Content-Type} changes the
     * value and nothing else.
     */
    public WebResponse header(String name, String value) {
        return new WebResponse(status, headers.with(name, value), cookies, body);
    }

    public WebResponse contentType(String contentType) {
        return header("Content-Type", contentType);
    }

    /**
     * Sets several headers at once, in that map's order. CORS and the security
     * headers each set three or four constants on every answer, and a
     * {@link #header(String, String)} apiece would copy the header map and build
     * a response for each one of them.
     */
    WebResponse withHeaders(Map<String, String> fields) {
        return carrying(headers.withAll(fields));
    }

    /** The same, for the fields this response does not already say for itself. */
    WebResponse withHeadersIfAbsent(Map<String, String> fields) {
        return carrying(headers.withAllAbsent(fields));
    }

    /**
     * This response with those headers, and this response itself when they are
     * the ones it already had. Identity is what is asked here rather than
     * equality: {@link Headers} answers with itself when a change left it as it
     * was, and that is the one case worth not building a response for.
     */
    @SuppressWarnings("ReferenceEquality")
    private WebResponse carrying(Headers updated) {
        return updated == headers ? this : new WebResponse(status, updated, cookies, body);
    }

    /**
     * Adds a field name to {@code Vary}, keeping the ones already there.
     * Compression and CORS each make the answer depend on a request header —
     * {@code Accept-Encoding} for one, {@code Origin} for the other — and a
     * plain {@link #header(String, String)} would have the second erase the
     * first, leaving a shared cache free to hand the wrong body to the next
     * client. A field already listed is not repeated.
     */
    public WebResponse vary(String field) {
        Objects.requireNonNull(field, "field");
        String value = varyValue(header("Vary"), field);
        return value == null ? this : header("Vary", value);
    }

    /**
     * What {@code Vary} reads once that field is added to it, or null when it is
     * already listed. Separate from {@link #vary(String)} so that a decorator
     * setting several headers at once can put {@code Vary} among them rather
     * than spend a copy of the response on it.
     */
    static @Nullable String varyValue(@Nullable String existing, String field) {
        if (existing == null || existing.isBlank()) {
            return field;
        }
        for (String listed : existing.split(",", -1)) {
            if (listed.trim().equalsIgnoreCase(field)) {
                return null;
            }
        }
        return existing + ", " + field;
    }

    /**
     * Sets Content-Disposition so the response downloads as a file, saved
     * under that name.
     *
     * <p>A header value is ISO-8859-1 on the wire, and a quote ends the quoted
     * name, so a name outside printable ASCII, or one holding a quote or a
     * backslash, goes out the way RFC 6266 describes: an ASCII fallback in {@code filename}, with {@code "} and
     * {@code \} escaped and every other character replaced by {@code _}, and
     * the whole name in {@code filename*} as percent-encoded UTF-8. Every
     * browser in use reads {@code filename*} first, so {@code "덱.csv"} is saved
     * as {@code 덱.csv}.
     *
     * @throws IllegalArgumentException if the name holds a control character,
     *         which no file name carries and which a header cannot
     */
    public WebResponse attachment(String filename) {
        return header("Content-Disposition", contentDisposition(filename));
    }

    /** The {@code attachment} value for that name: a quoted fallback, and {@code filename*} when it is needed. */
    static String contentDisposition(String filename) {
        Objects.requireNonNull(filename, "filename");
        StringBuilder value = new StringBuilder("attachment; filename=\"");
        boolean plain = true;
        for (int i = 0; i < filename.length(); ) {
            int c = filename.codePointAt(i);
            i += Character.charCount(c);
            if (c < 0x20 || c == 0x7f) {
                throw new IllegalArgumentException(
                        "A file name cannot hold a control character, such as a line break");
            }
            if (c == '"' || c == '\\') {
                value.append('\\').append((char) c);
                plain = false;
            } else if (c < 0x7f) {
                value.append((char) c);
            } else {
                value.append('_');
                plain = false;
            }
        }
        value.append('"');
        if (!plain) {
            value.append("; filename*=UTF-8''");
            for (byte b : filename.getBytes(StandardCharsets.UTF_8)) {
                int octet = b & 0xff;
                if (isAttrChar(octet)) {
                    value.append((char) octet);
                } else {
                    value.append('%').append(HEX[octet >> 4]).append(HEX[octet & 0xf]);
                }
            }
        }
        return value.toString();
    }

    private static final char[] HEX = "0123456789ABCDEF".toCharArray();

    /** RFC 5987's attr-char: what goes into {@code filename*} as itself rather than percent-encoded. */
    private static boolean isAttrChar(int c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                || "!#$&+-.^_`|~".indexOf(c) >= 0;
    }

    /**
     * Replaces the body and preserves the status, headers, and cookies.
     * The caller must update or remove headers describing the previous body,
     * including Content-Length, ETag, Last-Modified, and Content-Encoding.
     * Use {@link #withoutHeader(String)} to remove a header before sending the
     * replacement. Content-Type is preserved and must also describe the new body.
     */
    public WebResponse body(Body body) {
        return new WebResponse(status, headers, cookies, Objects.requireNonNull(body, "body"));
    }

    /**
     * This response without that header, whatever its spelling — what
     * compressing a stream has to do to the {@code Content-Length} the
     * uncompressed body had worked out.
     */
    public WebResponse withoutHeader(String name) {
        return headers.containsKey(name)
                ? new WebResponse(status, headers.without(name), cookies, body)
                : this;
    }

    /**
     * Sets a cookie that lasts until the browser closes, scoped to the whole
     * site, HttpOnly, and SameSite=Lax. Those defaults are what a session-ish
     * cookie should be; {@link #cookie(Cookie)} is there for the rest.
     */
    public WebResponse cookie(String name, String value) {
        return withCookie(defaultCookie(name, value));
    }

    /** Sets a cookie that outlives the browser session, with the same defaults. */
    public WebResponse cookie(String name, String value, Duration maxAge) {
        Cookie cookie = defaultCookie(name, value);
        cookie.setMaxAge((int) Math.min(maxAge.toSeconds(), Integer.MAX_VALUE));
        return withCookie(cookie);
    }

    /**
     * Sets a cookie built by hand — the way to Secure, a Domain, or SameSite=None.
     *
     * <p>The response keeps a copy, attributes included, so changing the cookie
     * after this call does not change what the response sends.
     */
    public WebResponse cookie(Cookie cookie) {
        Objects.requireNonNull(cookie, "cookie");
        requireCookieValue(cookie.getName(), cookie.getValue());
        return withCookie((Cookie) cookie.clone());
    }

    /**
     * Refuses a value RFC 6265 does not allow in a cookie: a space, a comma, a
     * semicolon, a backslash, a quote inside the value, a control character,
     * or anything outside ASCII. The container refused such a value only while
     * the response was being written, after the handler had returned, so it
     * became a bare 500 that no exception handler saw; here it is thrown
     * inside the handler. A value that has to carry such characters is encoded
     * first, with {@code Base64.getUrlEncoder()} for instance.
     *
     * <p>It answers the value it checked, the way {@link Objects#requireNonNull}
     * does, so a caller that only wants the check can drop the result.
     */
    @CanIgnoreReturnValue
    private static @Nullable String requireCookieValue(String name, @Nullable String value) {
        if (value == null) {
            return null;
        }
        String inner = value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")
                ? value.substring(1, value.length() - 1)
                : value;
        for (int i = 0; i < inner.length(); i++) {
            char c = inner.charAt(i);
            if (c <= 0x20 || c >= 0x7F || c == '"' || c == ',' || c == ';' || c == '\\') {
                throw new IllegalArgumentException("Cookie " + name + " has a value RFC 6265 does not allow: "
                        + "character " + describe(c) + " at " + i + ". Encode the value first, with"
                        + " Base64.getUrlEncoder() for instance");
            }
        }
        return value;
    }

    private static String describe(char c) {
        return c > 0x20 && c < 0x7F ? "'" + c + "'" : "U+%04X".formatted((int) c);
    }

    /**
     * Tells the browser to delete a cookie that was set with the defaults: a
     * {@code Set-Cookie} for that name, empty, with {@code Max-Age=0}, scoped
     * to the whole site.
     *
     * <p>It adds a cookie to this response rather than taking one out of it,
     * which is why it is not named as the inverse of {@link #cookie(String, String)}.
     * A cookie set with another {@code Path} or a {@code Domain} is expired with
     * {@link #cookie(Cookie)}, carrying the same path and domain and a max age of
     * zero.
     */
    public WebResponse expireCookie(String name) {
        Cookie cookie = defaultCookie(name, "");
        cookie.setMaxAge(0);
        return withCookie(cookie);
    }

    /** Adds a cookie nothing outside this class holds, so it needs no copy of its own. */
    private WebResponse withCookie(Cookie owned) {
        List<Cookie> copy = new ArrayList<>(cookies);
        copy.add(owned);
        return new WebResponse(status, headers, List.copyOf(copy), body);
    }

    /**
     * This response, keeping the headers and cookies of the one it replaces. An
     * {@link App#statusPage(HttpStatus, Handler)} handler answering a 405 gets the
     * {@code Allow} header the framework had already worked out, without having
     * to know about it.
     */
    WebResponse over(WebResponse base) {
        List<Cookie> mergedCookies = new ArrayList<>(base.cookies);
        mergedCookies.addAll(cookies);
        return new WebResponse(status, headers.over(base.headers), List.copyOf(mergedCookies),
                body);
    }

    /**
     * Framing for {@link #jsonArray}: the array the elements go into, whose
     * brackets and commas the output supplies. Each element is written into
     * the output's buffer, which goes to the container as it fills, so no
     * element is ever a byte array of its own.
     */
    private static final class ArraySink implements JsonSink {

        private final JsonOutput out;

        ArraySink(JsonOutput out) {
            this.out = out;
            out.array();
        }

        @Override
        public void write(JsonValue value) {
            out.value(value);
        }

        @Override
        public <T> void write(T value, JsonWriter<T> writer) {
            writer.write(value, out);
        }

        /** An array nothing was written to is still an array: {@code []}. */
        void close() {
            out.end();
            out.flush();
        }
    }

    /** Framing for {@link #ndjson}: a newline after every value, including the last. */
    private static final class LinesSink implements JsonSink {

        private final JsonOutput out;

        LinesSink(JsonOutput out) {
            this.out = out;
        }

        @Override
        public void write(JsonValue value) {
            out.value(value).newline();
        }

        @Override
        public <T> void write(T value, JsonWriter<T> writer) {
            writer.write(value, out);
            out.newline();
        }
    }

    private static Cookie defaultCookie(String name, String value) {
        Cookie cookie = new Cookie(name, requireCookieValue(name, value));
        cookie.setPath("/");
        cookie.setHttpOnly(true);
        cookie.setAttribute("SameSite", "Lax");
        return cookie;
    }
}
