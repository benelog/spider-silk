# Design Decisions

Why Spider Silk has the shape it has: each decision, its reason, and what was rejected on the way.
What each thing *does* is the [manual](https://spider-silk.benelog.net).

- Each decision is a file of its own under [`decisions/`](decisions/), named by its number, and the index below links each one.
- The numbers are load-bearing: the write-ups cross-reference each other by number.
- A new decision is a new file with the next number, plus a row in the index.
- The [rejected list](#rejected--decisions-with-the-reason) at the end closes questions that would otherwise be asked again.
- Open items live in the [issue tracker](https://github.com/benelog/spider-silk/issues), one issue per item, each with the condition that would make it worth doing.

## Index

| # | Decision | Outcome |
|---|---|---|
| [1](decisions/001-embedded-jetty-and-lifecycle.md) | Embedded Jetty, `start`/`stop`/`join`/`port` | ✅ shipped |
| [2](decisions/002-server-seam.md) | `WebServer` / `WebServerFactory` seam for other servers | ✅ shipped |
| [3](decisions/003-jetty-configuration.md) | Jetty settings + `customizeServer`/`Context`/`HttpConfiguration` | ✅ shipped |
| [4](decisions/004-path-scoped-filters.md) | Path-scoped `before`/`after` with trailing-`*` patterns | ✅ shipped |
| [5](decisions/005-route-groups.md) | `path(prefix, group -> ...)` route groups, nestable | ✅ shipped |
| [6](decisions/006-status-code-error-handlers.md) | `error(status, handler)` + `req.errorMessage()` | ✅ shipped |
| [7](decisions/007-test-harness.md) | `WebTest.test(app, client -> ...)` harness | ✅ shipped |
| [8](decisions/008-jsoncodec-seam.md) | `JsonCodec<T>` seam | ✅ shipped |
| [9](decisions/009-static-file-caching.md) | Static files: cache headers, hosted path | ✅ shipped |
| [10a](decisions/010a-cookies-and-repeated-parameters.md) | Cookies and repeated parameters | ✅ shipped |
| [10b](decisions/010b-rest-of-request-api.md) | `formParam` distinct from query, HEAD/OPTIONS | ✅ shipped |
| [11](decisions/011-request-logging-hook.md) | Request logging hook | ✅ shipped |
| [12](decisions/012-graceful-shutdown.md) | Graceful shutdown on by default | ✅ shipped |
| [13](decisions/013-route-introspection.md) | Route introspection: `routes()` and `guards()` → overview page, OpenAPI export | ✅ shipped |
| [14](decisions/014-router-indexing.md) | Router indexed by method and first segment | ✅ shipped |
| [15a](decisions/015a-sse.md) | SSE: event framing over the servlet response | ✅ shipped |
| [15b](decisions/015b-websocket-in-core-rejected.md) | WebSocket in core | ❌ rejected |
| [15c](decisions/015c-websocket-as-spider-silk-jetty-websocket.md) | WebSocket as `spider-silk-jetty-websocket`, outside core | ✅ shipped |
| [16](decisions/016-virtual-threads.md) | Virtual threads | ✅ shipped |
| [17](decisions/017-split-spider-silk-test.md) | Split `spider-silk-test` out of core | ✅ shipped |
| [18](decisions/018-webcontext-split-into-webrequest-and-sealed-webresponse.md) | `WebContext` split into `WebRequest` + sealed `WebResponse` | ✅ shipped |
| [19](decisions/019-examples-routing-table-in-one-place.md) | Example: no `Controller` interface, one routing table | ✅ shipped |
| [20](decisions/020-testrequest-and-no-mock-library.md) | `TestRequest` in `spider-silk-test`, and no mock library | ✅ shipped |
| [21](decisions/021-status-type.md) | `HttpStatus`: an enum, not an int | ✅ shipped |
| [22](decisions/022-spider-silk-tomcat-with-jetty-still-default.md) | `spider-silk-tomcat`, with Jetty still the default | ✅ shipped |
| [23](decisions/023-spider-silk-undertow.md) | `spider-silk-undertow`, the third server | ✅ shipped |
| [24](decisions/024-redirect-default.md) | `redirect` defaults to 302, and only accepts a 3xx | ✅ shipped |
| [25](decisions/025-gradle-plugin.md) | `spider-silk-gradle-plugin`: packaging conventions | ✅ shipped |
| [26](decisions/026-maven-counterpart.md) | `spider-silk-maven-parent`: a parent POM, not a Maven plugin | ✅ shipped |
| [27](decisions/027-three-every-deployment-turns-on.md) | CORS, gzip, and security headers named on `App`, not filters or plugins | ✅ shipped |
| [28](decisions/028-accept-header.md) | Content negotiation: `accepts(...)` answers with a type, not a serializer | ✅ shipped |
| [29](decisions/029-openapi-export.md) | `spider-silk-openapi`: the route list as an OpenAPI document, outside core | ✅ shipped |
| [30](decisions/030-route-descriptions.md) | Route descriptions: an overload, not an annotation | ✅ shipped |
| [31](decisions/031-pre-compressed-sibling.md) | Pre-compressed `.br`/`.gz` siblings, named on `StaticFiles` | ✅ shipped |
| [32](decisions/032-public-surface-before-1-0.md) | One name for the group id, the package root, and the module name | ✅ shipped |
| [33](decisions/033-json-too-big-to-hold.md) | Streamed JSON and NDJSON, on the `Stream` body already there | ✅ shipped |
| [34](decisions/034-contract-checked-against-code.md) | Six places the contract and the behaviour disagreed | ✅ shipped |
| [35](decisions/035-argument-order-of-body.md) | The content type first, on every body that takes one | ✅ shipped |
| [36](decisions/036-argument-order-of-exception-handler.md) | The request first in `ExceptionHandler`, as in every other handler | ✅ shipped |
| [37](decisions/037-type-of-elapsed-time.md) | `RequestLogger` reports a `Duration`, not a count of milliseconds | ✅ shipped |
| [38](decisions/038-typed-parameters-beyond-named-forms.md) | `param(name, parser)`: one seam for every type with no named form | ✅ shipped |
| [39](decisions/039-file-handler-chose.md) | `WebResponse.file(Path)`, with the content-type table kept private | ✅ shipped |
| [40](decisions/040-reads-that-only-raw-reached.md) | Read-only delegates for what only `raw()` reached | ✅ shipped |
| [41](decisions/041-session-read-under-type-and-ended.md) | `sessionAttr(key, Class<T>)` and `invalidateSession()` | ✅ shipped |
| [42](decisions/042-upload-streamed-absent-or-repeated.md) | Uploads that stream, an optional upload as null, and `files(name)` | ✅ shipped |
| [43](decisions/043-tail-of-wildcard-route.md) | A named tail variable, `/files/{path*}`, read with `pathParam` | ✅ shipped |
| [44](decisions/044-reading-object-whose-keys-are-data.md) | `JsonObject` iterates as members, with `optObject`/`optArray` and `isString`/`isNumber`/`isBoolean` beside it | ✅ shipped |
| [45](decisions/045-fourth-sse-field.md) | `SseStream.retry(Duration)`, written where it is called | ✅ shipped |
| [46](decisions/046-response-header-map.md) | Response header names compare case-insensitively, and stay single-valued | ✅ shipped |
| [47](decisions/047-call-site-that-says-whether-it-reads.md) | `setSessionAttr` for the write, and `paramOrNull` for the optional string | ✅ shipped |
| [48](decisions/048-parser-on-named-source.md) | `queryParam(name, parser)` and `formParam(name, parser)`: a parser on a named source | ✅ shipped |
| [49](decisions/049-body-read-twice.md) | `body()` keeps the text it read, and the unread body goes out once | ✅ shipped |
| [50](decisions/050-what-immutable-response-is-immutable-about.md) | A response copies its cookies and its template model, and not its bytes | ✅ shipped |
| [51](decisions/051-when-registration-closes.md) | Registration closes when a servlet is initialized, and settings are copied when registered | ✅ shipped |
| [52](decisions/052-filter-over-every-response.md) | `responseFilter(filter)`: one filter that sees every response, before CORS, security headers, and gzip | ✅ shipped |
| [53](decisions/053-consistent-api-contracts-before-1-0.md) | Explicit filter scope, parameter absence, response mutation, and transmission results | ✅ shipped |
| [54](decisions/054-nullness-in-signatures.md) | Nullness in the signatures: JSpecify `@NullMarked` packages, checked by NullAway | ✅ shipped |
| [55](decisions/055-where-release-goes.md) | Releases go to Maven Central from a tag, as one signed bundle | ✅ shipped |
| [56](decisions/056-route-request-matched.md) | `req.route()` reports the route that answered | ✅ shipped |
| [57](decisions/057-what-exception-handler-catches.md) | An `HttpException` passes a broader exception handler by | ✅ shipped |
| [58](decisions/058-what-request-logger-is-told.md) | `RequestCompletion` carries the exception the request was answered for | ✅ shipped |
| [59](decisions/059-names-first-reader-guesses-wrong.md) | A pass over names a first reader guesses wrong, taken as a breaking 1.2.0 | ✅ shipped |
| [60](decisions/060-how-much-of-request-body-core-holds.md) | `body()` and each `bodyNdjson` line bounded in bytes, 1MB by default | ✅ shipped |
| [61](decisions/061-body-that-fails-halfway.md) | A body that fails after commit aborts the transfer | ✅ shipped |
| [62](decisions/062-how-strict-json-parser-is.md) | Strict RFC 8259 parsing, whole numbers read from the token's digits | ✅ shipped |
| [63](decisions/063-body-core-cannot-read.md) | A body the container or the JVM cannot read is a 4xx, never a 500 | ✅ shipped |
| [64](decisions/064-validators-for-file-build-stamped.md) | A modification time before 2000 is a build's stamp, and the tag comes from the content | ✅ shipped |
| [65](decisions/065-sse-streams-at-jvm-shutdown.md) | The application's own shutdown hook closes open SSE streams | ✅ shipped |
| [66](decisions/066-error-from-application.md) | An `Error` is answered and reported as an exception is | ✅ shipped |
| [67](decisions/067-stream-whose-client-stopped-reading.md) | Closing an SSE stream does not wait for a blocked write | ✅ shipped |
| [68](decisions/068-header-value-container-would-refuse.md) | A header value core writes is made valid, or refused, where it is set | ✅ shipped |
| [69](decisions/069-one-reader-per-body-and-head-under-gzip.md) | A body goes to one reader, and a HEAD under gzip carries no length | ✅ shipped |
| [70](decisions/070-request-path-refused-alike-on-every-server.md) | A request path is refused alike on every server | ✅ shipped |
| [71](decisions/071-second-pass-over-first-reader-guesses.md) | A second pass over shapes a first reader guesses wrong: `expireCookie`, `@CheckReturnValue`, `event(name)`, `StaticFiles.classpath`, `Model.of` | ✅ shipped |
| [72](decisions/072-why-jte-among-engines-that-compile.md) | jte is the default engine, with its costs against the other engines that compile | ✅ shipped |
| [73](decisions/073-template-model-is-value-not-map.md) | A template takes an immutable `Model`, and a `Map` comes out only at the engine's edge | ✅ shipped |
| [74](decisions/074-naming-span-by-its-route.md) | `spider-silk-opentelemetry-agent`: the matched route as the span's `http.route` | ✅ shipped |
| [75](decisions/075-json-body-is-bytes-it-was-written.md) | `WebResponse.json` answers with `Bytes`, written as UTF-8 straight from the tree | ✅ shipped |
| [76](decisions/076-one-json-engine-two-ways-to-state.md) | One byte-level JSON engine, with hand-written and generated mappings on top of it | ✅ shipped |
| [77](decisions/077-json-library-of-its-own.md) | `silk-json`, a JSON library tied to nothing, which core is built on | ✅ shipped |
| [78](decisions/078-json-body-is-written-where-it-is.md) | `WebResponse.json` answers with a `Json` body, written into the thread's buffer and sent from there | ✅ shipped |
| [79](decisions/079-java-release.md) | Java 25 is the floor | ✅ shipped |
| [80](decisions/080-json-p-on-silk-json.md) | `silk-json-jsonp`: JSON-P 2.1 on silk-json, a module apart from core | ✅ shipped |
| [81](decisions/081-json-b-without-reflection.md) | `silk-json-jsonb`: every part of JSON-B that needs no reflection, and the rest left out | ✅ shipped |
| [82](decisions/082-route-or-pattern-that-could-never-match.md) | Malformed pattern segments and routes an earlier route covers throw at registration | ✅ shipped |
| [83](decisions/083-port-server-factory-cannot-drop.md) | Each server takes the port in its constructor, so a factory cannot drop it | ✅ shipped |
| [84](decisions/084-session-cookie-samesite-and-csrf.md) | The session cookie is `SameSite=Lax` on every server, and the CSRF check is a filter the manual prints | ✅ shipped |
| [85](decisions/085-how-large-upload-servers-take-by-default.md) | The default multipart configuration caps a file and a request at 10MB | ✅ shipped |
| [86](decisions/086-value-one-stage-of-request-hands-next.md) | `req.attributes()`: request attributes as one object, in the shape the session has | ✅ shipped |
| [87](decisions/087-status-status-page-fills.md) | `req.errorStatus()`, so one status page answers every status in one shape | ✅ shipped |
| [88](decisions/088-form-and-throwing-body-in-webtest.md) | `TestForm` for a multipart or repeated-field form, and a `WebTest` body that may throw | ✅ shipped |
| [89](decisions/089-form-that-fails-validation.md) | A refused form answers its page again under 422, with the rule in the service | ✅ shipped |
| [90](decisions/090-jtes-two-modes-named.md) | `JteTemplates.directory(path)` and `JteTemplates.precompiled()`, beside the constructors | ✅ shipped |

Ninety-two of the ninety-three shipped.
The exception, [15b](decisions/015b-websocket-in-core-rejected.md), is a decision rather than a gap.
"WebSocket / SSE" split into 15a–15c because SSE is HTTP and rides through `AppServlet`, while WebSocket is a protocol upgrade that does not.

## Rejected — decisions, with the reason

These are closed: reopening one changes what the framework is.

| Idea | Why not |
|---|---|
| `WebResponse.json(Object)`, `req.bodyAsClass(Foo.class)` | Reflection. The whole point is that the wire format changes only when someone edits it. The reflection-free form is [decision 76](decisions/076-one-json-engine-two-ways-to-state.md)'s `json(deck, DeckJson.CODEC)`, a codec named at the call site. |
| Annotation-driven routing | Reflection, plus scanning. |
| Renaming `Handler` to `Action` | In MVC frameworks an `Action` is a per-request object populated by reflection, returning a *result name* that XML or an annotation resolves to a view. `Handler` is a stateless function returning the response itself. The name also breaks the suffix rule (`…Handler` answers a request, `…Writer` fills a body) and strands `ExceptionHandler`. `Action` stays a naming convention for classes that implement `Handler`. |
| A `Controller` interface with `register(App)` in the example | Reading the routes would mean reading every controller. Things that register themselves are the container this framework exists without. |
| A DI container | Not the web tier, and `FlashcardContext` shows the alternative. |
| `silk-json-processor` claiming `@JsonBound`, or codecs without `@Generated`, so that `-Xlint:all -Werror` passes | A claimed `@JsonBound` keeps a processor that supports `*` from running in a round where it is the only annotation. Claiming would not pass such a build anyway: javac's `processing` lint warns about every declaration annotation no processor claims, JUnit's `@Test` included. `-Xlint:all,-processing` is the answer, and the manual says so. |
| `ServiceLoader`-based server discovery | Classpath-driven binding is the magic this framework exists without. |
| Javalin-style plugin registry | Things that configure themselves are how a container starts. [Decision 27](decisions/027-three-every-deployment-turns-on.md) is the alternative: three named methods, each taking an inert value. |
| Spark's static-import DSL | Process-global mutable state: one app per JVM, no parallel tests. |
| Path-scoped `error(status, handler)`, or `RouteGroup.error(...)` | JSON under `/api` and HTML elsewhere is one visible branch on `req.path()` or `req.acceptedTypes()`; `req.accepts(...)` throws its 406 inside the page ([decision 87](decisions/087-status-status-page-fills.md)). A path on `Guard.Error` would split [decision 6](decisions/006-status-code-error-handlers.md)'s one place that renders a 404, and report a status handler as covering a pattern. |
| `app.ws(path, config)` in core | An upgrade leaves servlet dispatch, so the router, `before`/`after`, `error(status, ...)`, `requestLogger`, `routes()`, and `WebTest` silently stop applying. It would also end the no-lock-in claim of `WebServer`, since `AppServlet` on another container cannot follow. `jakarta.websocket`'s default `Configurator` instantiates endpoints reflectively. It lives in `spider-silk-jetty-websocket` instead ([decision 15c](decisions/015c-websocket-as-spider-silk-jetty-websocket.md)). |
