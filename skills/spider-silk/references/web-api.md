# The web API: routing, request, response, filters, errors

Contents: [Routing](#routing) · [Handlers](#handler-shapes) · [Request](#webrequest) · [Response](#webresponse) · [Filters and errors](#filters-and-errors) · [Sessions and flash](#sessions-and-flash) · [CORS, gzip, security headers](#response-wide-concerns) · [Request logging](#request-logging) · [Introspection](#route-introspection)

## Routing

Routes register on `App` (or a group) as one statement: `get`, `post`, `put`, `patch`, `delete`, `head`, `options`, each also as `(path, description, handler)`.

```java
app.get("/decks", decks::list); // this path, exactly
app.get("/decks/{deckId}", decks::show); // {deckId} matches one segment, never a slash
app.get("/files/{path*}", files::serve); // {path*} matches the rest: req.pathParam("path")
app.beforeRoute("/admin/*", req -> requireAdmin(req)); // matched routes under /admin
app.get("/api/decks", "List every deck", api::listDecks); // description, kept as data
```

- Patterns compare segment by segment; there are no regular expressions.
- A trailing `*` (only allowed last) matches the rest including nothing, so `/admin/*` covers `/admin` itself, and it captures nothing.
- A segment is a literal, `{name}`, a final `*`, or a final `{name*}`. Anything else throws `IllegalArgumentException` at registration, routes, filter paths, and `Cors.forPath` alike: `/admin/**`, `/admin*`, `/files/*.json`, `/y/{id`, `/files/{name}.json`.
- A trailing `{name*}` matches the same paths and binds them: `req.pathParam("path")` is `docs/a.txt` under `/files/docs/a.txt`, and `""` under `/files`. `/files/*` and `/files/{path*}` are the same shape, so only one of them registers.
- A trailing slash on the request is ignored.
- Registration order breaks ties, so register a literal route (`/study/today`) before a variable one (`/study/{mode}`).
- A route whose every request an earlier route of the same method already matches (same path, same shape with a variable renamed, or `/items/new` after `/items/{id}`) throws `IllegalStateException` at registration, naming both routes. An explicit `app.head` route is compared with earlier `head` routes only, because it answers HEAD before any GET route.
- A `null` handler throws `NullPointerException` at registration.
- No route: 404; wrong method: 405 with an `Allow` header; for GET/HEAD, static files are consulted before the 404.
- HEAD and OPTIONS are answered automatically (HEAD runs the GET and drops the body; OPTIONS answers with `Allow`); register `app.head`/`app.options` only to override, e.g. a CORS preflight.

Groups share a prefix; the group is a lambda argument, not ambient state, and prefixes resolve at registration:

```java
app.path("/api/decks", decks -> {
    decks.beforeRoute(req -> requireApiKey(req)); // guards matched routes in the group
    decks.get("", api::listDecks); // GET /api/decks ("" or "/" is the prefix itself)
    decks.get("/{deckId}", api::showDeck);
    decks.path("/{deckId}/cards", cards -> cards.get("", api::listCards)); // groups nest
});
```

## Handler shapes

`Handler` has one method, so all three shapes below are idiomatic; pick per route:

```java
app.get("/ping", req -> WebResponse.text("pong")); // lambda: no state worth a class

public class StatsAction implements Handler { // one class, one route ("Action")
    private final StatsService stats;
    public StatsAction(StatsService stats) { this.stats = stats; }
    @Override public WebResponse handle(WebRequest req) {
        return WebResponse.template("stats", Model.of("stats", stats.overview()));
    }
}
app.get("/stats", statsAction);

public class DeckController { // one class, several routes
    public WebResponse showDeck(WebRequest req) { ... } // public: registered from outside
    public WebResponse renameDeck(WebRequest req) { ... }
}
app.get("/decks/{deckId}", deckController::showDeck);
app.post("/decks/{deckId}/rename", deckController::renameDeck);
```

Never invent a `Controller` interface or a `register(App)` method: the whole routing table stays one visible list.

## WebRequest

```java
req.method(); req.path(); req.header(name); // header lookup ignores case
List<String> tags = req.headers("X-Tag"); // every value of a repeated header
Map<String, List<String>> all = req.headers(); // every header, all values
req.contentType(); req.queryString(); // null when the request carried none
req.isSecure(); req.scheme(); req.host(); req.remoteAddress();
// scheme() + "://" + host() + path() = the absolute URL; host() carries a non-default port
req.raw(); // the servlet request; escape hatch only

long id = req.pathParamLong("deckId"); // non-numeric -> 400
String name = req.pathParam("name");
Direction d = req.pathParamEnum("direction", Direction.class);

String q = req.param("q"); // missing -> 400
String search = req.paramOrNull("q"); // missing -> null; param(name, null) does not compile
long page = req.paramLong("page", 1); // default covers absence, not garbage
boolean archived = req.paramBoolean("archived", false); // "true"/"false" only
LocalDate since = req.param("since", LocalDate::parse); // any other type: a parser
UUID owner = req.param("owner", UUID::fromString); // 400 on IllegalArgumentException or DateTimeException
int page = req.param("page", Integer::parseInt, 1);
int deckId = req.pathParam("deckId", Integer::parseInt); // path variables take one too; "yes" -> 400
List<String> tags = req.params("tag"); // repeated values; empty list when absent

String p = req.queryParamOrNull("page"); // query string only, null when absent
String n = req.formParam("name"); // form body only, missing -> 400
List<String> t = req.formParams("tag");
LocalDate due = req.formParam("due", LocalDate::parse); // one source, a parser: absent -> 400
int pg = req.queryParam("page", Integer::parseInt, 1); // ...or the default; the other source never counts

String theme = req.cookie("theme"); // null when absent
Map<String, String> all = req.cookies();

String body = req.body(); // read once, kept: a filter's read leaves it for the handler; over 1MB -> 413
JsonValue json = req.bodyJson(); // unparseable -> 400
NewDeck deck = req.bodyJson(NEW_DECK_READER); // reader rejection -> 400
Stream<Card> cards = req.bodyNdjson(CARD_READER); // lazy; a bad line -> 400 naming it, a line over 1MB -> 413
InputStream in = req.bodyStream(); // unread bytes, for another library's parser; no size limit
BufferedReader r = req.bodyReader(); // unread characters; never mixed with body() or each other
UploadedFile file = req.file("file"); // missing part or not multipart -> 400
UploadedFile avatar = req.fileOrNull("avatar"); // optional upload; null when absent, never when refused
List<UploadedFile> pages = req.files("pages"); // one field, several files; empty when none
// all three: over the multipart limit (10MB a file and a request by default; the server's multipart(...) raises it) -> 413, a body that will not parse -> 400
// UploadedFile: fileName(), contentType(), size(), bytes(), text(), inputStream(), writeTo(path); the last two hold nothing in memory
// fileName() is the client's text, unchecked: write to dir.resolve(UUID.randomUUID() + ext), never dir.resolve(fileName())
```

Content negotiation reads `Accept` for you and answers one of the offered strings (406 when the caller takes none, first candidate when no `Accept` was sent), adding `Vary: Accept` automatically:

```java
app.get("/decks", req -> switch (req.accepts("text/html", "application/json")) {
    case "application/json" -> WebResponse.json(deckService.decks(), Codecs::writeDecks);
    default -> WebResponse.template("decks", Model.of("decks", deckService.decks()));
});
```

## WebResponse

Immutable value: every method returns a new response, so chains compose and after-filters can rewrite.
Cookies are copied on the way in and on the way out of `cookies()`, and a template model is an immutable `Model` (nulls kept); `bytes` arrays and stream writers are handed over, not copied.

```java
// Bodies
WebResponse.html(page); WebResponse.text(s); WebResponse.bytes("application/pdf", pdf);
WebResponse.rawJson(text); WebResponse.json(jsonValue); WebResponse.json(value, writer); // rawJson: text that is JSON already; the writer may be a generated DeckJson.CODEC
WebResponse.jsonArray(sink -> ...); WebResponse.ndjson(sink -> ...); // written a value at a time, see content.md
WebResponse.template("deck"); // name carries no extension
WebResponse.template("deck", Model.of("deck", deck));
WebResponse.stream("text/csv", out -> exporter.write(out));
WebResponse.file(path); // type from the name, length from the file; not a readable file -> UncheckedIOException, never a 404: that is the handler's line
WebResponse.sse(stream -> ...); // see content.md
WebResponse.raw((servletReq, servletRes) -> ...); // full servlet control, rare

// Statuses and redirects
WebResponse.empty(); WebResponse.empty(HttpStatus.FORBIDDEN); WebResponse.noContent();
WebResponse.redirect("/decks/" + id); // 302
WebResponse.redirect("/decks", HttpStatus.SEE_OTHER); // 303, after a POST
WebResponse.redirect("/new-home", HttpStatus.MOVED_PERMANENTLY); // non-3xx status rejected

// Building on
response.status(HttpStatus.CREATED).header("Location", "/api/decks/1")
        .contentType("text/plain").vary("Accept-Language").attachment("export.csv")
        .cookie("theme", "dark") // Path=/, HttpOnly, SameSite=Lax
        .cookie("token", value, Duration.ofDays(7))
        .expireCookie("stale"); // Set-Cookie stale=; Max-Age=0: the browser deletes it (removeCookie before 1.2.0)
// cookie(jakarta.servlet.http.Cookie) for Secure, Domain, SameSite=None
// a value with a space, ; , \ " or non-ASCII throws IllegalArgumentException: Base64.getUrlEncoder() it first

// Reading back (assertions, filters); cookies() hands out copies
response.status(); response.header(name); response.headers(); response.cookies(); response.body();
response.header("content-type"); // names compare without regard to case
```

`body(replacement)` preserves headers.
Remove or update old body metadata (`Content-Length`, `ETag`, `Last-Modified`, `Content-Encoding`) with `withoutHeader(name)` when the content changes.
Set the new content type explicitly when needed.

Header names are case-insensitive both ways: `header("content-type", ...)` over a `Content-Type` replaces the value and keeps the first name and its position, so `headers()` is one value per field, in the order they were set.
A header that has to be sent more than once — two `Link` lines in one answer — is out of scope: cookies have `cookie(...)` / `cookies()`, and everything else repeated is written through `WebResponse.raw((req, res) -> res.addHeader(...))`.

`body()` is a sealed `WebResponse.Body` (`Empty`, `Text`, `Bytes`, `Template`, `Streamed`, `Sse`, `Raw`), so a `switch` needs no default and tests assert without a servlet response.

## Filters and errors

```java
app.beforeRoute("/admin/*", req -> req.session().get("user") == null
        ? WebResponse.redirect("/login") // answers here; the route never runs
        : null); // null = carry on

app.afterRoute("/api/*", (req, res) -> res.header("Cache-Control", "no-store")); // a route that completed; return res to leave alone

app.responseFilter((req, res) -> res.header("X-Request-Id", requestId())); // every answer: early, error, 404, static file

app.exception(NoSuchDeckException.class,
        (req, e) -> WebResponse.text(e.getMessage()).status(HttpStatus.NOT_FOUND));

app.statusPage(HttpStatus.NOT_FOUND, req -> WebResponse.template("not-found", Model.of("path", req.path())));

// A guard hands what it resolved to the handler through the request's attributes
app.beforeRoute("/api/*", req -> {
    User user = users.byToken(req.header("Authorization"));
    if (user == null) {
        throw new HttpException(HttpStatus.UNAUTHORIZED, "Unknown token");
    }
    req.attributes().set("user", user);
    return null;
});
app.get("/api/me", req -> {
    User user = req.attributes().get("user", User.class); // null when absent; wrong type -> IllegalStateException here (500)
    return WebResponse.text("Signed in as " + user.name());
});

// One JSON shape for every error: one status page, registered for every error status
Handler problem = req -> WebResponse.json(Json.object()
        .put("status", req.errorStatus().code())
        .put("message", req.errorMessage()));
for (HttpStatus status : HttpStatus.values()) {
    if (status.code() >= 400) {
        app.statusPage(status, problem);
    }
}
```

- `afterRoute` sees only a route that returned normally; `responseFilter` sees every response (before-filter answers, exception answers, 404/405, OPTIONS, static files), runs before CORS/security headers/gzip, and a filter that throws goes to `exception`/`error` without the filters running again. Authorization uses `beforeRequest` for every matching request, including static files and missing routes, or `beforeRoute` for a matched route with path variables. `afterRoute` and `responseFilter` reject null results as programming errors.
- `beforeRequest(filter)` / `beforeRequest(path, filter)` runs before routing, including automatic OPTIONS, and has no path variables. Return null to continue or a response to stop. Its errors and early responses use the normal response pipeline. Route groups support the same two forms.
- `exception(Type, handler)` runs the handler for the most specific registered type the exception is an instance of, in any registration order.
- Map a status to an exception type the application defines (`NoSuchDeckException`), never to `IllegalArgumentException`: the JDK and the framework throw that for programming errors too, and a 404 handler for it hides those bugs.
- Bad input never reaches an application handler: a body that is not JSON, a body a reader rejects, and a parameter that does not parse are already a 400 `HttpException`, so do not register `exception(JsonException.class, ...)` or `exception(IllegalArgumentException.class, ...)` to get a 400.
- Register everything before `app.start(...)`: a route, filter, or setting added while an `AppServlet` serves the app (embedded, a server started directly, or an external container) throws `IllegalStateException`; `stop()` reopens it.
- `app.cors(...)`, `app.gzip(...)`, `app.securityHeaders(...)`, `app.staticFiles(...)`, and `app.bodyLimits(...)` copy the value they are given, so changing it afterwards does nothing.
- `throw new HttpException(HttpStatus.UNAUTHORIZED, "...")` rejects from anywhere and lets `statusPage(status, ...)` render the body. It passes a handler for a broader type (`RuntimeException`, `Exception`) by; only `exception(HttpException.class, ...)` or a handler for a subtype catches it.
- `statusPage(status, handler)` fills the body for any response that ended on that status with no body (router 404s, `HttpException`, `WebResponse.empty(status)`); a response that already carries a body is left alone.
- Inside a status page's handler, `req.errorMessage()` is the plain-text message the framework would have used (null for a handler's bare `WebResponse.empty(status)`), and `req.errorStatus()` is the status being filled; `errorStatus()` is null everywhere else.
- One error shape for a JSON API is the loop above: one handler registered as the status page of every status from 400 up. It covers both ways an error arrives. Exceptions (an `HttpException` the app or the framework throws for a bad parameter, a bad body, a body over the limit, a dot segment, a 406; anything uncaught as the 500) pass `exception(...)` first; bare statuses (the router's 404 and 405, `WebResponse.empty(status)` from a handler or filter) never do. So it needs no `exception(HttpException.class, ...)` or `exception(Exception.class, ...)`, and the uncaught 500 stays in the servlet log. An exception handler that maps an app exception to a status throws `new HttpException(status, e.getMessage())` so the answer takes the shape. A status left out of the loop stays `text/plain`, and so does the 500 for a body that fails while it is written or a status page that throws.
- HTML pages and JSON under `/api` share the one status page through a branch on `req.path().startsWith("/api/")`. Do not branch on `req.accepts(...)` there: for a caller that takes none of the types it throws its 406 inside the status page, which turns into a plain-text 500; `req.acceptedTypes()` never throws. There is no path-scoped `statusPage` and no `statusPage(handler)` catch-all.
- `req.attributes()` carries a value from a filter to the handler within one request (the caller a token or an API key resolves): `set(key, value)`, `get(key, Class<T>)`, `get(key)`, `remove(key)`, as on `req.session()`. The values are the servlet request's attributes, so a filter before routing, the handler, a status page, a response filter, and the request logger all see them, and `raw().setAttribute` is never needed. Keys starting `net.benelog.spidersilk.` are the framework's own and throw `IllegalArgumentException`. A value the next request needs goes in the session instead.

## Sessions and flash

```java
req.session().set("user", user); // writing creates the session on demand
User user = req.session().get("user", User.class); // reading never creates one; null when absent; wrong type -> IllegalStateException here (500)
User same = req.session().get("user"); // caller's cast; wrong type fails on the assignment
req.session().remove("user"); // session().set(key, null) does the same
req.session().invalidate(); // logging out; no session = nothing to do

// Post/Redirect/Get: a flash value is visible exactly once, on the request after the redirect
req.flash("message", "Imported 12 cards.");
return WebResponse.redirect("/decks/" + id, HttpStatus.SEE_OTHER);
// ...then in the GET handler:
String message = req.flashed("message"); // null for a key nobody flashed
```

Sessions are the servlet container's, on by default (`JettyServer` can turn them off with `sessions(false)`; Tomcat and Undertow cannot).
The session cookie is `HttpOnly` and `SameSite=Lax` on all three servers; another value goes through the server's customizer (Jetty `customizeContext(c -> c.getSessionHandler().setSameSite(HttpCookie.SameSite.STRICT))`, Tomcat an initializer that calls `getSessionCookieConfig().setAttribute("SameSite", ...)`, Undertow `customizeDeployment(d -> d.getServletSessionConfig().setAttribute("SameSite", ...))`).

Cross-site request forgery: `SameSite=Lax` keeps the session cookie off a POST another site sends, but not off a request from another origin on the same site, a GET (so state never changes on GET), or a deployment that sets `SameSite=None`.
Core has no CSRF type or token; a `beforeRequest` filter refuses an unsafe method a browser marks as cross-origin, and lets through a client that sends neither header (curl, another server, `WebTest`):

```java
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
```

Behind a TLS proxy the `Origin` fallback needs the server's forwarded-header setup, or `req.scheme()` reads `http`.
`bodyJson` reads a `text/plain` body, or one with no `Content-Type`, which another site can send without a preflight, so a JSON endpoint behind the session needs the same filter.

## Forms that fail validation

A refused form answers the same template again with the message and the values as typed, under 422; a form that passes redirects (Post/Redirect/Get, success message through `flash`).

```java
public WebResponse createDeck(WebRequest req) {
    String name = req.param("name", ""); // absent reads as blank, so it meets the same check
    try {
        Deck deck = deckService.createDeck(name); // the service holds the rule and throws InvalidInputException
        return WebResponse.redirect("/decks/" + deck.id());
    } catch (InvalidInputException e) {
        return homeAction.page(req, name, e.getMessage()) // the same template and model, plus the typed name and the message
                .status(HttpStatus.UNPROCESSABLE_CONTENT);
    }
}
```

- `formParam(name)` is not the check: it answers 400 as `text/plain` for an absent field, which a browser never produces for a text input, and an empty or blank field passes it as a supplied value.
- A rule about the data (a length the column holds, a unique name) lives in the service, which throws an exception type the application defines; the handler that can show the form catches it, and `app.exception(Type, ...)` answers it with 422 for the other routes (a JSON API).
  A check about one form only (two passwords match) sits in its handler.
  Core has no `Validator` or result type, and the code you write must not add one.
- The template puts the typed value back with `value="${name}"`, escaped like any `${}`, and shows the message beside the field; `required` and `maxlength` are a convenience a non-browser client ignores, never the check.
- Test the handler without rendering: cast `response.body()` to `WebResponse.Template` and assert on `status()`, `name()`, and `model().asMap()`.

## Response-wide concerns

CORS, compression, and security headers are named on `App`, not registered as filters, because they must also reach answers no route-scoped filter sees (preflights, 404s, static files, error pages).
They run after `responseFilter`, so a response filter cannot undo them, and each value is copied when registered.
Nothing is on until it is named.

```java
app.cors(Cors.allowOrigin("https://app.example.com", "https://admin.example.com")
        .forPath("/api/*") // default "/*"
        .allowCredentials() // incompatible with anyOrigin(): throws
        .exposeHeaders("X-Total-Count")
        .maxAge(Duration.ofHours(1)));
// Cors.anyOrigin() answers *, right for a public read-only API
// Preflights are answered automatically, methods taken from the routing table

app.gzip(); // or app.gzip(Gzip.defaults().minBytes(4096).types("text/", "application/json"))
// SSE and raw are never compressed; streams compress on the fly; Vary: Accept-Encoding handled

app.securityHeaders(); // nosniff, X-Frame-Options: DENY, Referrer-Policy
app.securityHeaders(SecurityHeaders.defaults()
        .frameOptions("SAMEORIGIN")
        .hsts(Duration.ofDays(365)) // only sent over HTTPS; start short
        .contentSecurityPolicy("default-src 'self'")
        .permissionsPolicy("camera=()")
        .header("X-Robots-Tag", "noindex"));
// A response that set one of these headers itself keeps its own value

app.bodyLimits(BodyLimits.defaults() // on without the call: 1MB body, 1MB per NDJSON line
        .maxBytes(8 * 1024 * 1024) // body() and bodyJson(), in bytes; over it -> 413
        .maxNdjsonLineBytes(64 * 1024)); // one bodyNdjson line; the number of lines is free
// BodyLimits.unlimited() lifts both; bodyStream()/bodyReader(), forms, and multipart are never counted
```

CORS is a browser rule about what a script may read; authentication stays a before-filter's job.

## Request logging

```java
app.requestLogger((req, completion) -> logger.info("{} {} -> {} ({}ms)",
        req.method(), req.path(), completion.statusCode(), completion.took().toMillis()));
```

`RequestCompletion.statusCode()` reports the servlet status after writing.
`response()` is the response definition and may differ from a raw writer's output.
`took()` is the elapsed Duration, and `writeFailure()` / `writeFailed()` record an exception during decoration or writing independently of status.
A write failure can leave a 200 after commitment or cause a 500 before commitment.
`thrown()` / `threw()` report what a handler, a filter, or a template threw, whether an exception handler answered it or the framework's 500 did; null for an `HttpException`, which is a status rather than a failure.
An `Error` such as `AssertionError` is answered with the framework's 500 and reported the same way, so `thrown()` and `writeFailure()` are a `Throwable`.
Read it with `statusCode()`: a 400 is the caller's mistake, a 500 the application's.
`req.route()` there is the route that answered (null for a static file, 404, 405, OPTIONS), so a metric or a span groups by `req.route().path()`.
`req.body()` there answers the text a filter or handler already read.
Core carries no logging framework — which logger and format is the application's call.

## Logging

The framework itself logs only failures, and only to the servlet log (`GenericServlet.log`): `Error while handling request`, `Error handler failed for status N`, `Failed while writing the response`, and `Request logger failed`.
The container decides where that goes: Jetty through slf4j at WARN under `org.eclipse.jetty.server.handler.ContextHandler.ROOT`, Tomcat through `java.util.logging` at SEVERE, Undertow through JBoss Logging at ERROR under `io.undertow.servlet`.
Jetty brings `slf4j-api` and no backend, and without one slf4j discards every line, so add exactly one:

```groovy
implementation 'org.slf4j:slf4j-api:2.0.19'
runtimeOnly 'ch.qos.logback:logback-classic:1.6.5' // Logback, reads logback.xml
// runtimeOnly 'org.apache.logging.log4j:log4j-slf4j2-impl:2.26.1' // Log4j, reads log4j2.xml
// runtimeOnly 'org.slf4j:slf4j-jdk14:2.0.19' // JDK logging, -Djava.util.logging.config.file=...
```

Logback without a `logback.xml` prints DEBUG and above, about two hundred Jetty lines at startup alone.
This `src/main/resources/logback.xml` keeps the console to INFO, where Jetty's startup lines (the port in the connector's `Started` line) and each `Error while handling request` at WARN with its stack trace still appear:

```xml
<configuration>
    <appender name="CONSOLE" class="ch.qos.logback.core.ConsoleAppender">
        <encoder>
            <pattern>%d{HH:mm:ss.SSS} %-5level [%thread] %logger{36} - %msg%n</pattern>
        </encoder>
    </appender>

    <logger name="org.eclipse.jetty" level="INFO"/>

    <root level="INFO">
        <appender-ref ref="CONSOLE"/>
    </root>
</configuration>
```

On Tomcat with Logback or Log4j, add `org.slf4j:jul-to-slf4j` and call `SLF4JBridgeHandler.removeHandlersForRootLogger(); SLF4JBridgeHandler.install();` before starting the server; never combine it with `slf4j-jdk14`.
Undertow needs no bridge.
In a native image, add the backend's configuration file to `resources.includedPatterns`; for JDK logging, load it with `LogManager.getLogManager().readConfiguration(...)` from the classpath in `main`, because the binary ignores `-Djava.util.logging.config.file`.

## Route introspection

`app.routes()` is an immutable snapshot of `record Route(String method, String path, String description)`, in registration order, with group prefixes resolved; `{name}` segments are OpenAPI path-template syntax verbatim.
`app.hooks()` lists filters, status pages, and response filters the same way, as a sealed `Hook` (`BeforeRequest(path)`, `BeforeRoute(path)`, `AfterRoute(path)`, `StatusPage(status)`, `EveryResponse()`); an exhaustive `switch` needs all five cases.
A route registered without a description reports `""`, not null.
The automatic HEAD/OPTIONS answers and `exception(...)` handlers are not listed.
`req.route()` reports the entry that answered the current request, set from `beforeRoute` through the request logger and null before routing or where nothing matched; a HEAD answered by a GET route reports the GET route.
Build on the list directly (a `/_routes` page, audits) or hand it to `spider-silk-openapi` — see content.md.
