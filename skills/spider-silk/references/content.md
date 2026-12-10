# Content: JSON, templates, static files, SSE, WebSocket, OpenAPI

Contents: [JSON](#json) · [Large answers and NDJSON](#answers-too-large-to-hold) · [Binding with another library](#binding-json-with-another-library) · [Templates](#templates) · [Static files](#static-files) · [SSE](#server-sent-events) · [WebSocket](#websocket) · [OpenAPI export](#openapi-export)

## JSON

No reflection, so no automatic serialization: the wire format is code you write, or code the build generates from the type (below).
Build trees inline with `Json.object()`, or name the mapping as a `JsonWriter<T>` / `JsonReader<T>` lambda so it is reused.
A writer writes straight into the `JsonOutput` it is handed, with no tree in between:

```java
import net.benelog.silkjson.*;

static final JsonWriter<Deck> DECK = (deck, out) -> out.object()
        .put("id", deck.id())
        .put("name", deck.name())
        .array("tags").values(deck.tags()).end()
        .end();
static final JsonWriter<List<Deck>> DECKS = JsonWriter.list(DECK);

record NewDeck(String name) { }
static final JsonReader<NewDeck> NEW_DECK =
        JsonReader.object(object -> new NewDeck(object.getString("name")));

app.get("/api/decks", req -> WebResponse.json(deckService.decks(), DECKS));
app.post("/api/decks", req -> {
    Deck deck = deckService.create(req.bodyJson(NEW_DECK).name()); // missing key -> 400
    return WebResponse.json(deck, DECK).status(HttpStatus.CREATED);
});
```

- A writer is `(value, out) -> ...`: `out.object()`/`out.array()` open, `put(key, v)` writes a member, `value(v)` an element, `end()` closes; `put`/`value` take a String, long, double, boolean, BigDecimal, JsonValue, or a value with its own writer (`put("deck", card.deck(), DECK)`). A writer that builds a tree is `JsonWriter.tree(v -> Json.object()...)`. A raw lambda `deck -> Json.object()...` does not compile as a `JsonWriter`: a writer writes to a `JsonOutput`.
- A reader of an object is `JsonReader.object(object -> ...)`: it takes the object once, so each field reads straight off it (`object.getString("text")`, never `json.asObject()` per field), and a body that is not an object is a 400. `JsonReader.list(element)` reads an array, `JsonReader.tree(json -> ...)` any other shape. A raw lambda `json -> json.asObject()...` does not compile: a `JsonReader` reads a `JsonInput`.
- `writer.toJson(value)` / `writer.toJsonBytes(value)` and `reader.fromJson(text)` run a mapping outside a request (tests, SSE events).
- `getString`/`getLong`/... throw `JsonException` (an `IllegalArgumentException`) on a missing key or wrong type, and `req.bodyJson(reader)` turns that or a `DateTimeException` into a 400: a handler gets a whole value or none. `asLong`/`getLong` reject `1.5` rather than truncating it.
- For keys allowed to be absent: `getString`/`getLong`/`getDouble`/`getBoolean` with a default as the last argument answer that default, for a missing key and an explicit JSON `null` alike. `getObjectOrNull`/`getArrayOrNull` answer `null` on the same terms, since a container has no literal default to name.
- `isString()`/`isNumber()`/`isBoolean()`, beside `isNull()`, tell a primitive's type without a try/catch; `instanceof JsonObject` and `instanceof JsonArray` do it for the containers.
- A parsed array reads with for-each: `for (JsonValue v : json.asArray())`.
- So does a parsed object, one `Map.Entry` per member in document order, with `keys()` and `size()` beside it — that is how keys that are data rather than schema get read:
  ```java
  Map<String, Long> counts = new LinkedHashMap<>();
  for (var member : req.bodyJson().asObject()) {
      counts.put(member.getKey(), member.getValue().asLong());
  }
  ```
- `JsonCodec<T>` is writer and reader at once for types that travel both ways: `JsonCodec.of(writer, reader)`, `JsonCodec.list(codec)`.
- The conventional home for an app's wire format is one `Codecs` class of static writer/reader lambdas and generated codec constants.

### Generated codecs

`@JsonBound` on a record or class has `silk-json-processor` generate `<Type>Json.CODEC`, a `JsonCodec<Type>`, at compile time: no reflection, no registry, nothing for a native image.
The handler names it like any writer: `WebResponse.json(deck, DeckJson.CODEC)`, `req.bodyJson(DeckJson.CODEC)`.

```java
import jakarta.json.bind.annotation.JsonbProperty;
import net.benelog.silkjson.JsonBound;

@JsonBound
public record Deck(long id, @JsonbProperty("deck_name") String name, @Nullable String note) { }

@JsonBound(DeckSummary.class) // a mixin: binds a type you do not own, generated beside the mixin as DeckSummaryJson
interface DeckSummaryWire { @JsonbProperty("card_count") long cardCount(); }
```

- Setup: `spiderSilk { json() }` with the Gradle plugin, or `annotationProcessor 'net.benelog.silkjson:silk-json-processor:1.1.0'` plus `compileOnly 'jakarta.json.bind:jakarta.json.bind-api:3.0.4'`; the Maven parent adds the processor for every child, and the API goes in as `provided`. Nothing at run time.
- Vocabulary: the standard `jakarta.json.bind.annotation` set — `@JsonbProperty`, `@JsonbTransient`, `@JsonbNillable`, `@JsonbPropertyOrder`, `@JsonbCreator`, `@JsonbDateFormat` (the JVM's default locale unless `locale` says otherwise; also `TIME_IN_MILLIS`, a JSON number), `@JsonbNumberFormat` (a string in the pattern, `Locale.ROOT` unless `locale` says otherwise), `@JsonbTypeAdapter` (on a property or the type), `@JsonbTypeInfo` with `@JsonbSubtype`. `@JsonbTypeSerializer`/`Deserializer` also need `silk-json-jsonb`. `@JsonbVisibility` is a compile error.
- Generic types: `@JsonBound public record Page<T>(...)` has no `CODEC`. `PageJson.of(DeckJson.CODEC)` builds the codec, and a property of type `Page<Deck>` builds it where it is used.
- Subtypes: `@JsonbTypeInfo` beside `@JsonBound` on an interface or abstract class binds it to the subtypes it lists, each annotated `@JsonBound` as well; the processor reads only `@JsonBound` types, so without it on the supertype there is no `AnimalJson`. `AnimalJson.CODEC` writes the key first and finds it wherever it stands on the way in; `CatJson.CODEC` writes no key.
- Types: primitives and boxes, String, BigDecimal/BigInteger, UUID, URI, enums (by name), `java.time` (ISO text), Optional/OptionalInt/Long/Double, List/Set/Collection/Iterable, `Map<String, V>`, `JsonValue`, and other `@JsonBound` types, nested freely. Anything else: annotate it `@JsonBound` or adapt it with `@JsonbTypeAdapter`.
- Reading is strict: a record component or creator parameter is required unless `@Nullable` or `Optional`; missing or `null` -> `JsonException` -> 400. Unknown members are skipped. Setter/field properties keep the class's default when absent. Null properties are omitted on output unless `@JsonbNillable`; order is declaration order unless `@JsonbPropertyOrder`.
- `-Asilkjson.names=explicit` (a javac arg) makes a property without `@JsonbProperty` a compile error, for a build that wants every wire name written down.

### Answers too large to hold

`WebResponse.json(list, DECKS)` builds every element as a tree and then one string holding all of them, so a hundred thousand rows sit in memory twice before the client sees the first one.
That is the right trade for an answer that fits and the wrong one for an export.
Two response kinds write the elements as they are produced instead:

```java
// An ordinary JSON array, written a value at a time: the brackets and commas belong to the response
app.get("/api/decks/{deckId}/cards", req -> {
    long deckId = req.pathParamLong("deckId"); // look the deck up here, not inside the writer
    return WebResponse.jsonArray(sink -> service.eachCard(deckId, card -> sink.write(card, CARD)));
});

// One complete JSON value per line, application/x-ndjson
app.get("/api/decks/{deckId}/cards.ndjson", req -> {
    long deckId = req.pathParamLong("deckId");
    return WebResponse.ndjson(sink -> service.eachCard(deckId, card -> sink.write(card, CARD)));
});

// Reading NDJSON back, lazily: a hundred thousand records are never a list
app.post("/api/decks/{deckId}/cards.ndjson", req -> {
    int imported = service.importCards(req.pathParamLong("deckId"), req.bodyNdjson(CARD_DRAFT));
    return WebResponse.json(Json.object().put("imported", imported));
});
```

- `sink.write(value, writer)` takes the same hand-written `JsonWriter<T>` as everything else: a different way of framing the output, not a different way of mapping it.
  It throws `UncheckedIOException` rather than a checked `IOException`, so `card -> sink.write(card, CARD)` is an ordinary `Consumer` and fits a row callback over a database cursor.
- Both are a `stream` body underneath, and their writer runs outside handler exception handling. A failure before commitment gets a generic 500; after commitment the status cannot change. `RequestCompletion.writeFailure()` reports the write failure in either case.
  Anything that can fail in a way the client should hear about — a missing deck, an unauthorized caller — must be settled *before* the response is returned; a failure inside the writer can no longer change the status.
- `req.bodyNdjson(reader)` is a lazy `Stream<T>`.
  A line that is not valid JSON, or that the reader rejects, answers 400 naming the line — but only where the stream is consumed, so consume it before returning the response, ideally inside one transaction so a bad line rolls the import back.
  A line over 1MB answers 413 naming the line, refused as soon as it outgrows the limit; the number of lines is not limited. `app.bodyLimits(BodyLimits.defaults().maxNdjsonLineBytes(...))` changes it.
- Prefer NDJSON over an array for bulk data: each line stands alone, so a consumer acts on record one without waiting for the last, and a cut-off transfer leaves whole records rather than an unclosed document.
  It is bulk transfer, not live events — [SSE](#server-sent-events) is the one that flushes per event and reconnects.
- `bodyJson(reader)` holds the body as bytes under the 1MB body limit (`app.bodyLimits(...)` raises it); a generated codec or a reader written against `JsonInput` reads it one value at a time, `JsonReader.object` builds the tree of the object.
  For a single document too large to hold, the answer is NDJSON.

### Binding JSON with another library

Hand-written mapping is core's decision for core, not for the application.
An app with three hundred DTOs, or a wire format generated from a schema it does not own, has a reason to bind with a library — so when the user asks for one, wire it in rather than refusing.

Jackson 3 has a module, `spider-silk-jackson`. `JacksonCodecs` takes the `ObjectMapper` once, in its constructor, and makes the writers and readers core already takes:

```java
static final JacksonCodecs JACKSON = new JacksonCodecs(JsonMapper.builder().build()); // or new JacksonCodecs() for the defaults
static final JsonWriter<Deck> DECK = JACKSON.writer(Deck.class);
static final JsonReader<NewDeck> NEW_DECK = JACKSON.reader(NewDeck.class);
// writer() writes any value as its run-time type; TypeReference overloads and codec(...) cover generics and both directions

NewDeck body = req.bodyJson(NEW_DECK); // Jackson's input errors are a 400, a mapping it cannot build a 500
return WebResponse.json(deck, DECK); // serialized straight into the response buffer, never as a String
```

- They work in `bodyNdjson`, `jsonArray`/`ndjson` sinks, and inside `JsonWriter.list`/`JsonReader.list` as well.
- Do not pass the mapper to each call or wrap Jackson's output in `rawJson`: the module exists so a handler names a type and nothing else.

A library that takes a `Jsonb` gets one from `silk-json-jsonb`: `SilkJsonb.builder().bind(Deck.class, DeckJson.CODEC).build()`, created directly, since `JsonbBuilder.create()` never finds it. Only bound types work, and anything else is a `JsonbException`.

For the JSON-P tree (`jakarta.json`: `JsonObject`, JSON Patch, JSON Merge Patch), add `silk-json-jsonp` and keep a `new SilkJsonProvider()` in a constant rather than calling `Json.*`, which looks the provider up on every call:

```java
static final JsonProvider JSON = new SilkJsonProvider();

JsonObject patch = req.bodyJson(JsonpCodecs.OBJECT); // a body it cannot read is a 400
return WebResponse.json(JSON.createMergePatch(patch).apply(deck), JsonpCodecs.WRITER);
```

- `JsonpCodecs.object(object -> new NewDeck(object.getString("name")))` reads a type off the tree, and a missing key or a wrong kind inside it is a 400.

For Jackson 2 (`com.fasterxml.jackson`), Gson, or avaje-jsonb, wire it through the seam:

```java
// Out: a document something else already serialized
return WebResponse.rawJson(MAPPER.writeValueAsString(decks));

// In: the body, unread. bodyStream() is bytes (Jackson), bodyReader() is characters (Gson)
NewDeck body = MAPPER.readValue(req.bodyStream(), NewDeck.class);
NewDeck body = GSON.fromJson(req.bodyReader(), NewDeck.class);
```

- Never route a library's output through `JsonWriter<T>`: it writes values, not text, so the document would be parsed only to be written again.
- A body is read one way: as the bytes `body()` keeps (so `bodyJson()` and a second `body()` see the whole body, even after a filter read it), or unread through `bodyStream()`, `bodyReader()`, or `bodyNdjson()`.
  Mixing the two throws `IllegalStateException` whichever comes second, and the stream and the reader exclude each other too.
- A form-encoded POST is spent by its first `param()` read, since the container parses the form by reading the body.
  `bodyStream()` afterwards answers an empty stream rather than throwing, and a body read as bytes first leaves `formParamOrNull()` with no fields.
- Through the seam, core has not been told the body is JSON, so the library's own failures are the application's to answer: map them with `app.exception(JsonProcessingException.class, ...)` or throw `HttpException(HttpStatus.BAD_REQUEST, ...)`.
- Under a [native image](servers-and-deployment.md#graalvm-native-image), Jackson and Gson need a reflection entry per bound type; avaje-jsonb generates an adapter per type at compile time and needs none.

## A file on disk

`WebResponse.file(path)` answers with the content type the file's name implies, its size as `Content-Length`, and a `stream` body.

```java
app.get("/decks/{deckId}/export", req ->
        WebResponse.file(service.writeExport(req.pathParamLong("deckId")))
                .attachment("deck.csv"));
```

- The type comes from the extension; an extension the table does not know answers `application/octet-stream`, and `.contentType(...)` overrides it.
  The table is not public: the way to a content type is the file that has one.
- A path that is not a readable regular file throws `UncheckedIOException`, never a 404.
  A handler that means "no export for that deck" writes `throw new HttpException(HttpStatus.NOT_FOUND, ...)` after its own `Files.isRegularFile` check.
- The check runs when the response is built, not while the body is written, so the failure is still inside the handler and `app.exception(...)` can answer it.
- Validators and conditional requests are `StaticFiles`' business. A file a handler chose is not a static file.

## Templates

`WebResponse.template(name, model)` renders a page; the name carries no extension — the engine appends its own.
Out of the box an `App` renders with jte over `classpath:/jte`, appending `.jte`; the `Model`'s entries are passed to jte's parameters by name and `${}` output is HTML-escaped.

```java
app.get("/decks/{deckId}", req ->
        WebResponse.template("deck", Model.of("deck", service.deck(req.pathParamLong("deckId")))));
// renders classpath:/jte/deck.jte

// A value that may be null (flashed, paramOrNull, session().get) is an entry like any other
app.get("/decks/{deckId}", req -> WebResponse.template("deck", Model.of(
        "deck", service.deck(req.pathParamLong("deckId")),
        "message", req.flashed("message"))));

// Model is immutable, not a Map: a conditional entry is with(), which answers a new model
Model model = Model.of("decks", service.decks());
if (req.session().get("user") instanceof User user) {
    model = model.with("user", user);
}
return WebResponse.template("decks", model);

app.templates(new JteTemplates("templates").suffix(".html")); // a root or suffix of your own
```

Rendering happens while exception handling still applies, so a template that throws reaches `app.exception(...)`.

### jte development vs. production

- Development — resolve from the source directory and hot-recompile on change:
  `app.templates(JteTemplates.directory(Path.of("src/main/resources/jte")));`
- Production — precompile at build time (the Gradle plugin's `spiderSilk { jte() }` writes the jte plugin block for you), then:
  `app.templates(JteTemplates.precompiled());`
  It loads the classes `generate()` writes into its default package, `gg.jte.generated.precompiled`; a missing class fails the render with a `TemplateNotFoundException` naming it.
  No JDK needed at runtime; a template that does not compile fails the build.
  A GraalVM native image requires this mode.

### Type-checked calls with jte-models

A `Model` meets the template's `@param`s by name only at render time.
When the application wants the compiler to check the call, jte's jte-models extension generates a method per template; core has no API for it, because `WebResponse.html` already sends a rendered string.

```groovy
spiderSilk { jte() }
jte { jteExtension('gg.jte.models.generator.ModelExtension') }
dependencies {
    jteGenerate 'gg.jte:jte-models:3.2.4'
    implementation 'gg.jte:jte-models:3.2.4'
}
```

```java
import gg.jte.generated.precompiled.StaticTemplates;
import gg.jte.generated.precompiled.Templates;

Templates templates = new StaticTemplates(); // DynamicTemplates(engine) in development
// every @param is an argument, defaulted ones included
app.get("/decks/{deckId}", req -> WebResponse.html(
        templates.deck(service.deck(req.pathParamLong("deckId")), req.flashed("message")).render()));
```

- The page renders inside the handler: a template that throws reaches `app.exception(...)` (as jte's `TemplateException`), and after-route filters see a `Text` body, not a `Template`.
- `App.templates(...)` and its suffix are not involved.
- An edited `@param` changes the generated interface, so it takes a rebuild even with `DynamicTemplates`.

### Other engines

Each is a module of its own; `templates(renderer)` swaps it in.
All append their suffix (never checked for, so keep extensions out of template names), and all escape by default.

```java
app.templates(new FreeMarkerTemplates("freemarker")); // classpath:/freemarker/deck.ftlh, ${x?no_esc} opts out
app.templates(new HandlebarsTemplates("hbs")); // classpath:/hbs/deck.hbs, {{{x}}} opts out
app.templates(new ThymeleafTemplates("thymeleaf")); // classpath:/thymeleaf/deck.html, th:utext opts out
```

Each also has a constructor taking the engine's own configured object (`Configuration`, `Handlebars`, `TemplateEngine`) for helpers, dialects, or file-system loading — leave the engine-side suffix empty, since the renderer appends its own.
Any other engine is one lambda: `app.templates((template, model, out) -> mustache.compile(template + ".mustache").execute(out, model.asMap()));` — a renderer receives a `Model` and hands `model.asMap()` to an engine that takes a map.

## Static files

`classpath:/public/*` is served at the root without being asked; routes are matched first, so a route can shadow a file.
Every answer carries `ETag` and `Last-Modified` (reloads come back 304), with `Cache-Control: no-cache` by default. A file whose modification time is a build's stamp (before 2000, such as Jib's 1970-01-01T00:00:01Z) is tagged by a CRC-32 of its content and carries no `Last-Modified`.

```java
app.staticFiles("/assets"); // a different classpath root

app.staticFiles(StaticFiles.classpath("/public")
        .hostedPath("/assets") // classpath:/public/* at /assets/*
        .maxAge(Duration.ofDays(365)) // only for fingerprinted names
        .precompressed()); // app.css.br / app.css.gz answer app.css

app.staticFiles(
        StaticFiles.classpath("/public"),
        StaticFiles.directory(Path.of("/srv/uploads")) // a directory on disk, path-traversal guarded
                .hostedPath("/uploads")); // several roots read in order

app.staticFiles(); // serves nothing at all
```

`precompressed()` serves a `.br` or `.gz` sibling a build left next to the asset (brotli preferred), skipping siblings older than the file; `gzip()` still deflates what has no sibling.

## Server-Sent Events

`WebResponse.sse(...)` answers `text/event-stream`, one flushed event per call.
It is an ordinary GET route, so filters, `app.routes()`, and the request logger all cover it.

```java
app.get("/decks/{deckId}/events", req -> {
    long deckId = req.pathParamLong("deckId");
    return WebResponse.sse(stream -> {
        while (stream.isOpen()) {
            stream.id(String.valueOf(revision))
                  .event("due")
                  .send(Json.object().put("count", service.due(deckId)).toJson());
            Thread.sleep(1000);
        }
    });
});
```

- `send(data)` writes one event; `event(name)` names it and `id(...)` labels it for `Last-Event-ID` resume, both for the next `send` only; `comment(text)` is a heartbeat.
- `stream.retry(Duration.ofSeconds(2))` sets how long the browser waits before reconnecting; it is written and flushed on its own, not held for the next event, and a negative delay throws.
- The request holds its thread for the stream's lifetime — the virtual-thread executor (servers-and-deployment.md) is what makes many streams cheap.
- A client that went away surfaces as `SseStream.Closed` thrown from the write; `app.stop()` closes open streams first.
- Jetty idles out a quiet connection after 30 seconds: `stream.comment("ping")` on a timer keeps it alive.

## WebSocket

`spider-silk-jetty-websocket` (Jetty-only, deliberately) maps endpoints beside the routes via the server factory:

```java
import net.benelog.spidersilk.jetty.websocket.*;

new App()
        .get("/", req -> WebResponse.text("hi"))
        .server((app, port) -> new JettyServer(app, port)
                .customizeServer(new WebSockets()
                        .at("/echo", (request, response) -> new EchoSocket())
                        .idleTimeout(Duration.ofMinutes(5))))
        .start(8080);

final class EchoSocket implements WebSocketHandler {
    @Override public void onText(Session session, String message) {
        session.sendText(message, Callback.NOOP); // async; a real Callback notices failures
    }
}
```

- `WebSocketHandler` methods (`onOpen`, `onText`, `onBinary`, `onClose`, `onError`) all have do-nothing defaults; the factory builds one handler per connection, and callbacks are never concurrent per connection.
- Returning `null` from the factory refuses the upgrade with 403; the factory sees the full HTTP request (auth, subprotocols).
- Paths are Jetty's spec syntax (`/rooms/*`, `*.ws`), not `{name}` — read the path in the factory for variables.
- An upgrade leaves servlet dispatch: no filters, no `statusPage(...)`, no request logger, not in `app.routes()`, and `WebTest` cannot reach it.
  Prefer SSE when server-push over plain HTTP is enough.

## OpenAPI export

`spider-silk-openapi` turns `app.routes()` into an OpenAPI 3.1 document — a pure function, no reflection, no server needed:

```java
import net.benelog.spidersilk.openapi.OpenApi;

app.get("/openapi.json", req -> WebResponse.json(
        OpenApi.document("Flashcard API", "1.0.0", app.routes())));
```

- Narrow the list yourself when HTML pages sit beside the API: `app.routes().stream().filter(r -> r.path().startsWith("/api")).toList()`.
- A route whose pattern contains `*` throws `IllegalArgumentException` (no OpenAPI template for it) — filter it out visibly.
- Route descriptions become each operation's `summary`; `{name}` segments become required string path parameters; each operation carries a `200 OK`.
- Schemas, servers, and security are absent on purpose: none is derivable from a route.
