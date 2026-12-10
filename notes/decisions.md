# Design Decisions

Why Spider Silk has the shape it has: each decision, its reason, and what was rejected on the way.
What each thing *does* is the [manual](https://spider-silk.benelog.net).

- The numbers are load-bearing: the write-ups cross-reference each other by number.
- The [rejected list](#rejected--decisions-with-the-reason) at the end closes questions that would otherwise be asked again.
- Open items live in the [issue tracker](https://github.com/benelog/spider-silk/issues), one issue per item, each with the condition that would make it worth doing.

## Index

| # | Decision | Outcome |
|---|---|---|
| 1 | Embedded Jetty, `start`/`stop`/`join`/`port` | ✅ shipped |
| 2 | `WebServer` / `WebServerFactory` seam for other servers | ✅ shipped |
| 3 | Jetty settings + `customizeServer`/`Context`/`HttpConfiguration` | ✅ shipped |
| 4 | Path-scoped `before`/`after` with trailing-`*` patterns | ✅ shipped |
| 5 | `path(prefix, group -> ...)` route groups, nestable | ✅ shipped |
| 6 | `error(status, handler)` + `req.errorMessage()` | ✅ shipped |
| 7 | `WebTest.test(app, client -> ...)` harness | ✅ shipped |
| 8 | `JsonCodec<T>` seam | ✅ shipped |
| 9 | Static files: cache headers, hosted path | ✅ shipped |
| 10a | Cookies and repeated parameters | ✅ shipped |
| 10b | `formParam` distinct from query, HEAD/OPTIONS | ✅ shipped |
| 11 | Request logging hook | ✅ shipped |
| 12 | Graceful shutdown on by default | ✅ shipped |
| 13 | Route introspection: `routes()` and `guards()` → overview page, OpenAPI export | ✅ shipped |
| 14 | Router indexed by method and first segment | ✅ shipped |
| 15a | SSE: event framing over the servlet response | ✅ shipped |
| 15b | WebSocket in core | ❌ rejected |
| 15c | WebSocket as `spider-silk-jetty-websocket`, outside core | ✅ shipped |
| 16 | Virtual threads | ✅ shipped |
| 17 | Split `spider-silk-test` out of core | ✅ shipped |
| 18 | `WebContext` split into `WebRequest` + sealed `WebResponse` | ✅ shipped |
| 19 | Example: no `Controller` interface, one routing table | ✅ shipped |
| 20 | `TestRequest` in `spider-silk-test`, and no mock library | ✅ shipped |
| 21 | `HttpStatus`: an enum, not an int | ✅ shipped |
| 22 | `spider-silk-tomcat`, with Jetty still the default | ✅ shipped |
| 23 | `spider-silk-undertow`, the third server | ✅ shipped |
| 24 | `redirect` defaults to 302, and only accepts a 3xx | ✅ shipped |
| 25 | `spider-silk-gradle-plugin`: packaging conventions | ✅ shipped |
| 26 | `spider-silk-maven-parent`: a parent POM, not a Maven plugin | ✅ shipped |
| 27 | CORS, gzip, and security headers named on `App`, not filters or plugins | ✅ shipped |
| 28 | Content negotiation: `accepts(...)` answers with a type, not a serializer | ✅ shipped |
| 29 | `spider-silk-openapi`: the route list as an OpenAPI document, outside core | ✅ shipped |
| 30 | Route descriptions: an overload, not an annotation | ✅ shipped |
| 31 | Pre-compressed `.br`/`.gz` siblings, named on `StaticFiles` | ✅ shipped |
| 32 | One name for the group id, the package root, and the module name | ✅ shipped |
| 33 | Streamed JSON and NDJSON, on the `Stream` body already there | ✅ shipped |
| 34 | Six places the contract and the behaviour disagreed | ✅ shipped |
| 35 | The content type first, on every body that takes one | ✅ shipped |
| 36 | The request first in `ExceptionHandler`, as in every other handler | ✅ shipped |
| 37 | `RequestLogger` reports a `Duration`, not a count of milliseconds | ✅ shipped |
| 38 | `param(name, parser)`: one seam for every type with no named form | ✅ shipped |
| 39 | `WebResponse.file(Path)`, with the content-type table kept private | ✅ shipped |
| 40 | Read-only delegates for what only `raw()` reached | ✅ shipped |
| 41 | `sessionAttr(key, Class<T>)` and `invalidateSession()` | ✅ shipped |
| 42 | Uploads that stream, an optional upload as null, and `files(name)` | ✅ shipped |
| 43 | A named tail variable, `/files/{path*}`, read with `pathParam` | ✅ shipped |
| 44 | `JsonObject` iterates as members, with `optObject`/`optArray` and `isString`/`isNumber`/`isBoolean` beside it | ✅ shipped |
| 45 | `SseStream.retry(Duration)`, written where it is called | ✅ shipped |
| 46 | Response header names compare case-insensitively, and stay single-valued | ✅ shipped |
| 47 | `setSessionAttr` for the write, and `paramOrNull` for the optional string | ✅ shipped |
| 48 | `queryParam(name, parser)` and `formParam(name, parser)`: a parser on a named source | ✅ shipped |
| 49 | `body()` keeps the text it read, and the unread body goes out once | ✅ shipped |
| 50 | A response copies its cookies and its template model, and not its bytes | ✅ shipped |
| 51 | Registration closes when a servlet is initialized, and settings are copied when registered | ✅ shipped |
| 52 | `responseFilter(filter)`: one filter that sees every response, before CORS, security headers, and gzip | ✅ shipped |
| 53 | Explicit filter scope, parameter absence, response mutation, and transmission results | ✅ shipped |
| 54 | Nullness in the signatures: JSpecify `@NullMarked` packages, checked by NullAway | ✅ shipped |
| 55 | Releases go to Maven Central from a tag, as one signed bundle | ✅ shipped |
| 56 | `req.route()` reports the route that answered | ✅ shipped |
| 57 | An `HttpException` passes a broader exception handler by | ✅ shipped |
| 58 | `RequestCompletion` carries the exception the request was answered for | ✅ shipped |
| 59 | A pass over names a first reader guesses wrong, taken as a breaking 1.2.0 | ✅ shipped |
| 60 | `body()` and each `bodyNdjson` line bounded in bytes, 1MB by default | ✅ shipped |
| 61 | A body that fails after commit aborts the transfer | ✅ shipped |
| 62 | Strict RFC 8259 parsing, whole numbers read from the token's digits | ✅ shipped |
| 63 | A body the container or the JVM cannot read is a 4xx, never a 500 | ✅ shipped |
| 64 | A modification time before 2000 is a build's stamp, and the tag comes from the content | ✅ shipped |
| 65 | The application's own shutdown hook closes open SSE streams | ✅ shipped |
| 66 | An `Error` is answered and reported as an exception is | ✅ shipped |
| 67 | Closing an SSE stream does not wait for a blocked write | ✅ shipped |
| 68 | A header value core writes is made valid, or refused, where it is set | ✅ shipped |
| 69 | A body goes to one reader, and a HEAD under gzip carries no length | ✅ shipped |
| 70 | A request path is refused alike on every server | ✅ shipped |
| 71 | A second pass over shapes a first reader guesses wrong: `expireCookie`, `@CheckReturnValue`, `event(name)`, `StaticFiles.classpath`, `Model.of` | ✅ shipped |
| 72 | jte is the default engine, with its costs against the other engines that compile | ✅ shipped |
| 73 | A template takes an immutable `Model`, and a `Map` comes out only at the engine's edge | ✅ shipped |
| 74 | `spider-silk-opentelemetry-agent`: the matched route as the span's `http.route` | ✅ shipped |
| 75 | `WebResponse.json` answers with `Bytes`, written as UTF-8 straight from the tree | ✅ shipped |
| 76 | One byte-level JSON engine, with hand-written and generated mappings on top of it | ✅ shipped |
| 77 | `silk-json`, a JSON library tied to nothing, which core is built on | ✅ shipped |
| 78 | `WebResponse.json` answers with a `Json` body, written into the thread's buffer and sent from there | ✅ shipped |
| 79 | Java 25 is the floor | ✅ shipped |
| 80 | `silk-json-jsonp`: JSON-P 2.1 on silk-json, a module apart from core | ✅ shipped |
| 81 | `silk-json-jsonb`: every part of JSON-B that needs no reflection, and the rest left out | ✅ shipped |
| 82 | Malformed pattern segments and routes an earlier route covers throw at registration | ✅ shipped |
| 83 | Each server takes the port in its constructor, so a factory cannot drop it | ✅ shipped |
| 84 | The session cookie is `SameSite=Lax` on every server, and the CSRF check is a filter the manual prints | ✅ shipped |
| 85 | The default multipart configuration caps a file and a request at 10MB | ✅ shipped |
| 86 | `req.attributes()`: request attributes as one object, in the shape the session has | ✅ shipped |
| 87 | `req.errorStatus()`, so one status page answers every status in one shape | ✅ shipped |
| 88 | `TestForm` for a multipart or repeated-field form, and a `WebTest` body that may throw | ✅ shipped |
| 89 | A refused form answers its page again under 422, with the rule in the service | ✅ shipped |
| 90 | `JteTemplates.directory(path)` and `JteTemplates.precompiled()`, beside the constructors | ✅ shipped |

Ninety-two of the ninety-three shipped.
The exception, 15b, is a decision rather than a gap.
"WebSocket / SSE" split into 15a–15c because SSE is HTTP and rides through `AppServlet`, while WebSocket is a protocol upgrade that does not.

## 1–7 · Server, lifecycle, routing, and the test harness

### 1. Embedded Jetty and lifecycle

`start(port)` binds and returns rather than blocking, because Jetty's threads are non-daemon and hold the JVM up.
`start(0)` plus `port()` makes tests portable.

### 2. Server seam

`WebServer` is four methods, and `App.server(factory)` swaps the implementation.

Rejected: `ServiceLoader`, which is reflection and classpath discovery.

### 3. Jetty configuration

Commonly tuned settings are methods, and three customizers reach the real Jetty objects for the rest.
Sessions default on, because `req.flash`/`req.sessionAttr` need them.

### 4. Path-scoped filters

A before-filter that returns a response ends the request, so the handler cannot answer a caller the guard turned away.

- Item 18 made the halt a signature: returning a value halts, returning nothing continues.
  It used to be inferred from a `bodyWritten` flag.
- `WebResponse.empty(401)` still halts, since it is an answer.
- A filter that only reads does not halt.

### 5. Route groups

`app.path("/api", api -> ...)` passes the group as an argument.

Rejected: Spark's static-import equivalent, whose process-global prefix rules out two apps per JVM.

### 6. Status-code error handlers

One place renders a 404 or 500, whatever set the status.

- A response that already carries a body is left alone, which the sealed `WebResponse.Body` states without sniffing the servlet response.
- `error(HttpStatus.NOT_FOUND, handler)` names the status, as `redirect(url, HttpStatus.MOVED_PERMANENTLY)` does in decision 24.

Rejected: per-status shorthands such as `notFound(handler)`, which existed and went.

- The shorthand hides the status, the one thing the call should say.
- A reader who has seen `notFound` expects `serverError` beside it, and the 500 page is written as often as the 404.

### 7. Test harness

`WebTest.test(app, client -> ...)` returns the JDK's raw `HttpResponse`, so the project keeps its own assertion library.

## 8–12 · JSON, static files, the request API, logging, shutdown

### 9. Static file caching

`StaticFiles.directory(path)` serves a directory on disk, because uploads and mounted volumes are not on the classpath.

- **`staticFiles(StaticFiles...)` takes several roots.**
  A deployment that wants a directory usually has jar assets too.
  The first root in order that holds the file answers, and `staticFiles()` with no arguments turns serving off.
- **The traversal guard is core's, not the container's.**
  Jetty and Tomcat reject `..` with a 400 before the servlet, and Undertow does not.
  `StaticFiles` serves only a regular file whose real path, links followed, lies under the root's real path, and all three modules' acceptance tests assert it.
  Anything else is a 404 that does not say why.
  A symlink out of the uploads directory is therefore refused with no configuration flag.
- **The root is read per request.**
  A volume mounted after start-up needs no restart, and an unmounted one 404s instead of failing to boot, as an empty classpath root already did.

Left out: pre-compressed `.gz`/`.br` variants, until someone deploys behind something that does not already provide them.

### 8. `JsonCodec<T>` seam

Codecs stay hand-written, so the mapping stays visible, but they are no longer re-inlined in every handler.

- **Two interfaces, not one.**
  Most codecs are write-only and would otherwise fill `read` with `UnsupportedOperationException`.
  Each half is a SAM and therefore a lambda, and `JsonCodec.of(writer, reader)` combines them.
- **Codecs live in the web layer, not on the record.**
  A codec on `Deck` would make the domain import `net.benelog.spidersilk.json.Json` to state its own wire format.
  Core ships only the interfaces, and the example shows where codecs sit.
- **Collections compose** through `JsonWriter.list(...)` and friends, by function composition.
- **`read` throws, and `req.bodyJson(reader)` turns `IllegalArgumentException` into a 400**, the same contract as `pathParamLong`.

Rejected: a `Result` or `Validator` type in core, since business rules already throw from the service layer.

### 10a. Cookies and repeated parameters

The convenience cookie forms default to `Path=/`, `HttpOnly`, and `SameSite=Lax`, since a server-set cookie is rarely one a script should read.
`params(name)` returns an empty list when nothing matched, because an unchecked checkbox group is an answer, not a 400.

### 10b. The rest of the request API

The query string is parsed here, because the servlet API merges it with the form body.

- `formParam` subtracts the query values **by count, not by position**, so a name in both places still splits correctly.
- HEAD runs the GET route and drops the body, so the headers match the GET's.
  `AppServlet` overrides `service` instead of using `HttpServlet`'s HEAD machinery, so this holds on any container.
- OPTIONS answers from the router, and `head`/`options` register a route when the automatic answer is wrong.

### 11. Request logging hook

The hook is one lambda, with no logging framework in core.

- It runs in a `finally` around the whole dispatch, after the error handler, so it reports the status actually sent.
- A logger that throws goes to the servlet log, since the response is already out and must not break.

### 12. Graceful shutdown

Graceful shutdown is on by default, and each half can be turned off.

- Any stop timeout made `stop()` wait it out for idle keep-alive connections and then throw.
  `ServerConnector.setShutdownIdleTimeout` limits the drain to requests in flight.
- The hook is Jetty's `setStopAtShutdown`, one per JVM and deregistered on stop, so a suite starting a server per test does not accumulate hooks.

## 13–16 · Introspection, routing index, streaming, threads

These decide whether this is more than a teaching framework.

### 13. Route introspection *(the differentiator)*

`app.routes()` reads back the list the dispatcher walks, as data and with no reflection, where Javalin needs a plugin.

- **The handler is left out**, since a lambda's only name is what reflection digs out of its synthetic class.
  `PathPattern` stays package-private: plain strings are exposed, not a matching engine.
- **Descriptions waited on a need.**
  `PathPattern`'s `{deckId}` is OpenAPI's path-template syntax, so the minimal shape already yielded a valid document.
  A description means a parameter on all seven registration methods of `App` and `RouteGroup`, an annotation with the reflection taken out.
  The need arrived with 29, and decision 30 added the overloads without changing `routes()` or the export.
  Response types stay out, for the reason 29 gives.
- **The overview page and the OpenAPI export are not in core.**
  A spec format and its version drift are not the web tier's.
  The export became a module, decision 29.
  The overview page stays in the example, since a page is a template and a look.
- **`guards()` lists the filters and handlers beside `routes()`**, read off the same registrations.
  - It is a sealed `Guard` of `Before(path)`, `After(path)`, and `Error(status)`, because one record with a half-null component would misreport a path scope or a status scope.
  - Decision 4's trailing `*` is reported verbatim, and matching stays the dispatcher's job.
  - `exception(Type, handler)` handlers stay out, since neither a path nor a status describes a type scope.
- **The automatic HEAD and OPTIONS answers are not listed**, since `routes()` lists only what was registered.

### 14. Router indexing

Routes are bucketed by method and first literal segment, and a lookup merges candidates **by registration index**.
The tie-break is unchanged from the full scan: `/study/today` registered before `/study/{mode}` still wins.

### 15a. SSE

`text/event-stream` is plain HTTP through `AppServlet`, so a servlet deployment gets it too, which is why this is in and 15b is out.
Core adds only the framing, with no new dependency.

- **An SSE endpoint is a `get` route**, so `routes()`, filters, and the request logger reach it, the property whose absence sinks 15b.
- **Events are strings**: `stream.send(writer.write(value).toJson())` keeps the mapping at the call site.
- **The stream blocks and holds its thread**: one open stream is one server thread, which `AppServlet` can keep on any container.
  Many streams call for item 16's virtual threads.
- **Ending a stream is never an error.**
  Writing to a gone stream throws `SseStream.Closed`, caught by that type alone so the handler's own IO failures still reach the exception handlers.
  Writing after `close()` throws the same, or graceful shutdown would log a failure per open stream.
- **Shutdown closes streams.**
  An open stream never finishes, so item 12's drain would wait it out and fail.
  `App` closes registered streams first in `stop()`, and writes are synchronized so that close from another thread cannot cut a frame in half.
- **A HEAD of an SSE route answers headers without running the handler**, since a bodiless stream would never end.
- **The heartbeat is the application's**, since core does not choose a connector idle timeout.

Rejected: `AsyncContext`, a second dispatch model for a feature not yet shown to need one.

### 15b. WebSocket in core — *rejected*

See [the table below](#rejected--decisions-with-the-reason).
It is not in core and will not be.
Where it does live is 15c.

### 15c. WebSocket as `spider-silk-jetty-websocket`

The Jetty recipe is a module named for its server, as 22's `spider-silk-tomcat` is, in place of the `app.ws(path, config)` 15b rejected.
`WebSockets` maps paths to a `WebSocketHandler` and is a `Consumer<Server>` for item 3's `customizeServer`, so core does not change.

- **Jetty's `Handler`-level WebSocket, not the same-named `ee10` one.**
  `ee10` brings annotation scanning, ASM, CDI, and JNDI: thirty-four jars against ten, none of the ten scanning bytecode.
- **`customizeServer`, not `customizeContext`**, because the WebSocket container is built from the `Server`'s buffer pool and executor, and a context links to its server only after context customizers run.
- **Reflection is confined to one class.**
  Jetty looks up an endpoint's callback methods as `MethodHandle`s, cached per class.
  Every connection uses the module's `SessionListener` adapter, so that is the only class looked up, and the application's `WebSocketHandler` is reached by an interface call, as with jte's generated classes.
- **Jetty's `Session` is not wrapped**, since the module's name already rules out portability and a facade would hide the knob, item 16's argument.
- **A refused upgrade is answered.**
  A Jetty creator returning null writes no handshake, and the client hangs.
  A `WebSocketFactory` returning null answers 403, or the status it set.
  That and mapping a path are all the module adds to Jetty.

After an upgrade, 15b's point stands: the router, `before`/`after`, `error(status, ...)`, the request logger, `routes()`, and `WebTest` stop at the servlet.
The tests use a real Jetty and the JDK's `java.net.http.WebSocket` client, since no harness can stand in.

### 16. Virtual threads

Virtual threads are documented, not wrapped.

Rejected: a `virtualThreads()` method.
It would hide two lines of the server's API behind a name.
The choice is the application's: it pays off only when handlers block, and a blocking native call takes the benefit back.
Since Java 25 became the floor (decision 79), `synchronized` around the blocking call no longer does.

## 17–20 · Structural

### 17. Split `spider-silk-test`

The harness is its own module, so core's jar carries no test code, and core's tests consume it like anyone else.
The arrow runs core's *test* source set → the harness → core's *main* source set, so it is not circular.

### 18. `WebContext` split into `WebRequest` and a sealed `WebResponse`

`WebContext` held the request, the response, the session, and every way of answering, so it was split along the HTTP metaphor.
`Handler` returns the answer, so the compiler checks every branch answers and answering twice is inexpressible.

- **`WebRequest`/`WebResponse`, not `HttpRequest`/`HttpResponse`**, which would collide with `WebTest`'s `java.net.http.HttpResponse` and sit next to `HttpServletRequest`.
- **An envelope around a sealed `Body`.**
  Status, headers, and cookies live once, and only the body varies.
  A `switch` over body kinds needs no default, and type-stable `with`-style methods let an `AfterFilter` be `WebResponse -> WebResponse`.
- **Templates render during dispatch**, so their failures still reach `app.exception(...)`.
  `Stream`, `Sse`, and `Raw` cannot be materialized, so their failures go to the servlet log with a best-effort 500 after the headers are committed.
- **Filters return `null` to continue**, since `Optional.empty()` reads worse in the common case.
  After-filters run only after a route completes normally, not after a before-filter answered or on an exception handler's output.
- **`…Handler` answers a request, and `…Writer` fills a body**, so `RawHandler` no longer reads as a subtype of `Handler`.
  `Handler` kept its name as the central type, used by `App.error(status, Handler)` and shared with Javalin and Helidon.
- **Two deliberate behaviour changes.**
  - `redirect` sets `Location` instead of calling `sendRedirect`.
  - Cookies moved to the response, and the session and flash stayed on the request, since a session outlives the response.

### 19. The example's routing table, in one place

The example registers every route in one explicit list, which item 13's trust in `app.routes()` depends on.

- **A handler has one of three shapes**: a lambda with no state, an `Action` class answering one route, or public methods registered by reference when one class answers several.
- **Handler methods are public**, the price of the path and its handler sitting on one line in a list nothing else adds to.
- **`Action` is a class-naming convention**, not a rename of `Handler` (see the table below).

Rejected: a `Controller` interface with `register(App)`.
The table became the union of seven `register` methods, readable only by opening seven files, which is annotation scanning by hand.

### 20. `TestRequest`, and no mock library

Item 18 left handler tests needing no `MockHttpServletResponse`, but the request half still meant adding two Spring artifacts.
`TestRequest` builds the request, so testing a handler needs no mock library.

- **It lives in `spider-silk-test`, never core**, taking the servlet API `compileOnly` as core does, so consumers get only core and the JDK.
  Using the bundled server's transitive copy would tie it to one server, against the `WebServer` seam.
- **It builds the servlet request**, since `WebResponse`'s `with`-methods already are a builder and `WebRequest` is a view over the servlet request.
- **It is a hand-written stub**, answering what `WebRequest` reads and throwing elsewhere, so a gap fails loudly instead of returning null.
- **It is faithful where a handler can tell.**
  - `getParameterValues` returns query then form values, which 10b's subtraction relies on and a single-map mock cannot show.
  - The body is read once, and form parameter reads count as reading it: after one, `bodyStream()` is empty, and after streaming the body, no form fields remain.
  - Both orders were measured on Jetty, Tomcat, and Undertow, and none throws `IllegalStateException` when the stream follows a parameter read.
- **A query string in the path is rejected**, since a kept `?` would surface much later as a routing mismatch.

## 21 · The status type

### 21. `HttpStatus`: an enum, not an int

A status is an enum, because an int accepts `42` and `4040` as readily as `404`.
It is the same bet as `paramEnum`.

- **The IANA registry, under RFC 9110 names**: `CONTENT_TOO_LARGE` and `UNPROCESSABLE_CONTENT`, not the older names Spring readers know.
  Deprecated registrations are left out.
  The numbers were cross-checked against an existing constant table, since a transposed digit is the bug the type exists to prevent.
- **`of(int)` is the sanctioned runtime path** for a handler mirroring an upstream number.
  It throws on a code the registry does not know, so enforcement moves to the boundary.
- **The getter answers the enum too**, avoiding the asymmetry `paramEnum` avoids.
  `WebTest`'s `statusCode()` stays an int, because its client is the JDK's and the boundary is this framework's API.

## 22–23 · The other servers

### 22. `spider-silk-tomcat`, with Jetty still the default

Tomcat ships as a module, following 17, and Jetty stays the default.
It cashes in decision 2: `WebServer` has four methods so a second server is a small job.

- **Servlet level**: it first tracked Servlet 6.0 like core, and has since moved to Tomcat 11.0.x, which is Servlet 6.1.
  Core calls nothing Servlet 6.1 added, so the skew does not reach an application.
- **Costs that keep Jetty the default:**
  - A working directory on disk, where Jetty runs diskless.
  - Logging through JULI rather than slf4j.
  - No graceful shutdown of its own, so decision 12's guarantee is rebuilt by pausing the connector and draining the request pool.
  - A shutdown hook and JVM lifetime that decision 1 and decision 12 get from Jetty for free.
- **Two asymmetries stay visible:**
  - No `sessions(false)`, because Tomcat cannot drop its session manager and a no-op method would be worse than none.
  - `stopTimeout` waits on the connector's thread pool, so a virtual-thread executor passed to `executor(...)` makes the drain a no-op.
    The Javadoc says so, because tracking in-flight requests ourselves would be a second lifecycle model.
- **What Tomcat buys is operational**: existing organisational knowledge, Spring Boot's default runtime for anyone migrating, and an advisory pipeline enterprises already track.
  That is a reason to want it, not to make it the default.

### 23. `spider-silk-undertow`

A third server was built to show what the seam costs, not just that it works.

- **Undertow was the easiest of the three to embed**, unexpectedly.
  - Its graceful shutdown is a request-counting handler, so decision 12's guarantee is a wire-up.
  - Counting requests, it is the only one whose drain survives a virtual-thread executor.
  - It needs no working directory, and its logging finds slf4j itself.
- **The default still did not move, for non-technical reasons.**
  - Jetty's lifecycle is entirely its own, so less of this project's code sits between an application and its server.
  - Undertow is a WildFly component rather than a standalone product, so its operational familiarity and tooling are thinner than Tomcat's.
    That is advice for the manual, not a default for core.
- **Each server module carries its own copy of the acceptance tests**, asserting what core promises against each container.
  A shared parameterised suite would need a module every server depends on only to save test duplication.

## 24 · The redirect default

### 24. `redirect` defaults to 302, and only accepts a 3xx

`redirect` defaults to 302, because a 302 can be taken back and a 301 cannot.

- Browsers and intermediaries cache a 301, often indefinitely, so a wrong one outlives the fix.
- `HttpServletResponse.sendRedirect`, Javalin, Spark, Spring Web MVC, Express, Rails, and Django all default to 302.
- `redirect(location, HttpStatus)` overrides it, taking the enum for decision 21's reason.
- A status outside 3xx is rejected, because a `Location` on a 200 is no redirect, and failing at the call beats a response no client will follow.

Rejected: `redirectPermanent(...)`.
`redirect(url, HttpStatus.MOVED_PERMANENTLY)` already names the status, the argument that kept `virtualThreads()` out in decision 16.

## 25 · The Gradle plugin

### 25. `spider-silk-gradle-plugin`: packaging conventions, in an included build

The packaging block every application would copy became the convention plugin `net.benelog.spidersilk`, an included build the example applies as a published app would.

- **Contents**: jte precompilation with its native-resources extension, Jib with a JRE base and restated `targetCompatibility`, the `-Pnative` switch with the task dependency Jib's extension forgets, and `resolveDependencies` for Dockerfile layer caching.
- **No-reflection holds**, because it governs the runtime and the framework already does its magic at build time (precompiled templates, generated reflect-config).
- **Only shared packaging goes in.**
  The example's `domainReflectConfig` stays out as the price of that app's reflective row mapper.
- **Overrides are plain `jib { }` / `graalvmNative { }`**, since the plugin's settings land before the script's blocks.
  The manual gives each convention's expanded form.
- **Cost**: jte, Jib, and GraalVM build tool upgrades arrive as plugin releases, and the DSL joins the API frozen at 1.0.
- The Maven counterpart, first deferred, shipped as decision 26.

## 26 · The Maven counterpart

### 26. `spider-silk-maven-parent`: a parent POM, not a Maven plugin

Decision 25's conventions ship for Maven as a parent POM, because a Mojo runs goals and cannot configure other plugins.

- `pluginManagement` entries stay inert until the child declares the plugin, so the declaration is the opt-in, like `spiderSilk { jte() }`.
- **The `-Pnative` tag** cannot be a profile appending to the child's value.
  The parent defaults `spider-silk.image.tag` to `latest`, the `native` profile flips it, and the child puts the placeholder in its image name.
- **The POM is hand-written, published verbatim by a Gradle module**, which fails if their coordinates drift.
  Gradle's POM DSL cannot model `pluginManagement` or profiles, and generated XML would obscure a file meant to be read.
- **Versions follow upstream**: Jib's Maven plugin stops at 3.5.2 on Central while the Gradle plugin is at 3.5.4.

## 27 · The three every deployment turns on

### 27. CORS, gzip, and security headers: named on `App`, not filters and not plugins

Each is one method on `App` taking an inert value: `cors(Cors)`, `gzip(Gzip)`, `securityHeaders(SecurityHeaders)`.
They cannot be `before`/`after` filters, which run only after a route matches.

- **Answers with no matched route:**
  - A CORS preflight is an unregistered `OPTIONS`, decision 10b's automatic answer.
  - A cross-origin 404 without CORS headers shows up in the browser as a CORS failure.
  - Error pages need security headers.
  - Static files, decision 9, are answered before routing.
- Running filters for unmatched paths would change `before`/`after` for existing applications.
- **Applied in `AppServlet`** between computing the answer and writing it, like decision 9's `staticFiles(StaticFiles)` and decision 11's `requestLogger`.
  Unlike Javalin's plugin registry, nothing self-registers and nothing is on until named.
- **Compression transforms decision 18's sealed `WebResponse`**, not a servlet wrapper:
  - An in-memory body is compressed there, so its announced length is exact.
  - A `Stream` body wraps the output stream and drops `Content-Length`, so a large file never sits in memory.
  - SSE is excluded, since buffering it would stop it arriving.
  - `Raw` is excluded by definition.
- **Validators**: a compressed `ETag` is weak (same file, different bytes), which `StaticFiles` already accepts back, so revalidation works.
- **`Vary: Accept-Encoding`** goes on every compressible answer via `WebResponse.vary(field)`, since `header(name, value)` overwrites and CORS also adds a field.
- **A declined body keeps its type**, so decision 11's `requestLogger` still sees a `Text`.
  - Returning the already-encoded bytes would make the body type `decorate` passes on depend on whether gzip is on.
  - A `Text` is measured before encoding: a char is one to three bytes, so length decides most cases, and the rest are counted without allocating.
  - Only a body at the threshold that comes out no smaller is encoded twice.
- Gzip's stream wrapping is container-sensitive, so it is in the acceptance tests decision 22 and 23 mirror.

## 28 · The Accept header

### 28. Content negotiation: `accepts(...)` answers with a type, not a serializer

Handlers used to parse `Accept` themselves, and `accepts(...)` replaces that without reflection.

- **`accepts(candidates...)` returns one of its own arguments**, not a media-type object or a chosen serializer, so the branch is a plain `switch`.
  Picking a writer by type is decision 8's territory and stays refused.
- **It never returns null.**
  - Nothing acceptable is a 406, like `param`'s 400 and `pathParamLong` throwing, decision 10b's rule.
  - No `Accept` means "anything", so the first candidate wins and argument order is the handler's preference.
- **One parser**: package-private `AcceptHeader` also parses `Accept-Encoding` for decision 27's `gzip()`.
  - `q=0` is a refusal, even under a wildcard.
  - Ties sort by specificity (`text/html`, `text/*`, `*/*`), visible only through `acceptedTypes()`.
- **Asking adds `Vary: Accept` automatically**, so a shared cache never hands JSON to a browser and a handler cannot forget the header.
- **`acceptedTypes()`** is the parsed list, empty when there is no `Accept`, which means anything, not nothing.

## 29 · The OpenAPI export

### 29. `spider-silk-openapi`, outside core

The export moved from the example into a module, as 15c did for a server, because decision 13 judged it not worth putting in every application's dependency.

- **Not a method on `App`**: pinning `3.1.0` in core would tie core to another document version forever.
  As a module it is a dependency an application chooses, like 17's split.
- **Core does not change by one line.**
  `routes()` suffices, since `{deckId}` is the path template and a `Route` is a record, which confirms 13's minimal shape.
- **`document(title, version, routes)` takes a list, not the `App`.**
  - The application picks the routes, for instance only `/api`, since the module cannot tell a page from an endpoint.
  - Taking the `App` would have made that guess mandatory and hidden it.
  - Title and version are required by OpenAPI and are not the module's to name.
- **A wildcard throws**, where the example silently dropped `*` routes.
  A missing route understates the API, and throwing moves the filter to the call site, like `HttpStatus.of`.
- **Two routes OpenAPI would read as one path throw too**, for the same reason.
  OpenAPI tells templated paths apart by their segments alone, so `/decks/{deckId}` beside `/decks/{id}` is an invalid document, and `/files/{name}` beside `/files/{name*}` loses an operation.
- **Omitted**: request and response schemas, servers, security schemes, none of which a route can supply.
  That is the door 13's deferred description parameter came through, and decision 30 opened it one line wide.

## 30 · Route descriptions

### 30. An overload, not an annotation

A route takes an optional description as a `String`, because 29 gave 13's deferred parameter a reader: OpenAPI's `summary`.

- **Between path and handler**: `get(path, description, handler)`, seven methods each on `App` and `RouteGroup`.
  After the handler, it would push the lambda's closing brace away from the call.
  It is an annotation without the classpath scan.
- **A third `Route` component, `""` when absent.**
  - Not null, per the guard write-up's rule against half-null components.
  - A `Guard` needed three records because a path and a status differ, but described and undescribed routes are one kind.
  - `Route(method, path)` stays as a second constructor, so existing code compiles.
- **The framework never reads it.**
  Neither dispatcher, router index, nor duplicate check sees it, and `routes()` only hands it back.
  A description that changed behaviour would be a configuration language inside a documentation field.
- **`spider-silk-openapi`** maps a non-empty description to `summary` and omits the field otherwise, sparing UIs a blank line.
- 29's second bullet still holds: core changed here for its own need, not the export's.

## 31 · The pre-compressed sibling

### 31. `.br` and `.gz` siblings: `precompressed()` on `StaticFiles`, not on by default

With `precompressed()`, `StaticFiles` serves a `.br` or `.gz` sibling a build left beside an asset.
Decision 27's `gzip()` recompresses every request and cannot produce brotli, since the JDK has no encoder.

- **Off by default.**
  - 27 says nothing is on until named, but 9 serves `classpath:/public` unasked.
  - The case for on: placing `app.css.br` is the naming.
  - It lost to upgrades, where a `.gz` left by a retired pipeline would start being served by a version bump, a content change nobody wrote.
  - It would also cost every static request up to two lookups for siblings usually absent.
  - So it is `precompressed()`, one more method on the value 9 hands to `staticFiles(...)`.
- **Validators come from the original.**
  - `ETag` from its modification time and length, and its `Last-Modified`.
  - The tag is weak on an encoded answer, as in 27, so a browser caching the plain body keeps its 304.
  - `Content-Type` comes from the original name, since `.gz` is the encoding.
- **`StaticFiles` sets `Vary: Accept-Encoding` itself**, because `Gzip` skips answers that already carry `Content-Encoding`.
  With `precompressed()` on, every answer varies, and `WebResponse.vary` dedupes the field.
- **A stale sibling is skipped.**
  - One older than the original is from a build that did not rerun, and serving it is a wrong answer, not a slow one.
  - The timestamps are already read, so the check is free.
  - Missing times do not mean stale.
- **Brotli wins over gzip regardless of `q=`**, being smaller and otherwise unavailable.
  Acceptance is read through `AcceptHeader`, decision 28's parser.
- **Not mirrored onto 22 and 23's acceptance tests**, since it touches no output stream, unlike 27's wrapping.
- The external-directory half shipped separately as `StaticFiles.directory(path)`.

## 32 · The public surface, before 1.0

### 32. One name — `net.benelog.spidersilk` — and a pass over what is public

1.0 promises that what is public keeps its shape, so everything public was read once before it became permanent.
The name came first, since a package rename decides what the other answers are written in.

**The name.**
The group id `io.github.benelog.spidersilk`, the package root `spidersilk`, and a module name derived from the project name are now one string, `net.benelog.spidersilk`.
It is also the `Automatic-Module-Name` in every manifest and the Gradle plugin id.

- **`net.benelog`, not `io.github.benelog`.**
  Maven Central lends `io.github.<user>` to a publisher with no domain, and this project owns `spider-silk.benelog.net`.
  A group id claims ownership of a domain, whereas a GitHub handle moves with the account.
- **`net.benelog.spidersilk`, not `net.benelog`.**
  - The plugin marker artifact's group is the plugin id, `net.benelog.spidersilk`, so a shorter group would put two group ids in one repository.
  - A bare domain stops distinguishing anything once a second project publishes under it.
  - It follows `org.springframework.boot:spring-boot-*` and `org.eclipse.jetty:jetty-*`, and makes the group id equal the package root.
- **The module name is the package root, hyphens read as dots.**
  The old rule, `'spidersilk.' + project.name.substring('spider-silk-'.length())`, gave `spidersilk.jetty-websocket`, an illegal module name for a package named `spidersilk.jetty.websocket`.
  The module name and the `import` name are now the same string.

**What is public.**
Most of the surface was already deliberate, so the pass mostly wrote down why things stay.

- **`RouteGroup.resolve(String)` is private.**
  Nothing outside the class called it, and a caller holding a group has no use for it.
- **`WebRequest`'s constructor stays public, with the reason restated.**
  "Public so a test can build a request" named a caller, not a contract with boundaries.
  The contract: anything holding a servlet request and the path variables can build a handler's argument, and `TestRequest` in `spider-silk-test` is such a caller in another module.
- **`raw()` stays, documented with what it costs.**
  - Core reads through it, and `WebResponse.raw(...)` allows the outbound direction, so removing it would leave a one-directional escape hatch.
  - A read through it bypasses the framework: `accepts` records that an answer varies by `Accept` and a direct read does not, and a body consumed there is lost to `body()`.
  - A handler using it is tied to the servlet API.
- **What escapes is frozen where freezing is possible.**
  - `queryParams(name)` returned the live cached `ArrayList`, and `cookies()` an unwrapped `LinkedHashMap`.
    Both use `Collections.unmodifiableMap` now, not `Map.copyOf`, because the request's order is part of the answer.
  - Where an element is mutable by nature, the javadoc says so instead of copying:
    - `WebResponse.cookies()` returns the mutable `jakarta` `Cookie` objects it was given.
    - A `Bytes` body holds its `byte[]`, because a second copy is the cost a download cannot afford.
    - A `Template` holds its model, because a model takes null values that unmodifiable copies refuse.
- **`AppServlet` stays non-final.**
  A `web.xml` calls a no-argument constructor, so a subclass that builds its `App` is the only way to deploy that way.
  `dispatch` and `write` are private, so the two halves of decision 18's split are not an extension point.
- **`net.benelog.spidersilk.server` and `net.benelog.spidersilk.test` stay as they are.**
  - The server package is decision 2's seam: `WebServer`, `WebServerFactory`, and `JettyServer`.
    It is in core while `TomcatServer` is not because Jetty is the default, and the servers core does not bundle name what they are tied to.
  - In the test package, `StubServletRequest` and `TestClient`'s constructor were already package-private, and the three public types are the three a test calls.

**Not yet: japicmp or revapi.**
Binary-compatibility tooling needs a released baseline, so it belongs to the release after 1.0.

## 33 · JSON too big to hold

### 33. Streamed JSON and NDJSON, on the `Stream` body already there

`jsonArray(sink -> ...)` and `ndjson(sink -> ...)` write elements as they are produced, and `req.bodyNdjson(reader)` reads them the same way.
`WebResponse.json(list, JsonWriter.list(w))` holds a large answer in memory twice, as a tree and as its bytes, which suits an answer that fits but not an export.

- **No new `Body` kind.**
  Both are a `WebResponse.stream(...)` body from two static factories that supply the framing.
  A seventh member of the sealed `Body` would be a change every server module, filter, and the compression must answer for, for nothing new.
  The inherited costs are documented: headers commit before the writer runs, a HEAD runs the writer to find the length, and gzip applies, since `application/x-ndjson` joined `Gzip.DEFAULT_TYPES`.
- **The framing belongs to the response, the mapping to the writer.**
  A `JsonSink` takes one value at a time and the factory writes brackets, commas, and newlines, so one hand-written `JsonWriter<T>` serves held and streamed answers.
- **`JsonSink.write` throws `UncheckedIOException`, not `IOException`.**
  Values come from a database cursor whose row callback is a `Consumer`, and a checked exception would make `card -> sink.write(card, CARD)` illegal there.
  The exception only means the client is gone after the commit, and `req.body()` set the precedent.
- **NDJSON is bulk transfer, and SSE stays the live one.**
  Each line stands alone, so a consumer acts on record one immediately and a cut-off transfer leaves whole records.
  It neither flushes per value nor reconnects, which is decision 15a's job.
- **`bodyNdjson` is lazy, and says which line.**
  A hundred thousand records never become a list, and a rejected line answers 400 naming it.
  The failure surfaces where the stream is consumed, so the javadoc says to consume it before returning the response.
- **No streaming parser in core.**
  A hand-written `JsonReader` reads a tree, and a pull parser would be a second JSON API.
  A document too large to hold should be NDJSON, and a format the application does not own goes through `bodyStream()` to another library's parser.

**The seam for that library is written down.**
`WebResponse.json(String)`, `bodyStream()`, and `bodyReader()` are the whole of it, with a manual page.
Hand-written mapping is core's rule for core, not for an application with a wire format it does not own.

- avaje-jsonb generates adapters at compile time with no reflective fallback, so a native image needs no entry.
- Its field names still come from record components, so a rename silently changes the wire, the stronger promise the rejected `json(Object)` was rejected for.
- No reflection was the mechanism that kept the rule, never the whole rule.

## 34 · The contract, checked against the code

### 34. Six places the contract and the behaviour disagreed

The input contract is "a value or a 400", and six places did something else.
Decision 32 read what was public, and this one read what it did.
Each fix is cheaper before 1.0, because correcting a behaviour callers coded around is a breaking change disguised as a bug fix.

- **`Json.JsonException`, a subtype of `IllegalArgumentException`.**
  - `Json`'s accessors threw the plain type, as did `pathParam` for an undeclared variable, so the example's `IllegalArgumentException`-to-404 mapping answered 404 for a bad body and for a handler typo.
  - The subtype keeps decision 8's reader contract, where a reader's plain `IllegalArgumentException` is still a 400 through `bodyJson(reader)`, and lets parsing failures be mapped separately.
  - The `pathParam` case became `IllegalStateException`, since a pattern/handler mismatch is not bad input.
- **The most specific exception handler runs.**
  - First-registered-wins made every handler after `Exception.class` silently unreachable.
  - Throwing on a subtype after its supertype, as decision 14's router throws on an unreachable route, would forbid a readable order.
  - All types matching one exception lie on one inheritance chain, so specificity is well defined.
  - `isAssignableFrom` is `Class` API like the `isInstance` already in use, not scanning.
- **Registration closes at `start()`.**
  Request threads read the router's maps without a lock, and decision 13's claim that `routes()` is the list the dispatcher walks holds only while it does not change.
  Registering on a running `App` throws, and `stop()` reopens registration for suites that reconfigure between starts.
- **Three strict readings.**
  - `paramBoolean` read `yes` as false via `Boolean.parseBoolean`, where `paramLong` answers 400 for `x`.
    It now accepts only `true` and `false`, and gained the required form.
  - `asLong` truncated `1.5` to 1, and now rejects fractions while still reading `2.0` and `1e3`.
  - `AppServlet` forced UTF-8 over a declared request charset, and now defaults only where none was declared.

Rejected: turning an uncaught `JsonException` into a 400 in the framework.
A reader-less `bodyJson()` would answer 400 through a mapping nobody wrote, in an API whose point is that mappings are written.
The example and the agent skill carry the explicit line, which specificity matching lets sit after the `IllegalArgumentException` one.

## 35 · The argument order of a body

### 35. The content type first, on every body that takes one

`bytes` takes the content type first, as `stream` does, so every body that takes a content type takes it first.
The two are the same answer, held or streamed, and opposite orders made a reader of one guess the other wrong.

- `stream` could not move, because its lambda reads as a block only as the last argument.
- No deprecated overload was kept: `bytes(byte[], String)` beside `bytes(String, byte[])` is the ambiguity being removed.
- Every call site breaks as a compile error whose fix the error shows.
- It is taken before 1.0 for the reason decision 34 gives, that the cost only grows.

## 36 · The argument order of an exception handler

### 36. The request first, in `ExceptionHandler` too

`ExceptionHandler.handle` takes `(WebRequest request, E exception)`, where it was the one handler interface taking the exception first.
`Handler`, `BeforeFilter`, `AfterFilter`, and `RequestLogger` name the request first, so decision 18's naming rule now has an argument rule: the request first, then the rest.

- The old order read like a `catch` clause, as Javalin's `(e, ctx)` does, and lost to consistency across five interfaces.
- The interface is functional, so its shape is final at 1.0.
- No deprecated overload was kept, for the reason decision 35 gives.
- A lambda touching the exception, such as one calling `e.getMessage()`, stops compiling until swapped.
  One using neither parameter compiles either way, where the order does not matter.
- It is taken before 1.0 for the reason decision 34 gives, that the cost only grows.

## 37 · The type of an elapsed time

### 37. `RequestLogger` reports a `Duration`

`RequestLogger.log` takes a `Duration` instead of a `long` of milliseconds, the API's one duration handed out as a number.

- `maxAge`, `hsts`, `stopTimeout`, and the cookie forms all take a `Duration`.
- The measurement is `System.nanoTime`, and milliseconds reported a 400-microsecond request as `0`.
  `took.toMillis()` gives the old number.
- The break is not mechanical: a lambda passing the value to a logger compiles and prints `PT0.4S` instead of `400`.
  Decision 34's argument for breaking before 1.0 applies with more force.

Rejected: nanoseconds as a `long`.
It keeps the precision and loses the unit, the costlier half, while `Duration` names its unit at every call site.

## 38 · Typed parameters beyond the named forms

### 38. `param(name, parser)`, alongside the named forms rather than in their place

`param(name, parser)`, `param(name, parser, default)`, and `pathParam(name, parser)` read any type through a `Function<String, T>` at the call site, with no reflection.
Each new type used to cost two or four overloads, and `int`, `double`, `UUID`, and `LocalDate` had none.

- **The named forms stay.**
  `paramLong`, `paramBoolean`, and `paramEnum` (required and default forms, for parameters and path variables) are shorter for common types, as `req.paramLong("id")` against `req.param("id", Long::parseLong)` shows.
  The seam covers the rest, so the overload list stops growing.
- **The contract is decision 8's, the one `bodyJson(reader)` has.**
  A parser that rejects the text answers 400 naming the parameter.
  Rejecting is throwing `IllegalArgumentException` **or `DateTimeException`**, because `DateTimeParseException` descends from `DateTimeException`, not `IllegalArgumentException`, and `LocalDate::parse` would otherwise give a 500.

Rejected: catching `RuntimeException`.
A parser never receives null, since `param(name)` answers 400 for an absent value first.
A `NullPointerException` or `IllegalStateException` from a parser is a parser fault, and 500 is the honest answer.

## 39 · A file a handler chose

### 39. `WebResponse.file(Path)`, and the content-type table stays private

`WebResponse.file(path)` answers with the content type the name implies, the size as `Content-Length`, and a `Stream` body.
Handlers were writing `stream(contentType, out -> Files.copy(path, out))` plus their own content type, while `ContentTypes.byPath` and `StaticFiles` already did this.

- **The table stays package-private.**
  - Under decision 32 a public table is permanent, and its fourteen extensions are deliberately incomplete: `.pdf`, `.webp`, and `.mp4` would each become a request to extend a published list.
  - A handler that disagrees with the implied type writes `.contentType(...)`.
  - A database blob with a stored filename has no `Path`, and that handler writes its own content type rather than getting a permanent public list.
- **A missing file throws `UncheckedIOException`, as `bodyStream()` does, and does not answer 404.**
  - Only the handler can tell a cleaned-up export from a wrongly built path, so the 404 is its line.
  - The check runs in the factory, not the writer, because of decision 18's trap: a body produced after dispatch has left its `try` block cannot reach `app.exception(...)`.
  - One `readAttributes` call gives the size and whether it is a regular file, so a directory fails before the headers commit.
- **`StaticFiles` is not refactored onto this.**
  It works on a `Resource`, not a `Path`, and carries the `ETag`, `Last-Modified`, and decision 31's pre-compressed sibling branch.
  Only the handler knows whether its file can change.

Rejected: a `file(contentType, path)` overload.
Decision 35 would put the content type first, `.contentType(...)` already overrides, and that decision removed two ways of saying one thing.

## 40 · The reads that only `raw()` reached

### 40. Eight read-only delegates on `WebRequest`, and `SecurityHeaders` stops going behind the API

`isSecure()`, `remoteAddress()`, `contentType()`, `queryString()`, `scheme()`, `host()`, `headers(name)`, and `headers()` are `WebRequest` methods, where each went through `raw()` before.
They are ordinary request questions, and `SecurityHeaders` calling `request.raw().isSecure()` was core bypassing its own API.

- **The bar is decision 32's**: a use a handler or `RequestLogger` has today, such as a logger's client address, a signature's raw query string, or HSTS's scheme, not parity with `HttpServletRequest`.
- **`raw()` stays what decision 32 made it**, the escape hatch for an async context, a client certificate, or a container attribute.
  The eight are read-only, so the class's one deliberate write is unchanged.
- **`host()` carries the port when it is not the scheme's default.**
  Otherwise `scheme() + "://" + host() + path()` breaks on every development server off port 80.
  Both halves come from the container, so `X-Forwarded-Host` applies as it does to `scheme()`, and `header("Host")` still reads the raw header.
- **`headers()` answers `Map<String, List<String>>` in request order**, with case-sensitive names, the shape `cookies()` has.
  Case-insensitive lookup is what `headers(name)` already provides.
- **`TestRequest` gains only `remoteAddress(addr)`.**
  `secure()`, `header("Content-Type")`, and `queryParam(name, value)` already state the rest.
  The host is set with `header("Host", ...)`, and the stub derives name and port from it as a container does.

## 41 · The session, read under a type and ended

### 41. `sessionAttr(key, Class<T>)` and `invalidateSession()`

`sessionAttr(key, User.class)` casts with `Class.cast` and fails on the reading line, naming the key and both types.
The unchecked `sessionAttr(key)` fails on the assignment instead.

- The type is written at the call site, so this is not reflection, any more than `paramEnum(name, Class<E>)` is.
- The unchecked form stays for obvious types, and it is the only one that reads a type variable.
- **A wrong type is an `IllegalStateException` and a 500, not a 400.**
  The application put the value there, so the mismatch is its own, as with `pathParam(name)`.
- `sessionAttr(key, User.class)` reads rather than writes, because `Class<T>` is more specific than `Object`.
  Storing a `Class` needs an `(Object)` cast, a price paid by nobody.
- **`invalidateSession()`** replaces `raw().getSession(false).invalidate()`, the escape hatch decision 40 had just narrowed.
  With no session it does nothing, so logging out twice is not an error.

Rejected: a `ClassCastException` with a better message.
It would read as the framework failing to cast, not the application disagreeing with itself.

## 42 · An upload the handler need not hold, and one it need not have

### 42. `inputStream()` and `writeTo(Path)`, an absent upload as null, and `files(name)`

`inputStream()` and `writeTo(path)` hand an upload over without holding it in memory, as `bytes()` and `asText()` do.

- **`writeTo` is `Part.write`**, so a container that buffered the upload to disk moves the file.
  - The content can therefore be written only once.
  - The path is made absolute first, because `Part.write` resolves a relative name against the container's multipart location.
    Each server module's acceptance test checks this.
- **`fileOrNull(name)` answers null for an absent upload**, since there is no default file to pass.
  It joins `cookie`, `queryParam`, `formParam`, and `flashed`, and `file(name)` answers 400.
- **A part counts only with a submitted file name.**
  A browser sends an untouched file input as an empty part, and text fields are parts too.
  `file(name)` therefore answers 400 where it used to hand back an empty file, the mismatch decision 34 describes.
- **`files(name)` is empty when nothing was sent**, like `params(name)`, and `file(name)` stays the first file.
- `TestRequest` keeps parts as a list, and its stub `write` makes `writeTo` testable without a server, as decision 20 asks.

Rejected: `Optional<UploadedFile>`, which would be the only `Optional` in the API.

## 43 · The tail of a wildcard route

### 43. A named tail variable, `/files/{path*}`

`/files/{path*}` binds the rest of the path, slashes included, to `req.pathParam("path")`.
`/files/*` matched the same requests but dropped the tail, so handlers cut `req.path()` themselves.

- The bare `*` stays the filter form, and no existing pattern changes.
- **An empty tail matches and binds `""`**, as `/admin/*` covers `/admin`.
  The two forms match the same paths, so registering both under one method is refused as a duplicate.
- The router's index is untouched, as decision 14 asks, since a tail is the last segment.
- **`routes()` reports the tail as a variable**, which decision 13 makes useful.
  `spider-silk-openapi` writes `/files/{path}` with the description "The rest of the path, slashes included.", and refuses a bare `*`.
  OpenAPI has no wildcard, so the description is the only place to say so.

Rejected: `req.pathTail()`, which is meaningless on most routes.

## 44 · Reading an object whose keys are data

### 44. `JsonObject` iterates as members, rather than handing out a `Map`

`JsonObject` is `Iterable<Map.Entry<String, JsonValue>>` with `size()` and `keys()`, mirroring `JsonArray`.
With only `has` and `get`, an object whose keys are data could not be read.

- **`optObject` and `optArray` answer `null`**, where the primitive `opt*` forms take a default.
  A container has no literal default, and an empty one would claim the member was present.
- **`isString()`, `isNumber()`, and `isBoolean()` join `isNull()`**, so a value is not told apart by catching `JsonException`.
  `instanceof` covers objects and arrays.
- The parser needed no change, since `LinkedHashMap` already kept document order.

Rejected: `members()` returning a `Map`.
`Map.copyOf` loses order, the backing map exposes state, and a copy typed `Map` promises neither order nor immutability.

## 45 · The fourth SSE field

### 45. `SseStream.retry(Duration)`, written where it is called

`stream.retry(Duration.ofSeconds(2))` writes a `retry:` line in milliseconds.
`SseStream` wrote only `id`, `event`, `data`, and decision 15a's heartbeat, so `retry` used to need `WebResponse.raw`.

- Only the server knows it will close every stream on a deploy and wants browsers back sooner.
- **The line is written at the call, unlike `id`**, which waits for the next event.
  A delay is a stream setting, and a stream that sends nothing more would otherwise never send it.
- A negative delay throws, for decision 24's reason: a browser silently drops a line it cannot read.

Rejected: a delay set once on `App` or `WebResponse.sse`.
The value travels in the body and can change mid-stream, so it is not a server setting.

## 46 · The response header map

### 46. Header names compare without regard to case, and a field still holds one value

`WebResponse.headers()` stays a `Map<String, String>` whose keys compare case-insensitively, as HTTP field names do.
`header("content-type", ...)` then `header("Content-Type")` used to answer null.

- The package-private `headerIgnoringCase` workaround is gone.
- **The map stays single-valued**, the shape decision 18 published and decision 32 freezes.
  Cookies have their own list, and a repeated header such as `Link` goes through `WebResponse.raw`.
- **Insertion order is kept**, so the map is a package-private `Headers` over a `LinkedHashMap` keyed by the lower-cased name, not a sorted `TreeMap`.
- The first spelling and position go on the wire, and a later spelling changes only the value.
  `AppServlet` calls `setHeader` once per entry, so one field is one line.

Rejected: normalising only in the setter, which leaves `headers().get("content-type")` answering null.

## 47 · A call site that says whether it reads or writes

### 47. `setSessionAttr(key, value)` for the write, and `paramOrNull(name)` for the optional string

A session write is `setSessionAttr(key, value)`, so `sessionAttr` is only ever a read.

- The write used to share a name and arity with decision 41's read, so `sessionAttr("user", null)` picked the read and never removed the attribute.
  The "price paid by nobody" was paid by every ordinary removal.
- A literal `null` type now fails naming `removeSessionAttr(key)`.
- No deprecated overload stays, for decision 35's reason.
- `TestRequest.sessionAttr(key, value)` keeps its name, as a builder with no read beside it.
- **`paramOrNull(name)` names the null default**, because `param(name, null)` is ambiguous with decision 38's parser form.
  `OrNull` is decision 42's suffix.

Rejected: dropping `param(name, defaultValue)` so `null` resolves to the parser, which trades a compile error for a runtime `NullPointerException`.

## 48 · A parser on a named source

### 48. `queryParam(name, parser)` and `formParam(name, parser)`, with the contract `param(name, parser)` has

Decision 10b chose the source and decision 38 added a parser, and these give both at once.

- Absent answers 400 naming the source, a rejected value answers 400 naming the parameter, and any other exception stays a 500.
- The other source's value of the same name counts as absent.
- The one-argument forms stay null-answering, as decision 10b settled, and the parser forms are required unless given a default.

Rejected: a `(name, defaultString)` form, which repeats decision 47's `null` ambiguity and adds no capability.

## 49 · A body read twice

### 49. `body()` keeps the text it read, and the unread body goes out once

`body()` reads the body once and keeps the text.
A second call used to answer `""`, so a signature-checking filter left `bodyJson()` rejecting a valid body.

- `bodyJson()` and `bodyJson(reader)` parse the kept text.
- **The text is a servlet request attribute**, because decision 11's logger and `withPathParams` see different `WebRequest` copies.
- **The unread modes do not mix with it.**
  `bodyStream()`, `bodyReader()`, and `bodyNdjson()` still hand the body over, and decision 33 keeps NDJSON lazy.
  Whichever of the two modes goes second throws `IllegalStateException`.
- A form `param()` read and `raw()` stay outside the bookkeeping.
  After a form parse `body()` answers `""`, as decision 20's stub models, and `raw()` reads behind the framework's back, as decision 32 says.

Rejected: caching bytes so `bodyStream()` can replay them, which holds large uploads in memory.

## 50 · What an immutable response is immutable about

### 50. A response copies its cookies and its template model, and not its bytes

`WebResponse` clones a `Cookie` when it is added and again when it is read, and `Template` copies its model into a read-only map.
Before, decision 18's immutable response could change after an `AfterFilter` or a test had read it.

- `Cookie.clone()` keeps `SameSite`, and a test asserts it.
  Cloning is a declared method, not reflection.
- **The model copy keeps nulls and order**, so it is not `Map.copyOf`, and it is shallow.
  It sits in the record's compact constructor, because `new WebResponse.Template(...)` bypasses the factory.
  The FreeMarker, Handlebars, and Thymeleaf tests confirm no renderer writes into the model.
- **Bytes and writers are handed over.**
  A download's second copy is what the caller avoided, and a writer has no content to copy.

Rejected: a defensive copy of `Bytes`, which doubles every in-memory download's memory.

## 51 · When registration closes

### 51. Registration closes when `AppServlet` is initialized, and a setting is copied when it is registered

`AppServlet.init` snapshots the routes and settings, and registration stays closed until `destroy`.
Decision 34 closed it at `start()`, which `new JettyServer(app).start()` and external containers bypassed.

- **The servlet lifecycle is what all deployments share.**
  `App` counts live servlets, so two servers keep registration closed until both are gone.
  One lock covers the check and the snapshot, and only startup takes it.
- **The snapshot is a copy**, a package-private `Deployment`, so a restart builds a new table instead of changing one a draining request reads.
- **Every server module loads the servlet on startup**, since containers default to the first request.
  An external deployment uses `<load-on-startup>`.
- `stop()` works as decision 34 promised, registration stays closed during the drain, and a failed start reopens it through `destroy`.
- **A setting is copied when registered.**
  `gzip`, `cors`, `securityHeaders`, and `staticFiles` copy their values, so a kept `Gzip` can no longer retune `minBytes` on a running server.
  A `TemplateRenderer` is not copied, since an interface has no general copy.

Rejected:

- A builder that freezes into an immutable `App`, a second API for a guarantee the snapshot already gives.
- A snapshot in the `AppServlet` constructor, which would close registration forever if a server failed before `init`.

## 52 · A filter over every response

### 52. `responseFilter(filter)`, which sees every response and runs before CORS, security headers, and gzip

`app.responseFilter((req, res) -> ...)` runs on, and may replace, every response `AppServlet` answers.
Decision 4's after-filter misses early before-filter answers, exception-handler answers, router 404 and 405, automatic `OPTIONS`, and static files, and decision 27 left no application extension point there.

- The manual's own after-filter example set an `X-Request-Id`, missing on exactly the responses an operator most wants to trace.
- **`after` keeps its meaning**, since changing it would change every filter already written.
  - `ResponseFilter` is a separate interface shaped like `AfterFilter`, so a lambda moves between the two unchanged.
  - It takes no path.
    A filter wanting a subset branches on `req.path()`, as the rejected path-scoped `error(...)` already advises.
- **It runs after the answer is final and before the decoration.**
  - It sees the filled-in error body and the rendered template.
  - `Vary: Accept`, CORS, security headers, and compression apply to its result, so it cannot strip a security header or skip gzip.
  - A template body it returns is rendered after it.
  - Its answer skips `error(status, ...)`: an empty 404 returned on purpose stays empty.
- **A throwing filter is answered once**, through decision 34's most-specific exception handler and then `error(status, ...)`, so a styled 500 stays styled and decorated.
  The response filters do not run over that answer, or a filter that always fails would never produce a response.
- **`guards()` lists it as `Guard.ResponseFilter()`**, with no components, per decision 13.
  The new sealed case breaks exhaustive `switch`es, a compile error accepted before 1.0 for decision 34's reason.
- **It shapes responses and does not authorize requests.**
  The handler has already run, so a guard stays a before-filter, which still skips static files.
  A `Raw` writer's own writes and post-commit failures happen after the filter, as the javadoc says.

Rejected: making CORS, gzip, and security headers response filters.
An application could get their order wrong, and a CORS preflight is answered while `Allow` is computed, before any filter runs.
Decision 27's reasons for naming them on `App` stand.

## 53 · Consistent API contracts before 1.0

### 53. Filter scope, parameter absence, response mutation, and transmission results are explicit

This decision supersedes the API contracts in decisions 4, 10b, 11, 37, 46, 48, and 52 where they differ below, and those sections keep their original reasons.
The changes land before 1.0 without deprecated aliases.

- **Filter scope.**
  - `beforeRoute` and `afterRoute` replace `before` and `after` on `App` and `RouteGroup`, naming that only matched routes reach them.
  - `beforeRequest`, with an optional path pattern, runs before routing, over static files, missing routes, and automatic OPTIONS.
    It has no path variables, its early response or exception takes the normal error, response-filter, and decoration pipeline, and it must allow preflights itself because it precedes automatic CORS.
  - `Guard.BeforeRequest`, `Guard.BeforeRoute`, and `Guard.AfterRoute` report the scopes, all in the deployment snapshot and closed with the servlet lifecycle.
- **Filter results.**
  `afterRoute` and `responseFilter` must return a non-null response, and a null is a programming error handled as an exception.
  `BeforeFilter` keeps null as "continue", having no response yet.
- **Parameter absence.**
  - `queryParam(name)` and `formParam(name)` require a value, like their parser overloads.
    `queryParamOrNull` and `formParamOrNull` are the optional reads, replacing decision 48's overload-dependent policy.
  - A default makes a parser read optional, and a value in another source never counts as present.
- **Body readers** reject input with `IllegalArgumentException` or `DateTimeException`, like parameter parsers, so a malformed date is a 400 from a query string or a JSON field alike.
  Other reader exceptions stay server errors, and NDJSON errors still name the line and surface during consumption.
- **Response mutation.**
  - `WebResponse.withoutHeader(name)` is public and case-insensitive, so filters need no raw servlet writer to remove a header.
  - `body(replacement)` keeps headers, so the caller fixes Content-Length, ETag, Last-Modified, Content-Encoding, and a changed content type.
    Nothing is deleted automatically, because template rendering and compression also replace bodies and carry their metadata on purpose.
- **Transmission results.**
  - `RequestLogger` takes `(request, completion)`.
    `RequestCompletion` carries the response definition, the final servlet status as an int (a raw writer can set any code), the elapsed Duration, and any decoration or write exception.
  - Failure and status are independent: a pre-commit failure can yield a 500, a post-commit one a 200 with a partial body.
  - Handled exceptions appear as their response, normal SSE closure is normal completion, and completion does not confirm client receipt.
- **Migration.**
  Old filter and logger call sites fail to compile, but optional string reads must be moved to `OrNull` by hand because the required signatures still compile.
  The examples, agent references, and manual use the new contracts.

## 54 · Nullness in the signatures

### 54. Every published package is `@NullMarked`, and NullAway checks it at compile time

Every published package carries JSpecify's `@NullMarked`, so nullability is in signatures rather than Javadoc, and NullAway fails the build when they disagree with the code.

- `org.jspecify:jspecify` is an `api` dependency of every published module, and holds annotations only, so no reflection.
- NullAway runs through the existing Error Prone setup, JSpecify mode, error severity, on published main sources.
  Tests pass null on purpose, and `example-flashcard` is an application, so neither is checked.
- **The annotations record earlier contracts.**
  - `BeforeFilter.handle` returns `@Nullable WebResponse`, while `Handler`, `AfterFilter`, and `ResponseFilter` return non-null, per decision 53.
  - `@Nullable` returns: `WebRequest`'s `OrNull` reads, `header`, `contentType`, `queryString`, `cookie`, `sessionAttr`, `flashed`, `errorMessage`, plus `WebResponse.header`, `Json.optObject`, `Json.optArray`, `RequestCompletion.failure`, `UploadedFile.contentType`, `WebSocketFactory.create`.
  - `@Nullable` values: `setSessionAttr` and `flash` (null removes the key), `Json.put` and `Json.add` (null writes JSON `null`).
  - A template model is `Map<String, @Nullable Object>`, because decision 50 keeps null values.
  - Server settings `host` and `multipart` accept null, and `jetty()`, `tomcat()`, `undertow()` return `@Nullable` before `start()`.
- **A default is never null.**
  `param(name, default)`, parser forms with a default, and `Json.optString(key, default)` take and return non-null, since `paramOrNull`, `queryParamOrNull`, and `formParamOrNull` already cover the optional case.
- **The Servlet API was checked by hand**, since it is unannotated and NullAway treats it as non-null.
  - `getHeader`, `getContentType`, `getQueryString`, and `Part.getContentType` answer null.
  - `Part.getSubmittedFileName` can too, but `UploadedFile` exists only for named parts, so `fileName()` is non-null.
  - `threadPool`, `executor`, `baseDir`, and `SseStream.id` now reject null, like `contextPath` and `stopTimeout`.

## 55 · Where a release goes

### 55. Releases go to Maven Central from a tag, as one signed bundle

All artifacts go to Maven Central, replacing GitHub Packages, which demanded a personal access token and credentials block even for a public repository.
Central needs no Maven repository declaration and one `mavenCentral()` line in Gradle.

- **A `v*` tag starts a release**, not a push to `main`, because a Central version is permanent.
  - The version lives in `gradle.properties`.
    `verifyVersionReferences` fails the build if the README, the manual's `project-version`, the Maven parent, or the agent skill disagree.
  - `CHANGELOG.md` is written first, and its section is copied into the GitHub Release.
- **One signed bundle.**
  All publications, including the Gradle plugin and the Maven parent, are signed into one `build/` directory and zipped into a single Central Portal deployment.
  It is `USER_MANAGED`: the portal validates, a person presses Publish.
  Uploading is two `curl` calls, so the build adds only the `signing` plugin.
- The Gradle plugin's users add `mavenCentral()` to `pluginManagement.repositories`, and the Gradle Plugin Portal is left to its own issue.

Rejected:

- `com.vanniktech.maven.publish`, `com.gradleup.nmcp`, and JReleaser, each a plugin replacing two `curl` calls, a trade declined elsewhere.
- The OSSRH-compatible staging endpoint, which uploads modules separately, while the bundle is one file inspectable locally.
- Central snapshots, until someone asks for an unreleased version.

## 56 · The route a request matched

### 56. `req.route()` reports the route that answered

`WebRequest.route()` returns the `Route` the router chose, as listed by `app.routes()` with the group prefix resolved, because the router knows it at match time and decision 13's list is already data.

- It is null before routing or with no match, and set from `beforeRoute` through the handler, after-filters, exception and error handlers, response filters, and request logger.
- **Motivation: tracing.**
  With one `AppServlet` at `/*`, the OpenTelemetry agent named every span `GET /*`.
  Renaming it meant re-matching the path against `app.routes()` with the application's own matcher, which preferred literals while the router uses registration order, so spans could name a route that did not run.
- It lives on the request because every request-taking interface is functional and settled at 1.0 (decision 36), and loggers and response filters need it too.
- A HEAD answered by a GET route reports that GET route.

## 57 · What an exception handler catches

### 57. An `HttpException` passes a broader exception handler by

Only a handler for `HttpException` or a subtype catches one.
A `RuntimeException` or `Exception` handler never sees it, so it answers with its status and message via `error(status, ...)`, as with no handler at all.

- Under decision 34's most-specific rule, a logging catch-all for `RuntimeException` swallowed every `HttpException`, turning deliberate 404s into 500s unless it re-added `if (e instanceof HttpException http) return ...status(http.status())`.
- The trap is silent, because a catch-all reads as covering failures, and a deliberate status is not one.
- `HttpException` is the one exception whose meaning, a status, the framework defines, so only it is withheld from handlers that did not name it.

Rejected: keeping decision 34's rule and documenting the trap.
The re-added line was the framework's own `fail` again, and a rule restated in every catch-all is in the wrong place.

## 58 · What the request logger is told

### 58. `RequestCompletion` carries the exception the request was answered for

`RequestCompletion.exception()` holds what a handler, filter, or template threw, whether an exception handler or the framework's 500 answered it, because the logger already sees every outcome.

- It is null when nothing threw and for an `HttpException`, a status per decision 57.
- `failure()` stays decision 53's transmission failure: one interrupts computing the answer, the other sending it.
- Previously the logger saw only the 500, and capturing the exception required decision 57's catch-all trap, which also answered a request it only meant to observe.
- Mapped exceptions are reported too, with their status, so the application decides that a 400 is the caller's mistake and a 500 its own.

Rejected: a separate `app.onException(...)` observer.
It would get the request and the exception but no answer, and the logger already has all three.

Decision 59 renamed the two components `thrown` and `writeFailure`.

## 59 · Names a first reader guesses wrong

### 59. A pass over the public names, taken as a breaking 1.2.0

Every name a first-time reader would guess wrong was renamed outright, with no deprecated alias.
The framework has one user, and every break is a compile error whose fix the error shows.

- **Absence has one naming rule.**
  The plain name requires the value, a default as the last argument makes it optional, and `OrNull` answers null.
  - `JsonObject` followed org.json's `opt*` instead: `optString(key, default)` is now `getString(key, default)`, and `optObject(key)` is `getObjectOrNull(key)`.
  - `header`, `cookie`, and a session read keep null under the plain name, because absence is their usual case.
- **`Guard` became `Hook`.**
  - A response filter and a status page guard nothing, as `ResponseFilter`'s own javadoc said.
  - `Guard.ResponseFilter` collided with the `ResponseFilter` type, and `Guard.Error` with `java.lang.Error`.
  - Each record names the scope it carries: `Hook.StatusPage(status)`, `Hook.EveryResponse()`.
- **`error(status, handler)` became `statusPage(status, handler)`**, which says what it produces.
- **`RequestCompletion` names each exception for its half of the request.**
  `failure`/`exception` and `failed()`/`threw()` were synonyms.
  They are now `writeFailure`/`writeFailed()` and `thrown`/`threw()`.
- **`WebResponse.json(String)` became `rawJson(String)`.**
  `json("hi")` compiled and sent `hi`, which is not JSON.
- **The session is one object.**
  - `req.session()` answers a `WebSession` with `get`, `set`, `remove`, and `invalidate`, replacing four differently shaped names among forty request methods.
  - Asking for it starts no session.
  - Flash stays on the request, which is what it is delivered to.
  - `TestRequest.sessionAttr(key, value)` became `session(key, value)`.
- **The JSON types are top-level**: `JsonValue`, `JsonObject`, `JsonArray`, `JsonPrimitive`, `JsonException`, built with `Json.object()` and `Json.array()`.
- **Smaller names.**
  - The `Stream` body record became `Streamed`, apart from the `java.util.stream.Stream` that `bodyNdjson` returns.
  - `app.server()`, the running server, became `runningServer()`, apart from `server(factory)`.
- **Two failures say what went wrong.**
  - A path with whitespace is rejected at registration, because `get("List decks", "/decks", handler)` registered a route nothing could reach.
  - `pathParam` before routing reports that no route has matched yet.

Rejected: filling in `queryParamLong`, `formParamBoolean`, and the rest of the grid.
The parser overload covers every type on every source, and the rule is written down in `WebRequest`'s javadoc instead.

## 60 · How much of a request body core holds

### 60. `body()` and each `bodyNdjson` line are bounded in bytes, 1MB each by default

A body over its limit is a 413; `app.bodyLimits(BodyLimits)` changes the limits, and `BodyLimits.unlimited()` lifts them.

- **Bytes, counted as they arrive.**
  Memory is bytes whatever the charset, and Content-Length counts bytes.
  The header is checked first to refuse without reading, but it never bounds the read.
- **NDJSON bounds a line, not the body.**
  The lazy stream exists so that the number of records is free.
  Lines are split on the bytes, so a line with no newline is refused at the limit instead of being buffered whole.
- **A refused body stays refused.**
  A handler that catches the 413 cannot read on and get the rest of a body whose start is gone.
- **`bodyStream()`, `bodyReader()`, forms, and multipart are not counted.**
  A stream's reader decides what to keep, and the container parses forms and uploads under its own limits.
- **The limit is on `App`, not the server**, because the reads are core's: it holds under every server and in an external container.

Rejected: no default, which leaves every endpoint unbounded unless someone remembers.
Rejected: one limit for the body and the NDJSON line together, because a limit that fits a line would cap an import.
Rejected: a limit in characters, which does not bound memory for multibyte input.
Rejected: limiting `bodyStream()`, the escape hatch for large uploads.

## 61 · A body that fails halfway

### 61. A body that fails after the response is committed is rethrown into the container

The status can no longer change, but the container can still abort the transfer, and an aborted transfer is the only signal left for the client.

- **A gzip stream that fails releases its Deflater without writing the trailer**, so a writer that fails before writing anything still becomes a 500.
- **Undertow finishes a started response normally after a servlet exception**, so `spider-silk-undertow` closes the connection from its exception handler.
  That behavior lives in the Undertow module, not in core.
- `RequestCompletion.writeFailure()` still reports the original failure.

Rejected: swallowing committed failures, which makes a truncated download look complete.
Rejected: a core-side abort API, which the servlet API has no way to carry out.

## 62 · How strict the JSON parser is

### 62. The parser accepts RFC 8259 and nothing more, and whole-number checks read the token's digits

- **The grammar is the parser's, not the JDK's.**
  Number syntax, raw control characters in strings, JSON whitespace, and hex digits are checked by the parser, because `Double.parseDouble`, `Character.isWhitespace`, and `Character.digit` accept more than JSON does.
- **A decimal token keeps its text beside the double.**
  `asLong` converts the text exactly with `BigDecimal.longValueExact`, and `asDouble` stays the approximate reading.
- **An integer past the range of a long is kept the same way.**
  It is still a number, so `asDouble` reads it and only `asLong` refuses it.
- **A parsed number is written back as its text.**
  The parser already held the text to the grammar, and the double lost the digits `asLong` reads, so a tree passed through unchanged sends what it received.
- **A type mismatch names the kind it found, not the value.**
  `bodyJson(reader)` sends the message as the 400's body, so quoting an object or an array echoed the client's data back.
  A short scalar is still quoted, a long string is named by its kind, and a long number by its first 32 characters.

Rejected: a lenient mode, because a body another JSON implementation rejects should not reach a handler.
Rejected: storing every decimal as a `BigDecimal`, which makes every parse and every `asDouble` pay for what only `asLong` needs.

## 63 · A body core cannot read

### 63. A body the container or the JVM cannot read is a 4xx, never a 500

The request carried the fault, so the answer names the client's side, whichever container parsed the body.

- **Multipart is decided by `Content-Type`, not by the exception.**
  The servlet API throws the same `ServletException` for "not multipart" as Jetty does for a multipart body that will not parse.
- **A size refusal is an `IllegalStateException` on the cause chain, and answers 413.**
  - The servlet API names it for a part over `maxFileSize` and a body over `maxRequestSize`.
  - Tomcat and Undertow carry the size exception as its cause, and Jetty wraps its own in a `ServletException`.
  - Anything else from `getParts` is a body that will not parse, and answers 400.
- **A bare `IllegalStateException` stays a 500.**
  Tomcat and Undertow throw it, with no cause and before reading anything, for a servlet with no multipart configuration, which is the deployment's fault.
  Jetty wraps that case like a size refusal, so there `file(name)` answers 413 with Jetty's message.
  The parameter reads skip `getParts` instead when the servlet init parameter `AppServlet.NO_MULTIPART_PARAMETER` says there is no configuration, which `JettyServer.multipart(null)` sets.
- **Undertow's part count is a 400.**
  It refuses a form of more than 1000 parts with a `RuntimeException` around its own checked exception, with no `IllegalStateException` on the chain.
- **Every server takes the same form**: 1000 parts, and 8KB of headers per part on Jetty and Tomcat.
  `TomcatServer` sets them, since Tomcat's own 50 parts and 512 bytes refused an ordinary form.
- **The parameter reads go through `getParts` first on a multipart form.**
  Tomcat and Undertow report both failures through `getParameter` as the same `IllegalStateException`, and only `getParts` tells them apart.
- **A form-encoded body the container refuses is a 400 with the container's reason.**
  The servlet API defines no size signal for one, so a form over the container's limit is a 400 too.
- **A charset the JVM cannot decode is a 415**, settled before a byte is read.
  - The parameter and file reads of a form answer it too, where Jetty's `getContentType()` threw and answered 500.
  - The charset is read from the header, since each container parses it its own way: for `charset=`, Jetty reads none, Tomcat the empty name, and Undertow throws.
- **A form is a form-encoded or multipart body on POST, PUT, or PATCH**, the same on every server.
  - Each container gated it by a set of methods of its own, so Tomcat and Jetty are set to the three Undertow reads.
  - Any other request answers `param` and `params` from the query string alone, where Tomcat parsed the query string again and blamed a form body for what it refused.
- **A query string whose escapes are not UTF-8 is a 400**, from `queryParam`, `param`, and `formParam` alike, where `URLDecoder` put U+FFFD in its place.
- **A body cut short is a 400.**
  An `IOException` while `body()` or `bodyNdjson` reads is a client that sent less than its `Content-Length` or a connection that failed.
  The body then stays refused, as one refused for size does, so a second read cannot answer what was left of it.
  Tomcat answers such a request with its own 400 page whatever the application returns.

Rejected: parsing form bodies in core, which would move a parser and its limits out of the container for one status code.
Rejected: telling containers apart by class or message, which ties core to each container's internals.

## 64 · Validators for a file a build stamped

### 64. A modification time before 2000 is a build's stamp, and the tag comes from the content

Jib stamps every file of an image with 1970-01-01T00:00:01Z, so a time-and-length `ETag` stayed the same across releases for a same-length edit.

- **The cutoff is 2000.**
  - Jib and Nix stamp 1970-01-01T00:00:01Z, Cloud Native Buildpacks 1980-01-01T00:00:01Z, and a zip entry holds nothing earlier than 1980.
  - No file an application serves was last written before 2000.
- **Such a file is tagged by a CRC-32 of its content and its length.**
  - It is worked out once per path, time, and length, because a file in an image does not change within a deployment.
  - A jar entry's CRC is in the jar's central directory, so a stamped jar is not read for it.
- **A stamp is not sent as `Last-Modified`, and `If-Modified-Since` is not compared against it.**
- A file with a real time keeps the time-and-length tag, so a directory of uploads is never read for a checksum.

Rejected: a content tag for every file, which reads every large upload once for nothing.
Rejected: `USE_CURRENT_TIMESTAMP` in the Gradle plugin, which gives every build's layers a new digest.

## 65 · SSE streams at JVM shutdown

### 65. The application's own shutdown hook closes open SSE streams

Ctrl-C and SIGTERM stop the server through its own hook, which calls the server's stop rather than `App.stop()`.

- **The first `deploy()` registers the hook, and the last `undeploy()` removes it.**
  It covers every server and an external container alike, and a suite starting a server per test accumulates none.
- **The JVM runs its hooks at once**, so the streams close while the server drains, and the drain ends with them.

Rejected: a pre-stop callback on `WebServer`, which is an interface change every server module would have to follow.
Rejected: `App.start` owning the only hook, which leaves a server started directly and an external container uncovered.

## 66 · An `Error` from the application

### 66. An `Error` is answered and reported as an exception is

`AppServlet` catches `Throwable` wherever it caught `Exception`: in dispatch, the response filters, the exception and status-page handlers, and the write.

- **The answer is the framework's 500**, through the same decoration, so it carries the security and CORS headers.
  `exception(Type, handler)` takes an `Exception` type, so no handler sees an `Error`.
- **The logger hears of it**, as `thrown()` or `writeFailure()`, which became a `Throwable`.
  Left to the container, an `Error` from dispatch skipped the logger, and one from a writer was logged as a 200 that succeeded.
- **`VirtualMachineError` is included.**
  `StackOverflowError` is one, and the most common `Error` a handler throws; the stack has unwound by the time the servlet sees it.
  The container would answer it with a 500 of its own anyway, only without the headers and the log.

Rejected: rethrowing a `VirtualMachineError` to the container, which gives up the headers and the log for no gain.
Rejected: `exception(...)` handlers for `Error` types, which would invite an application to recover from one.

## 67 · A stream whose client stopped reading

### 67. Closing an SSE stream does not wait for a blocked write

A client that stops reading blocks the write in a flush until the connector gives up, which was 30 seconds on Jetty, and `close()` used to wait for it on the stream's monitor.

- **The stream holds a lock `close()` only tries.**
  A close that finds a write under way marks the stream closed, and the write closes the output on its way out.
  The write checks the flag after unlocking, so a close cannot slip between the two.
- **The server's stop timeout ends the blocked write**, since the drain stops waiting for the request and the connector closes its connection.
- **`isOpen()` reads a volatile flag**, so a loop that asks it does not wait behind a write either.
- **Tomcat's `unloadDelay` is 100ms**, since it waited two seconds more after the drain had waited the stop timeout.
  Zero is not usable: Tomcat waits a twentieth of it at a time, and `wait(0)` never returns.

Rejected: closing the servlet output from the stopping thread while another thread writes to it, which the servlet API leaves undefined.

## 68 · A header value the container would refuse

### 68. A header value core writes is made valid, or refused, where it is set

A container checks a header value only while the response is written, after the handler has returned, and each one fails in its own way: Jetty replaced a character, Undertow kept its low byte, and Tomcat dropped the header or threw.

- **A redirect location is percent-encoded**, since a browser encodes the same text in an `href` the same way.
  Only what a header cannot carry is encoded: anything outside ASCII, a space, and a control character, so an escape already there stays one escape.
- **A cookie value is refused**, with `IllegalArgumentException` at `cookie(...)`, inside the handler, where `exception(...)` sees it.
  A cookie has no encoding every reader agrees on, so choosing one is the application's call.

Rejected: refusing a non-ASCII redirect, since `redirect("/decks/" + name)` is ordinary code and the encoding is not in doubt.
Rejected: URL-encoding a cookie value, which the reading side would have to know to decode.

## 69 · Readers of one body, and a HEAD whose length is unknown

### 69. A body goes to one reader, and a HEAD under gzip carries no length

- **One reader takes the body.**
  After `bodyStream()`, `bodyReader()`, or `bodyNdjson`, any other reader throws `IllegalStateException`.
  Asking for the same stream or reader again answers it, because it is the container's.
  `bodyNdjson` twice throws, since the first one's buffer holds part of the body.
- **A HEAD that gzip would compress runs no writer.**
  The compressed length is known only by compressing the whole body, which for a static file means reading it.
  The HEAD carries the GET's `Content-Encoding` and `Vary` and no `Content-Length`, and the headers are committed so the container cannot announce a length of 0.

Rejected: compressing on HEAD to report the exact length, which is what decision 9's "a HEAD opens nothing" rules out.

## 70 · A request path each container reads its own way

### 70. A path is refused alike on every server, and a server module makes up for what its container leaves out

Jetty, Tomcat, and Undertow each normalise and check a request-target in their own way, so the same URL bound different variables, or none, on each.

- **An empty, `.`, or `..` segment is a 400, decided in core from the raw URI.**
  - Jetty refused `//` and `%2e`, Tomcat collapsed and resolved them, and Undertow bound `{x}` to `""` and a tail to `../secret`.
  - The raw URI is the one thing every container reports alike, so the check lives in `AppServlet` rather than in each server module.
  - A trailing slash is an empty last segment, and stays.
- **What only Undertow leaves out is made up in `spider-silk-undertow`.**
  - The front handler answers `OPTIONS *` with 404, as Jetty does, and a path escape that is not UTF-8 with 400, beside the encoded slash it already refused.
  - A commit listener marks each cookie that carries a `SameSite` attribute, which Undertow's servlet adaptor reports and its serialiser then drops.
- **Container defaults a handler cannot see are set alike.**
  - The session cookie is `HttpOnly` on every server, as Tomcat already sent it.
  - A context path without its leading slash is mounted under it, where Jetty took it as given and answered 404 to everything.

Rejected: resolving `..` in core, which gives two URLs for one resource and a tail that can still climb out of its root.
Rejected: a flag in core for Undertow's gaps, since server-specific code belongs in the server's module.

## 71 · A second pass over what a first reader guesses wrong

### 71. Five shapes that read one way and behaved another, changed before 1.2.0 ships

Decision 59's pass looked at names, and this one looks at the shapes around them.
Each change lands in the same breaking 1.2.0, with no deprecated alias, for decision 59's reason.

- **`expireCookie(name)`, not `removeCookie(name)`.**
  Beside `withoutHeader(name)`, which takes a header out of this response, `removeCookie` read as taking back a `cookie(...)` call.
  It adds a `Max-Age=0` `Set-Cookie` that deletes the browser's cookie, and the name now says so.
- **`WebResponse` is `@CheckReturnValue`.**
  - The settings (`StaticFiles`, `Cors`, `Gzip`, `SecurityHeaders`, `BodyLimits`) chain by changing themselves, and `WebResponse` chains by answering a copy.
    The two look alike, so `res.header(...); return res;` in a filter dropped the header silently.
  - Error Prone's annotation is `compileOnlyApi`: Gradle consumers get no runtime jar, and the POM lists it at compile scope.
- **`event(name)` labels the next SSE event, as `id(id)` does.**
  `send(event, data)` took two strings that compiled in either order, the trap decision 35 removed from `bytes`.
- **`StaticFiles.classpath(root)`, beside `StaticFiles.directory(path)`.**
  Every other setting starts from a static factory, and the public constructor was the one exception.
  `hostedPath` now refuses a `*`, since it takes a prefix where a filter path and `Cors.forPath` take a pattern, and `"/assets/*"` answered 404 to every file.
- **`Model.of(...)`, a template model that takes null.**
  `req.flashed`, `paramOrNull`, and `session().get` answer null, and `Map.of` throws on one, so the natural model was a 500.
  Its overloads follow `Map.of` up to ten pairs, keeping order and refusing a null or repeated key.
  It answers an immutable `Model` rather than a map, as decision 73 records.

Smaller asymmetries went with them:

- `UploadedFile.asText()` is `text()`, since `as*` elsewhere names a JSON conversion that can throw.
- `JsonReader.object(fromObject)` takes the object once, as `JsonReader.list` takes the array.
- `TestClient` gains `putJson` and `patchJson`, and each JSON send takes a `JsonValue` as `TestRequest.jsonBody` does.

The manual and the example stopped mapping `IllegalArgumentException` to 404.
Decision 57 already sends bad parameters and bodies past such a handler as a 400, and the mapping turned the framework's own argument checks into 404s.
The example throws a `NotFoundException` of its own instead.

Rejected: renaming `hostedPath`, `forPath`, and the filter `path` arguments to one word.
The prefix and the pattern are different things, and the refusal plus one sentence in the manual cover the mistake.

## 72 · Why jte, among the engines that compile

### 72. jte is the default engine, with its costs against the other engines that compile

jte is core's template engine because it compiles a template to Java, so rendering takes no reflection.
Rocker and JStachio compile too, and jte's costs against them are recorded here as accepted.

- **What jte brings:**
  - `${deck.title}` becomes a method call in a generated class.
  - In development a template edit is picked up at runtime, without a rebuild.
  - In production the build precompiles the templates, so the jar needs no compiler and a template that does not compile fails the build.
  - Its HTML output escapes by context, so an attribute and a text node are each escaped their own way.
- **Costs accepted:**
  - **Two modes.**
    Runtime compilation needs the JDK's `jdk.compiler`, so a JRE-only image or a native image must precompile.
    Decisions 25 and 26 carry that setting so an application does not restate it.
  - **The caller's side is not type-checked.**
    A template's `@param` declarations are checked inside the template, but a model passed as a `Map` or `Model.of` is checked only when the page renders.
    JStachio binds a template to a model class, so `javac` catches the mismatch.
    jte's `jte-models` extension generates a typed facade, a `Templates` interface with a method per template, and `WebResponse.template(name, model)` does not use it.
    An application that wants the check uses the facade with `WebResponse.html(templates.deck(deck).render())`, as decision 73 records.
  - **A template can hold any Java expression**, so logic can drift into it.
    Logic-less Mustache, as in JStachio and Handlebars, prevents that by construction.
  - **A smaller ecosystem**: one principal maintainer, less editor support outside IntelliJ, and fewer designers who know it than know FreeMarker or Thymeleaf.
    The FreeMarker, Handlebars, and Thymeleaf modules cover a team that needs one of those.

Rejected: JStachio as the default.
It puts an annotation processor in every application's build, and a template edit takes a recompile.
Its JMustache extension rendered edits at runtime, and it is deprecated as of 1.3.0 because it did not reliably match JStachio's output.

## 73 · The template model is a value, not a map

### 73. A template takes an immutable `Model`, and a `Map` comes out only at the engine's edge

`WebResponse.template(name, model)` takes a `Model`, and no API takes a model as a `Map` any longer.
A handler that built or passed a map had two ways to write one model, and a `HashMap` it kept writing to could still change before the copy was taken.

- **`Model` is an immutable value.**
  - `Model.of(...)` builds it, with decision 71's rules for null values and keys.
  - `model.with(key, value)` answers a new model, for an entry added under a condition.
  - Equality is by entries, so a test compares a `Template` body with `equals`.
- **`TemplateRenderer` takes the `Model` too.**
  - `model.asMap()` is the one place a `Map` comes out, at the edge where a renderer hands it to an engine.
  - It is public, because the FreeMarker, Handlebars, and Thymeleaf renderers live in other packages.
- **jte-models needs nothing from core.**
  - `JteModel.render()` answers the page as a string, so `WebResponse.html(templates.deck(deck).render())` sends it.
  - The page then renders inside the handler, before the after-route filters, and `App.templates(...)` is not involved.

Rejected: keeping `template(name, Map)` beside `template(name, Model)`, which leaves the two ways to write a model.
Rejected: a `template(JteModel)` in core, which would tie core's API to a jte extension for what `html(...)` already does.

## 74 · Naming a span by its route

### 74. `spider-silk-opentelemetry-agent` reports the matched route to the OpenTelemetry Java agent

An extension of the agent reports the route a request matched, because the agent sees one servlet at `/*` and named every span `GET /*`.
The instrumentation came over from Spider Sense, so the core method it advises and the advice change in one build.

- **An agent extension, not a library.**
  - The agent already makes the server span, and the module only tells it the route, through `HttpServerRoute.update` with the controller as the source, as the agent's Spring Web MVC instrumentation does.
  - The application's code and class path stay as they are: the jar goes to `-Dotel.javaagent.extensions`.
- **It advises `WebRequest.withRoute`, which stays internal.**
  - The router calls it on the request thread once a route matched, before any filter or handler of the route.
  - The module's test runs the real agent and fails when the method's name or parameters change, which a separate repository found only at its next upgrade.
- **Core stays as it was.**
  It carries no OpenTelemetry dependency and no instrumentation, and an application started without the agent runs none of the advice.
- **It is tied to an agent release.**
  The extension API is published as alpha, so the module names the agent version it is built and tested against, and a new agent is a test run.
- A request no route matched keeps `/*`, since no route answered it, which is decision 56's null case.

Rejected: an instrumentation in the agent's own repository, whose release cadence the framework would not control.
Rejected: a `beforeRoute` filter that sets the route through the OpenTelemetry API, which every application would have to register against an attribute the agent owns.
Rejected: making `withRoute` public, which would freeze an internal seam for one consumer.

## 75 · A JSON body is the bytes it was written as

### 75. `WebResponse.json` answers with `Bytes`, written as UTF-8 straight from the tree

The tree is written once, as UTF-8 into a byte array, and that array is the body.
The benchmark's list of 100 records answered 0.6 times what Spring Boot with Jackson did, and now answers 1.05 times as much on Jetty and 1.02 times on Tomcat.

- **The string went.**
  - The tree became a `StringBuilder` filled a character at a time, then a `String`, then the servlet encoded it again.
  - A body of 10 KB cost 114 KB of allocation and 24 µs, against Jackson's 440 B and 9 µs.
  - `rawJson(String)` keeps `Text`, since its text is the caller's.
  - A test that cast a JSON body to `Text` casts it to `Bytes` and reads it as UTF-8, a break taken on purpose.
- **A built object holds a string or a number as it is.**
  - `JsonObject` is two arrays instead of a `LinkedHashMap`, and grows an index past 16 members.
  - `put(key, "x")` stores the `String`, and a read wraps it in a `JsonPrimitive`, so a record of five fields costs three allocations instead of about a dozen.
- **The writer is package-private `JsonOutput`, with no `String.charAt` in its loops.**
  - `charAt` has one profile for the process, and once a string outside Latin-1 passes through it, every loop calling it compiles slower.
  - A string is copied once with `getChars` and checked in that array.
  - A key repeated across the objects of one document is encoded once and copied after that.
- **A platform thread keeps its buffer, up to 64 KB, as a plain `byte[]` in a `ThreadLocal`.**
  - The next document neither grows nor zeroes it, and a container that undeploys the application holds none of its classes.
  - A virtual thread keeps nothing, since it lives for one task.

Rejected: writing straight to the servlet's stream, which needs a new `Body` kind and leaves a test nothing to assert on.
Rejected: keeping `Text` and building the string from bytes, which keeps one of the two copies and the second encoding pass.

## 76 · One JSON engine, two ways to state a mapping

### 76. `JsonOutput` and `JsonInput` are the engine, and a mapping is a lambda over them or a codec the build generates

Every document goes through one byte-level writer and one byte-level pull parser, and a mapping is either written against them or generated from the type by `silk-json-processor`.
The tree of decision 75 stayed as a value type, and stopped being the way out and in.

- **The tree was the cost.**
  - A list of 100 records took 12.6 µs and 29.8 KB to write through the tree and 25.5 µs and 82 KB to read through it, against Jackson's 12.0 µs and 25.0 µs: level, not ahead.
  - Written straight into the output and read straight off the input, the same list takes 5.2 µs and 11 KB and 6.0 µs and 18 KB, and the 27-byte object takes 25 ns against Jackson's 133 ns.
  - fastjson2 writes it in 4.4 µs and reads it in 6.0 µs, with `sun.misc.Unsafe` under both, which the JDK is retiring and core will not take.
- **`JsonWriter<T>` became `(value, out) -> ...`**, and the fluent form, `out.object().put(...).end()`, keeps the hand-written mapping one lambda long.
  - `JsonWriter.tree(fn)` keeps the old shape for a mapping that reads better as a tree.
  - A `JsonReader<T>` reads from the input, `JsonReader.object(fn)` still hands a hand-written reader the tree of one object, and `JsonReader.list` reads elements one at a time.
- **Keys are matched as bytes.**
  - `JsonKey.of(name)` holds the member as written, with and without the comma before it, so a generated codec neither escapes a key per record nor makes a string of one per member read.
  - A generated read tries the key declared next with `nextKeyIs`, which compares comma, quotes, and colon in place, and goes through `nextKey()` only for a key out of that order.
  - A key repeated across the records of one document is encoded once on the way out and is one string on the way in.
- **Bytes go in and out eight at a time, through the JDK's byte-array view.**
  - `MethodHandles.byteArrayViewVarHandle` checks its index as an array access does, and the compiler makes each call one load or one store.
  - It looks up no class and no member, so decision 8's rule holds, and a native image built from it needs no configuration.
  - A string is scanned a word at a time for a byte it cannot hold as itself, a short integer is counted and converted with three multiplications, and a key is written with two stores.
  - Reading the list went from 13.0 µs to fastjson2's 6.0 µs this way, and writing it from 7.0 µs to 5.2 µs.
  - A quote or a backslash is escaped in the loop that writes plain ASCII, and that loop compares each character instead of looking it up in a table, which took writing the list from 5.3 µs to 4.7 µs against fastjson2's 4.5 µs.
  - fastjson2's lead on the way out is a string with nothing to escape, 4.4 µs against 3.6 µs for the same list, since it reads a `String`'s own bytes where core widens them with `getChars` and narrows them back a character at a time.
- **Each kind of string and key then got a path of its own (2026-10-11).**
  - A string outside ASCII is checked and decoded into chars in one pass, its ASCII prefix widened unchecked, which took reading the list in Korean from 11.0 µs to 5.6 µs against fastjson2's 7.9 µs.
  - A generated read chains the declared keys first, and `keyIndex` switches on `JsonInput.keyHead()`, the four bytes where the next member stands, which took reading the list from 6.0 µs to 5.5 µs and reading it with its keys reversed from 9.5 µs to 8.0 µs.
  - `put(JsonKey, ...)` checks the state once and writes key and value, a number below 1000 goes out with one store, and a three-byte character with one `putInt`, which took the list with nothing to escape from 4.4 µs to 4.2 µs and the Korean one from 4.4 µs to 4.0 µs.
  - A string of 64 characters or more is narrowed by the `US_ASCII` encoder, which stops at the first character past ASCII, and checked a word at a time, which took writing 100 records with a 200-character description from 15.0 µs to 8.6 µs and costs the list 2% to 2.5%.
- **The shapes other programs write, and values from a fixed set, got paths of their own too (2026-10-11, later).**
  - `nextKeyIs` passes over whitespace before a key and after its comma, and checks a comma and one space first, which took reading the list as Python's `json.dumps` spaces it from 10.0 µs to 6.6 µs, and indented from 11.6 µs to 8.6 µs, against fastjson2's 7.1 µs and 8.1 µs.
  - Once a generated read has left the declared order, each key goes straight to `keyIndex`, which took the reversed list from 8.2 µs to 7.2 µs against fastjson2's 6.1 µs.
  - An integer of 8 to 16 digits is read two words at a time, which took 100 ids of 18 digits from 6.5 µs to 5.9 µs and of 13 digits from 6.1 µs to 5.9 µs.
  - An empty or one-character string comes from a table, which took records of such strings from 3.4 µs and 13.9 KB to 2.8 µs and 5.5 KB.
  - `JsonKey.names(constants)` encodes an enum's names once, `put(key, name)` copies one, and `readOneOf(names)` compares them in place, which took 100 orders from 2.9 µs to 2.4 µs out and from 4.6 µs to 3.0 µs in, against fastjson2's 2.7 µs and 3.1 µs.
    A generated codec keeps one table per enum type, so an enum in a collection or a map is written with `value(name)` and read the same way.
  - A long string finds its quotes and backslashes with `String.indexOf`, checks the narrowed bytes for control characters only, and moves those bytes up past an escape rather than narrowing them again, which took the 200-character descriptions from 8.9 µs to 6.9 µs against fastjson2's 6.3 µs.
  - The threshold stays 64: a plain string pays on the long path from about 16 characters on Temurin 21, Temurin 25, and GraalVM's compiler alike, but one with an escape only from 48 to 64 characters on Temurin 25 and from 64 to 96 on the other two, and the list's 26- to 28-character strings with quotes took it to 6.5 µs against 4.8 µs.
  - Writing a string's bytes with no check at all, the floor, writes the plain list in 2.7 µs against fastjson2's 3.7 µs, and checking the copy a word at a time takes it to 4.0 µs: the gap left on short strings is the string's representation, all of it.
- **A number with a fraction is converted from its digits and to them, with no string made.**
  - A significand up to 2^53 with a power of ten from -22 to 22 takes one multiplication or division (Clinger), the rest of 19 digits takes Eisel-Lemire's 128-bit product, and only a longer number or an undecided rounding goes to `Double.parseDouble`.
  - Reading 100 places with three such numbers each went from 12.6 µs and 43.9 KB to 5.3 µs and 11.1 KB, against fastjson2's 5.2 µs and Jackson's 24.7 µs.
  - `readFloat` rounds once from the digits, since `(float) readDouble()` rounds twice and can land on the wrong float.
  - On the way out, Giulietti's Schubfach, the algorithm of `Double.toString` since JDK 19, finds the shortest decimal, and its digits are laid out in the buffer eight to a word.
  - Writing the places went from 16.5 µs and 35.6 KB to 9.3 µs and 8.5 KB, against fastjson2's 9.4 µs and Jackson's 19.2 µs.
  - `value(float)` writes the text of `Float.toString`, since the `double` a float widens to writes `0.1f` as `0.10000000149011612`.
- **The processor is a module of its own, and ships nothing.**
  - It runs inside javac, and the code it writes calls the type's own accessors and constructor, so decision 8's rule holds: no reflection, no registry, no `ServiceLoader`, and no native-image entry.
  - The vocabulary is Jakarta JSON Binding's, read by qualified name, so the processor depends on the API no more than the runtime does, and a type annotated for Yasson keeps its annotations.
  - `@JsonBound(Other.class)` on a mixin binds a type the web tier does not own, which is how the example binds `DeckSummary` without the domain importing the framework: decision 8's seam, kept.
  - Declaration order, not JSON-B's lexicographical default, and a component is required unless it is `@Nullable` or an `Optional`, which is decision 34's contract carried into the generated code.
- **The rename decision 33 held against generated code is now an option.**
  `-Asilkjson.names=explicit` fails the build on a property without a `@JsonbProperty` name, and the manual states the trade either way.
- **The body is kept as bytes**, and `bodyJson` parses them as they arrived, so a malformed UTF-8 sequence is a 400 rather than a replacement character in a value.
- **A `Bytes` body carries its length on every method**, which decision 75 left to HEAD alone, so a 10 KB answer no longer goes out chunked.

Rejected: a registry from `Class` to codec in core, which is `json(Object)` with the reflection taken out and the lookup by name left in.
Rejected: generating on top of jackson-core, as avaje-jsonb does, since its generator wrote the same list in 13.7 µs.
Rejected: an output that writes a generated codec's bytes unchecked, which wrote the list 5% faster than the checked calls and would let a codec write a document that is not JSON.
Rejected: writing a double's digits from a table of pairs, which wrote the places in 10.0 µs against the word's 9.3 µs.
Rejected: counting a number's digits eight at a time, which read the places in 5.7 µs to 6.1 µs against the byte loop's 5.3 µs, since a run of two to six digits ends before a word pays.
Rejected: a pass over the whole string that only flags what needs an escape, before or while writing it, since the JIT compiler of JDK 25 vectorizes neither the narrowing of a `char` to a `byte` nor the flag, and the list took 7.4 µs to 9.2 µs against 5.3 µs.
Rejected: the escaping loop nested around the plain one, which measured no faster than leaving the rest of the string to the slow loop.
Rejected: decoding in one pass only a string whose ASCII prefix is under 16 bytes, which measured the same or slower than widening the prefix on every shape (8.1 µs against 6.9 µs with Korean at the tail).
Rejected: splitting the slow writing loop into a hot one for one- to three-byte characters and the rest, which on top of `putInt` wrote the Korean list in 3.95 µs against 3.97 µs, within the noise.
Rejected: `String.getBytes` for a string's bytes, since into a new array it allocates per string and measured slower, and into the buffer it cannot tell a character past Latin-1 from the byte it is cut down to.
Rejected: writing an enum as `put(key, constant.name())`, which measured the same as a name and then a value.
Rejected: giving the short-string loop a body apart from the long-string branch, which wrote the list in 4.77 µs against 4.82 µs; the 2% the long path had cost the list no longer shows (4.68 µs without it, 4.72 µs with it).
Rejected: a string's bytes from `getBytes(UTF_8)`, checked a word at a time and copied, which wrote the plain list in 4.37 µs against 4.33 µs.
Rejected: carrying only the first eight digits of a long integer into the scanning loop, which read the 18-digit ids in 6.1 µs against two words' 5.9 µs.
Rejected: copying a string's Latin-1 bytes with `MemorySegment.setString` and checking them a word at a time, final since Java 22 and in reach once Java 25 became the floor (decision 79).
Under 64 characters it wrote the list in 5.43 µs against 4.91 µs and the 27-byte object in 36 ns against 28 ns, the call's own cost outweighing the copy it saves.
From 64 on it wrote the long descriptions in 7.05 µs to 7.13 µs against 6.70 µs to 6.85 µs, where the `US_ASCII` encoder already narrows through an intrinsic.
Rejected: a switch on a hash of the key's head, a multiplication and a shift into a table twice the heads' size, which the compiler makes a jump table where it makes a search of the heads themselves.
It read the reversed records in the same 7.35 µs, and the indented and the `json.dumps` ones 3% to 4% slower.
Rejected: passing an indent's spaces eight at a time once the first whitespace byte is past, which read the indented records 7% slower and the `json.dumps` ones 17% slower, since a run of whitespace in a document is a newline and a few spaces, or one space.
Rejected: `@JsonbVisibility`, `@JsonbNumberFormat`, and the JSON-P serializers, each a compile error that says so, since the first takes a reflective strategy and the others a runtime the generated code does not have.

## 77 · A JSON library of its own

### 77. The JSON engine is `silk-json`, a module tied to nothing, which core is built on

The engine, the tree, the writers and readers, and `@JsonBound` moved out of `spider-silk-core` into `silk-json`, under the group and the package `net.benelog.silkjson`, and the processor became `silk-json-processor`.
Core depends on it, and it needs nothing but the JDK at run time.

- **It is worth having on its own.**
  - It reads at fastjson2's speed with neither `sun.misc.Unsafe` nor reflection, generates codecs from the JSON-B annotations, and runs in a native image with no configuration (decision 76), which serves an application on any framework.
  - The package had no tie to the web already, apart from two types.
    `JsonSink` and `JsonStreamWriter` frame a streamed answer, so they went to `net.benelog.spidersilk`, beside `StreamWriter`.
- **The name is the library's, not the framework's.**
  - `spider-silk-json` would read as a part of the framework, and keep the library out of applications that are not Spider Silk ones.
  - `silk-json` says what it is and where it comes from, and no artifact on Maven Central had the name.
  - The package moved in the release that already breaks `JsonWriter` and `JsonReader`, so an application changes its imports once.
- **It stays in this repository until its API settles.**
  - A faster `readDouble`, the JSON-P and JSON-B runtimes, and `@JsonbTypeInfo` are still ahead, and a change across two repositories is released twice.
  - It is released with the framework, at the framework's version, and a repository of its own can start a version line of its own.

Rejected: `spider-silk-json`, which names the framework rather than the library.
Rejected: a repository of its own now, which doubles the release, the manual, and the benchmark while the API still moves.

## 78 · A JSON body is written where it is sent

### 78. `WebResponse.json` answers with a `Json` body, which the servlet writes into the thread's buffer and sends from there

The body holds the value and its writer, and `AppServlet` writes the document when the answer goes out, so no array the size of the document is copied out of the buffer.
That copy was 16% of a write profile, and 10 KB of allocation per request for the benchmark's list of 100 records.
It answers decision 75's Rejected line: the test still has something to assert on, and the buffer never leaves the servlet.

- **The buffer stays in the servlet.**
  - A `WebResponse` is a public immutable value, which a constant or a filter can hold.
    A body that carried the buffer would read another request's JSON once the buffer went back to the thread.
  - The body carries the value and the writer instead, and is written again for each request it answers.
  - `AppServlet` releases the buffer in `service`'s `finally`, after a GET, a HEAD, a gzip, and a failed write alike.
- **It is written where a template is rendered.**
  - The servlet writes it once every filter has answered, while exception handling still applies, so a writer that throws reaches `App#exception`.
  - A writer that leaves a container open fails there too, before a byte is sent, rather than sending half a document.
  - The answer to that failure skips the response filters, as the answer to a filter's own failure does, and a JSON error answer whose writer fails too leaves a plain 500.
- **`JsonOutput` gained `length()`, `writeTo(stream)`, and `release()`.**
  - `release()` is the hand-back `toBytes()` already did, and a second call does nothing.
  - After it, `length()` and `writeTo` throw, and the output writes into an empty array of its own, so a writer that kept the output cannot write into the next document.
- **Gzip and tests read a copy.**
  - Gzip deflates from the servlet's buffer, so a compressed document is written once.
  - `toBytes()` and `toJson()` on the body write the document anew, which is what a test or a filter reads.
- **The value is read when the answer is written.**
  - A value the handler changes after returning it changes the answer, as a model value or a `bytes` array would.

Rejected: a length and a release on `Bytes`, holding the buffer from the handler on, since a held response would then see another request's document.
Rejected: writing straight to the servlet's stream, which leaves no length for `Content-Length` and a failure halfway with half a document sent.

## 79 · The Java release

### 79. Spider Silk requires Java 25, the long-term release after 21

Every module compiles with `release = 25`, the Jib base of the Gradle plugin and the Maven parent is `eclipse-temurin:25-jre`, and CI builds on 25.
25 is the first long-term release with both of what 21 lacked.

- **What 21 lacked.**
  - A `synchronized` block pinned a virtual thread to its carrier, so decision 16 had to warn against one around a blocking call.
    Java 24 stopped that (JEP 491), and a handler on virtual threads needs no `ReentrantLock` in its place.
  - The foreign memory API was a preview, and `MemorySegment.setString` is the one public way to copy a Latin-1 string's bytes with no widening to `char`.
    Measured on 25, it does not pay, so silk-json does not use it (decision 76's Rejected line).
    The floor still matters to it: a multi-release jar is no longer the cost of trying the next public path.
- **Why not 22, 23, or 24.**
  - None is a long-term release, and their updates have ended, so an application on one runs with no security fixes.
  - A floor below 25 would hold the code to it and gain nobody a supported JDK.
- **The Gradle plugin stays at 21.**
  - It runs in Gradle's JVM, not the application's, and a build whose daemon runs on an older JDK than its toolchain still applies it.

Rejected: a multi-release jar with a `META-INF/versions/22` copy of the string writer, which keeps 21 at the cost of two string paths to test and measure, for a path that measured slower.
Rejected: 22, the first release with the foreign memory API final, whose updates ended in 2024.

## 80 · JSON-P on silk-json

### 80. `silk-json-jsonp` implements JSON-P 2.1 on silk-json, as a module apart from core

`SilkJsonProvider` parses with `JsonInput`, writes with `JsonOutput`, and builds an immutable tree of its own, and the build runs the JSON-P TCK 2.1.1 against it in `check`.
`JsonpCodecs` hands the JSON-P tree to core through `JsonWriter` and `JsonReader`, so core's API stays silk-json's (`notes/jakarta-json-support.md` has the review).

- **A module of its own, under silk-json's name.**
  - Implementing `jakarta.json` needs `jakarta.json-api`, and silk-json needs nothing but the JDK at run time (decision 77).
  - It depends on silk-json and the API alone, so an application that is not a Spider Silk one takes it, as it takes silk-json.
  - The name is `silk-json-jsonp` and the package `net.benelog.silkjson.jsonp`, from the build's rule that the project name is the package (decision 32).
- **silk-json gained two methods, and nothing else changed.**
  - `JsonInput.peek()` answers the kind of the next value from its first byte, which a pull parser needs before it reads.
  - `JsonInput.position()` answers the byte index, from which the parser counts a line and a column only when asked.
- **A small document is read whole, and a large one streams around `JsonInput` rather than through it.**
  - `JsonInput` reads a byte array, and refilling a buffer would touch the hot paths tuned a word at a time (decision 76).
  - A document of at most 1 MiB is parsed by one `JsonInput`, as before.
  - Past that, `StreamingJsonParser` hands the bytes it has buffered, at most 64 KiB at a time, to one `JsonInput`, which reads as many values as they hold.
  - Where such a run's bytes end inside a value, the run stops before that step, and the parser enters the containers the run was in and reads the step off the stream, so failures and locations are those of the document held whole.
  - A value no run holds goes to a `JsonInput` of its own, a number or a literal as the bytes a number or a word is made of, and what its parser leaves goes back to the stream.
  - The TCK runs a second time with every document streamed in pieces of 16 bytes, and a test parses 128 MB in a heap of 64 MB.
  - UTF-8 bytes go to the parser as read, and a `Reader` or UTF-16 or UTF-32 is encoded once more, a buffer at a time.
  - A parser reads the start of its stream when it is made, and a reader in `read()`, which is where the TCK expects each one's I/O error.
- **The services file is the spec's entry point, not a lookup of this project's.**
  - `jakarta.json.Json` calls `ServiceLoader` on every call, inside the API jar.
  - The module only names the provider there, and `new SilkJsonProvider()` reaches nothing.
  - Server discovery stays rejected: no code of core or silk-json reads a services file.
- **Behaviour the spec leaves open follows Parsson.**
  - Pretty printing is Parsson's layout, laid over the compact bytes by a filter, so `JsonOutput` stays compact.
  - A double goes out as `Double.toString` writes it, as Parsson writes it, where the javadoc names `BigDecimal.valueOf(value).toString()`.
  - A tilde outside an escape in a pointer stands for itself, which the TCK accepts and RFC 6901 leaves to the application.
- **Inside `JsonpCodecs.object(fn)`, the tree's exceptions are a 400.**
  - JSON-P answers a missing key with `NullPointerException` and a wrong kind with `ClassCastException`, which would be a 500 (decision 8).
  - The tree throws them as marked subclasses, whose message names the key, and any other one answers 400 with a general message.

Rejected: `silk-json-p`, whose package by the build's rule is `net.benelog.silkjson.p`.
Rejected: the JSON-P tree in core's API, which changes every JSON signature of core and loses the 400 for a missing key (`notes/jakarta-json-support.md`).
Rejected: buffer refills inside `JsonInput`, before a benchmark shows what they cost its hot paths.
Rejected: a `JsonInput` per value of a large object or array, which made a parser and a key table per record and read 1.5 to 3.8 times slower than the document held whole.
Rejected: scanning a run's bytes for the end of its last whole value before parsing them, a second pass over every byte that a run stopping at the step it cannot finish does without.

## 81 · JSON-B without reflection

### 81. silk-json takes every part of JSON-B that needs no reflection, and leaves the rest out rather than behind an opt-in

This settles what decision 77 left open as "the JSON-P and JSON-B runtimes" and `@JsonbTypeInfo`.
The processor reads more of the annotations, and `silk-json-jsonb` holds what runs at run time (`notes/jakarta-json-support.md` has the review).

- **What needs a class looked up or read is out.**
  - `JsonbBuilder.create()`, a type with no `@JsonBound`, `@JsonbVisibility`, and `JsonbConfig` stay out.
  - The module is not a JSON-B implementation, and does not run the JSON-B TCK, most of which binds unannotated types.
- **`SilkJsonb` is a map the application fills, one instance at a time.**
  - `Jsonb.fromJson(text, Deck.class)` cannot be implemented without one, so the map is the price of the interface.
  - It differs from the registry decision 76 rejected in three ways: it is not in core or in generated code, nothing fills it but a line naming the type, and nothing global holds it.
- **A subtype is chosen without a tree.**
  - `JsonInput.peekOneOf` finds the key, wherever it stands, and leaves the input before the object, so a subtype's codec reads it unchanged and skips the key as a member it does not know.
  - The key goes out first through `writeMembers`, which every codec has, since a subtype cannot know its parents when one is bound through a mixin.
  - A subtype's own codec writes no key, where Yasson writes it: a codec writes what its own type says.
- **A generic codec is built where it is used.**
  - A constant in the using codec would make two codecs' static initializers depend on each other, which can deadlock across two threads.
  - It costs a few allocations per use, and an application that minds keeps one in a constant.
- **Numbers and times follow Yasson on the wire, and differ where a server's setting would leak in.**
  - `@JsonbNumberFormat` is a string, and `TIME_IN_MILLIS` a number, as Yasson writes them.
  - A number's default locale is `Locale.ROOT`, not the JVM's, so its wire format does not change with the machine.
  - A date pattern with no locale takes the JVM's default locale, as `DateTimeFormatter.ofPattern` and Yasson do, so a month or a day name in it changes with the machine until the annotation names a locale.
  - A number in a format is read whole and exactly, where Yasson's `parse` stops at the first character it cannot read.
- **A serializer's parser reads a copy of the value's bytes.**
  - The input then moves past the value however little of it the deserializer reads.
  - Generated code calls `JsonbCodecs`, so a type that uses neither annotation never needs the module.

Rejected: a reflection fallback in an opt-in module, Micronaut's way, which makes an exception to the rule official.
Rejected: `Jsonb` looking up a generated class by name, which is `Class.forName` behind a convention.
Rejected: `@JsonbTypeInfo` reading the object into a tree first, Yasson's way, which costs an allocation per member to find one key.
Rejected: a key written by the subtype's own codec, which a mixin-bound parent could not reach and which would change `<Subtype>Json.CODEC` for every other use.

## 82 · A route or pattern that could never match

### 82. Malformed segments and covered routes throw where they are written, before 1.2.0 ships

A pattern segment is a literal, `{name}`, a final `*`, or a final `{name*}`, and a route that earlier routes of its method already answer in full throws.
Registration order stays the tie-break, and the check reports the cases that order would leave dead.

- **Malformed segments are refused, not read as literals.**
  `/admin/**`, `/admin*`, and `/admin/*.json` registered and guarded nothing, a guard that failed open.
  The `**` message names `/admin/*`, the spelling that means what an Ant-style reader intended.
- **Coverage is decided by probing the router, not by a second rule.**
  - A pattern offers one probe path per length it matches, its literals in place and `{}` for each variable, which no literal can be.
  - A route is dead when every probe already finds an earlier route, and a tail is probed up to one past the longest earlier route.
  - Two routes can cover one between them (`/files` and `/files/{name}/*` before `/files/{path*}`), and both are named.
- **Methods are separate tables.**
  An explicit `head` route answers HEAD before any GET route, so it is weighed against earlier `head` routes only, and a GET route it overlaps still answers its GETs.
- **A null handler is refused at registration**, as a null filter already was.
- `OpenApi` refuses what the router refuses, and `StaticFiles.hostedPath` refuses a brace as it refuses a `*`.

Rejected: ordering routes by specificity instead of registration.
It would make `/items/new` after `/items/{id}` work, but the table would no longer be the list `app.routes()` reports in the order it is consulted.

## 83 · The port a server factory cannot drop

### 83. Each server takes the port in its constructor, as a breaking 1.2.0

`JettyServer`, `TomcatServer`, and `UndertowServer` take the port in their constructor, and the `port(int)` setter goes, with no deprecated alias, for decision 59's reason.
A factory received the port and had to pass it on by hand, and one that tuned the server and forgot `.port(port)` compiled and bound 8080 whatever `start(port)` asked for.

- **The constructor is the factory's signature.**
  `(App, int)` matches `WebServerFactory.create`, so `TomcatServer::new` is a whole factory, and the default is `JettyServer::new`.
  A tuned factory is `(a, port) -> new JettyServer(a, port).sessions(false)`, with the port in the one call that cannot be left out.
- **`WebServerFactory` keeps its `(App, int)` shape.**
  A custom `WebServer` with the same constructor is named the same way.
- **One default port, on `App`.**
  Only `app.start()` still needs a default, and it applies to whichever server the factory builds, so `App.DEFAULT_PORT` replaces the three per-server constants that nothing read any more.
- `port()` still answers the port actually bound, which is how `start(0)` is read back.

Rejected: keeping `port(int)` as a deprecated alias, and keeping `JettyServer.DEFAULT_PORT` as the default for every server.

## 84 · The session cookie's SameSite, and cross-site request forgery

### 84. The session cookie is `SameSite=Lax` on every embedded server, and the rest of cross-site request forgery is a request filter the manual prints

The session cookie goes out with `SameSite=Lax`, the value `cookie(name, value)` already set, and an application states another value through its server's own customizer.
Core gains no CSRF type: the Sessions and Flash page prints a `beforeRequest` filter that a test runs as printed.

- **Each server module sets it, beside `HttpOnly`.**
  - Jetty calls `SessionHandler.setSameSite(LAX)`.
  - Tomcat sets the `SessionCookieConfig` attribute in the initializer that already sets the tracking modes, since it takes the attribute only while the context starts, and an initializer a `customizeContext` adds runs after it.
  - Undertow sets the attribute on the deployment's `ServletSessionConfig`, and decision 70's commit listener sends it.
- **No setter.**
  A customizer reaches the value on every server, and a test per server runs the snippet the manual prints.
- **`Lax`, not `Strict`.**
  `Strict` drops the session on the first page reached from a link on another site.
- **The filter reads `Sec-Fetch-Site`, and `Origin` against `req.scheme()` and `req.host()` where a browser sends no `Sec-Fetch-Site`.**
  - It refuses `same-site` too, the case `Lax` leaves open.
  - A request with neither header passes, because that is what a client that is not a browser sends, and it carries no visitor's cookie.
- **`bodyJson` still reads a body of any `Content-Type`.**
  The page states that a cross-site `text/plain` POST reaches it, and that the filter answers it.

Rejected: a token helper in core, which needs a store and a template hook, where `Sec-Fetch-Site` covers every current browser.
Rejected: Tomcat's `Rfc6265CookieProcessor.setSameSiteCookies`, which applies to every cookie without its own `SameSite`, not to the session cookie alone.
Rejected: refusing a `bodyJson` body that is not declared as JSON, left as a separate call.

## 85 · How large an upload the servers take by default

### 85. The default multipart configuration caps a file and a request at 10MB on every server

Each server's default `MultipartConfigElement` caps one file and the whole request at 10MB, keeps the 1MB in-memory threshold, and answers an upload over it 413.
`multipart(...)` raises it as before.

- **The limit stays the container's.**
  Decision 60 leaves forms and uploads to the container's configuration, and only the default each server ships changes.
- **One number on all three servers**, so switching servers changes no answer.
- **10MB**, ten times the `body()` default: a CSV import or a photo fits, and the example application already stated 10MB.
- **A test per server posts one byte over it** and reads the 413 through `file`, `fileOrNull`, `files`, `param`, `params`, and `formParam`.
- Tomcat's `maxPostSize` and Undertow's 2MB form cap bound a form-encoded body and stay as they were.

Rejected: no default, for decision 60's reason: every endpoint is unbounded unless someone remembers.
Rejected: the limit on `App` beside `BodyLimits`, which decision 60 keeps for the reads core does itself.
Rejected: a public default-size constant, since an application that wants another cap passes a `MultipartConfigElement` of its own anyway.

## 86 · A value one stage of a request hands the next

### 86. Request attributes are one object, in the shape the session has

A value one stage of a request works out for the next is stored and read through `req.attributes()`, a `RequestAttributes` with `get(key)`, `get(key, Class<T>)`, `set(key, value)`, and `remove(key)`.

- It follows decision 59's session object: the same names, null under the plain name, and decision 41's typed read that fails on its own line naming the key and both types.
- There is no `invalidate()`, since a request ends by itself.
- The values are the servlet request's attributes under the application's own keys, where the body and the flash already live, so every `WebRequest` over that request sees them.
  A value a servlet filter or the container set with `setAttribute` reads back, and `raw().getAttribute` reads what this wrote.
- Keys starting `net.benelog.spidersilk.` are refused on every method, because the body's bytes and its marker live there and a write would corrupt them.
- `TestRequest.attribute(key, value)` is singular, as `header`, `cookie`, and `queryParam` are for one value.
  It writes through `attributes().set` at `build()`, so a reserved key fails there as it would behind a server.

Rejected: a namespace of the application's own keys, which would hide what a servlet filter or the container stored and make `raw().getAttribute(key)` miss a value `attributes()` wrote.

## 87 · The status a status page fills

### 87. `req.errorStatus()`, so one status page answers every status in one shape

Inside a status page, `req.errorStatus()` reports the status being filled, beside `errorMessage()`, so one handler registered for several statuses answers each in one shape.

- It is set where every status page runs, so it covers the router's 404 and 405, an `HttpException`, the framework's 500, and a `WebResponse.empty(status)` alike.
- It is cleared once the page answers, so it is null in a handler, a filter, and the request logger, whose status is `RequestCompletion.statusCode()`.
- The manual gives a JSON API one error shape as a loop registering one handler for every status from 400 up.
  The loop covers every `HttpException` and the uncaught 500 too, so no `exception(Exception.class, ...)` is needed, and the 500 keeps its servlet log line.
- HTML and JSON share the one page through a branch on `req.path()`.
  A branch on `req.accepts(...)` throws its 406 inside the page for a caller that takes none of the types, so a page that negotiates reads `acceptedTypes()`.

Rejected: a catch-all `statusPage(handler)`, since the loop says which statuses take the shape and `hooks()` reports each.
Rejected: per-status shorthands and a path-scoped status page, for decision 6's reasons and the rejected table's.

## 88 · A form and a throwing body in WebTest

### 88. `TestClient` sends a form built as `TestRequest` builds one, and a `WebTest` body may throw what a test method may

`TestForm` carries a form field by field, so one name holds several values or files, and `TestClient` sends it URL-encoded without a file and as `multipart/form-data` with one.
`WebTest.test` takes a `WebTest.Body` whose method declares `throws Exception`, and rethrows a checked exception unchanged.

- **The form is a value named after `TestRequest`.**
  `formParam` and `file` are `TestRequest`'s names, so the two halves of the harness read alike.
  - `postForm(path, TestForm)` sits beside `postForm(path, Map)`, which stays for the one-value case, and the two do not clash by erasure.
  - `putForm` and `patchForm` follow, since the framework reads a form on PUT and PATCH as well, and the JSON sends already come as a trio.
  - The multipart body is what a browser sends: names in UTF-8 with `"`, CR, and LF percent-escaped, and a new boundary per body.
- **A checked exception reaches the caller as it is.**
  The test fails with the body's own exception, as a test method that declares `throws Exception` does.
  - `test` declares none, so the hundreds of callers without a `throws` clause still compile.
  - The cost: a caller cannot `catch (IOException e)` around `test`, and an `InterruptedException` passes without the interrupt flag restored.

Rejected: wrapping a checked exception in an unchecked one, which hides the body's exception behind a wrapper.
Rejected: declaring `throws Exception` on `test`, which breaks every caller without a `throws` clause.
Rejected: keeping a `Consumer<TestClient>` overload, which makes every `client -> ...` lambda ambiguous.

## 89 · A form that fails validation

### 89. A refused form answers its page again under 422, and the rule stays in the service

The manual and the example show the flow a server-rendered form needs, with nothing added to core.

- **The rule is the service's.**
  `DeckService` refuses a blank or over-long deck name with an exception type of the example's own, so the form, the rename form, and the JSON API are held to one rule.
- **The handler that can show the form catches it.**
  It answers the same template with the message and the values as typed, under 422 Unprocessable Content, and a success redirects.
  An `exception(...)` handler answers the same exception with 422 for every other route.
- **A field the handler checks is read with a default.**
  `formParam(name)` answers 400 as `text/plain` for an absent field, which a browser never sends for a text input, and passes a blank one, so it is not the check.

Rejected: a `Validator`, a result type, or a binding of form fields in core, for decision 8's reason.
Rejected: redirecting a refused form with its values in flash, which puts what the visitor typed into the session for one request.

## 90 · jte's two modes, named

### 90. `JteTemplates.directory(path)` and `JteTemplates.precompiled()`, beside the constructors

jte's development and production modes are named by static factories, as decision 71 named `StaticFiles.classpath(root)` and `StaticFiles.directory(path)`, so an application picks a mode without importing a jte type.
The constructors stay.

- **What the factories replace.**
  `new JteTemplates(new DirectoryCodeResolver(path))` and `new JteTemplates(TemplateEngine.createPrecompiled(ContentType.Html))` took three jte imports, and the second restated the `ContentType.Html` that `JteTemplates` fixes for its other constructors.
- **`precompiled()` takes jte's default package**, `gg.jte.generated.precompiled`.
  - `spiderSilk { jte() }`, the Maven parent, and the benchmark all leave `generate()` at that package.
  - A build that names another package hands `new JteTemplates(engine)` an engine of its own.
- **A missing class says what writes it.**
  - jte reports only "Failed to load deck.jte", with the class name hidden in the cause.
  - The renderer from `precompiled()` rethrows the same exception type, naming the class and the build step that writes it.
  - Nothing can fail earlier, since the template names are known only at render time, and a package lookup as a resource fails in a native image.
- **`directory(path)` reads the root at render time**, as `StaticFiles.directory` does.
  jte's own not-found message already names the absolute path it tried, which is what a wrong working directory needs.

Rejected: a `JteTemplates.classpath(root)` factory beside `new JteTemplates(root)`.
The constructor is the shape `FreeMarkerTemplates`, `HandlebarsTemplates`, and `ThymeleafTemplates` share, the classpath mode is already the `App` default, and a second spelling of it would split the documentation.

## Rejected — decisions, with the reason

These are closed: reopening one changes what the framework is.

| Idea | Why not |
|---|---|
| `WebResponse.json(Object)`, `req.bodyAsClass(Foo.class)` | Reflection. The whole point is that the wire format changes only when someone edits it. The reflection-free form is decision 76's `json(deck, DeckJson.CODEC)`, a codec named at the call site. |
| Annotation-driven routing | Reflection, plus scanning. |
| Renaming `Handler` to `Action` | In MVC frameworks an `Action` is a per-request object populated by reflection, returning a *result name* that XML or an annotation resolves to a view. `Handler` is a stateless function returning the response itself. The name also breaks the suffix rule (`…Handler` answers a request, `…Writer` fills a body) and strands `ExceptionHandler`. `Action` stays a naming convention for classes that implement `Handler`. |
| A `Controller` interface with `register(App)` in the example | Reading the routes would mean reading every controller. Things that register themselves are the container this framework exists without. |
| A DI container | Not the web tier, and `FlashcardContext` shows the alternative. |
| `silk-json-processor` claiming `@JsonBound`, or codecs without `@Generated`, so that `-Xlint:all -Werror` passes | A claimed `@JsonBound` keeps a processor that supports `*` from running in a round where it is the only annotation. Claiming would not pass such a build anyway: javac's `processing` lint warns about every declaration annotation no processor claims, JUnit's `@Test` included. `-Xlint:all,-processing` is the answer, and the manual says so. |
| `ServiceLoader`-based server discovery | Classpath-driven binding is the magic this framework exists without. |
| Javalin-style plugin registry | Things that configure themselves are how a container starts. Decision 27 is the alternative: three named methods, each taking an inert value. |
| Spark's static-import DSL | Process-global mutable state: one app per JVM, no parallel tests. |
| Path-scoped `error(status, handler)`, or `RouteGroup.error(...)` | JSON under `/api` and HTML elsewhere is one visible branch on `req.path()` or `req.acceptedTypes()`; `req.accepts(...)` throws its 406 inside the page (decision 87). A path on `Guard.Error` would split decision 6's one place that renders a 404, and report a status handler as covering a pattern. |
| `app.ws(path, config)` in core | An upgrade leaves servlet dispatch, so the router, `before`/`after`, `error(status, ...)`, `requestLogger`, `routes()`, and `WebTest` silently stop applying. It would also end the no-lock-in claim of `WebServer`, since `AppServlet` on another container cannot follow. `jakarta.websocket`'s default `Configurator` instantiates endpoints reflectively. It lives in `spider-silk-jetty-websocket` instead (decision 15c). |
