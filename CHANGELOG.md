# Changelog

This file lists what changed in each release of Spider Silk.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the version numbers follow [Semantic Versioning](https://semver.org/spec/v2.0.0.html).
The release workflow copies a version's section into its GitHub Release, so a section is written before the tag is pushed.
[RELEASING.md](RELEASING.md) has the steps.

## [Unreleased]

This release renames the public names a first-time reader guessed wrong.
Every rename is a compile error whose fix is the new name, and no deprecated alias is left behind.

### Added

- `spider-silk-jackson`: Jackson 3 behind the `JsonWriter` and `JsonReader` that core takes.
  `JacksonCodecs` takes the `ObjectMapper` once, in its constructor, and `writer(type)`, `reader(type)`, and `codec(type)` bind with it, so a handler names a type and never the mapper.
  A writer serializes through a Jackson generator over core's `JsonOutput`, straight into the response buffer, and a reader answers 400 for input Jackson rejects.
- `spider-silk-core`: `AppServlet.NO_MULTIPART_PARAMETER`, the servlet init parameter a server sets when it registers the servlet with no multipart configuration.
  `JettyServer.multipart(null)` sets it, and a parameter read of a multipart request then answers from the query string, as on Tomcat and Undertow.
- `spider-silk-core`: `req.session()` answers a `WebSession`, with `get(key)`, `get(key, type)`, `set(key, value)`, `remove(key)`, and `invalidate()`.
  Asking for it starts no session.
- `silk-json`: `JsonObject.getString(key, default)`, `getLong(key, default)`, `getDouble(key, default)`, `getBoolean(key, default)`, `getObjectOrNull(key)`, and `getArrayOrNull(key)`.
  They follow the absence rule `WebRequest` follows: the plain name requires the value, a default as the last argument makes it optional, and `OrNull` answers null.
- `spider-silk-core`: `app.bodyLimits(BodyLimits)` bounds what `body()` and `bodyJson()` hold (`maxBytes`) and what one `bodyNdjson` line holds (`maxNdjsonLineBytes`), in bytes counted as they arrive, and answers 413 beyond them.
  `BodyLimits.unlimited()` lifts both, and `bodyStream()` and `bodyReader()` are never limited.
- `spider-silk-core`: `Model`, the immutable template model.
  `Model.of(...)` builds one from up to ten key and value pairs, as `Map.of` does, and takes a null value.
  `Map.of("message", req.flashed("message"))` threw `NullPointerException` and answered 500 whenever no flash was waiting.
  `model.with(key, value)` answers a model with one more entry, and `model.asMap()` answers the entries as a read-only map.
- `silk-json`: `JsonReader.object(fromObject)` builds a reader of a JSON object from a function of its `JsonObject`, so a reader calls `asObject()` once rather than once per field.
- `silk-json`: `JsonOutput` and `JsonInput`, the byte-level engine every JSON goes through.
  A `JsonOutput` writes UTF-8 straight into a buffer, in memory or to a stream, through `object()`, `array()`, `end()`, `put`, `name`, `value`, `values`, and `newline()`.
  An in-memory one answers `toBytes()`, or `length()` and `writeTo(stream)` followed by `release()`, which send the document from the buffer with no copy of it.
  A `JsonInput` reads a document's bytes one value at a time, through `object()`, `array()`, `nextKey()`, `nextKeyIs`, `keyHead()`, `nextElement()`, `keyIs`, `key()`, the `read` methods, `readValue()`, `readValueBytes()`, `skipValue()`, and `end()`, and builds no string of the document first.
  `readValueBytes()` answers a copy of the next value's bytes as they stand in the document, its syntax checked as `skipValue()` checks it, for another parser to read or a store to keep as it came.
  `JsonKey.of(name)` encodes a member name once for both.
  `JsonKey.names(constants)` encodes an enum's constant names the same way: `put(key, name)` and `value(name)` write one, and `readOneOf(names)` reads one back as its index with no string made.
- `silk-json`: `JsonWriter.tree(toTree)`, `JsonReader.tree(fromTree)`, `writer.toJson(value)`, `writer.toJsonBytes(value)`, `reader.fromJson(text)`, and `reader.fromJsonBytes(utf8)`.
- `silk-json`: `JsonOutput.value(BigDecimal)` and `value(BigInteger)` write a decimal with every digit, and `JsonInput.readNumber()` answers a number's own text.
- `silk-json`: `JsonInput.readFloat()` reads a number as the nearest `float`, rounded once from its digits, as `Float.parseFloat` reads it.
  A generated codec reads a `float` or a `Float` property through it.
- `silk-json`: `JsonOutput.value(float)` and `put(key, float)` write a `float` as `Float.toString` writes it, so `0.1f` goes out as `0.1` rather than as the `double` it widens to.
  A generated codec writes a `float` or a `Float` property through it.
- `silk-json`: `@JsonBound`, the annotation that has `silk-json-processor` generate a type's `JsonCodec`, and names the type a mixin stands in for.
- `silk-json-processor`: a new module, an annotation processor that generates `<Type>Json.CODEC` for every type annotated `@JsonBound` from its components, fields, and accessors and the `jakarta.json.bind` annotations on them: `@JsonbProperty`, `@JsonbTransient`, `@JsonbNillable`, `@JsonbPropertyOrder`, `@JsonbCreator`, `@JsonbDateFormat`, and `@JsonbTypeAdapter`.
  The generated code calls the type's own accessors and constructor, with no reflection, no registry, and nothing for a native image.
  A component is required unless it is `@Nullable` or an `Optional`, and `-Asilkjson.names=explicit` makes a property without a `@JsonbProperty` name a compile error.
  An enum is written and read through its constants' names encoded once, as a property, in an `Optional`, as a collection element, or as a map value, and a name that is none of them is refused with `JsonException`.
- `silk-json-processor`: `@JsonbNumberFormat` writes and reads a number as a string in a `DecimalFormat` pattern, in `Locale.ROOT` unless the annotation names a locale, and `JsonbDateFormat.TIME_IN_MILLIS` writes and reads a JSON number of milliseconds since the epoch.
- `silk-json-processor`: `@JsonbTypeInfo` and `@JsonbSubtype` bind an interface or a class to its subtypes.
  `<Type>Json.CODEC` writes the key first and finds it wherever it stands in an object on the way in, and a subtype can list subtypes of its own under a key of its own.
  Every generated codec gains `writeMembers(value, out)`, which a parent type's codec calls.
- `silk-json-processor`: a generic type can be bound.
  It has no `CODEC` constant, `<Type>Json.of(...)` takes a codec for each type variable, and a property that names the type arguments has the codec built where it is used.
  A type argument annotated `@Nullable`, as in `Page<@Nullable String>`, reads back the null its codec writes, as a collection's `@Nullable` element does.
- `silk-json-processor`: `@JsonbTypeAdapter` on a type converts the whole value wherever the type is used, and lets an interface or an abstract class be bound.
- `silk-json`: `JsonInput.peekOneOf(key, names)` answers which of the names the next object holds under a key, and leaves the input before the object.
- `silk-json-jsonp`: `JsonpCodecs.generator(out)` is a `JsonGenerator` of the next value in a `JsonOutput`, and `JsonpCodecs.parser(in)` a `JsonParser` of the next value in a `JsonInput`.
- `silk-json-jsonb`: a new module, the part of Jakarta JSON Binding that needs no reflection.
  `SilkJsonb` is a `Jsonb` over codecs the application binds by name, and `JsonbCodecs` runs the `@JsonbTypeSerializer` and `@JsonbTypeDeserializer` a generated codec is annotated with.
  It is not a JSON-B implementation: `JsonbBuilder.create()` does not find it, and it does not pass the JSON-B TCK.
- `silk-json-jsonp`: a new module, Jakarta JSON Processing (JSON-P) 2.1 on silk-json, which passes the JSON-P TCK 2.1.1.
  `SilkJsonProvider` is the `JsonProvider`: its parser reads with a `JsonInput`, its generator and writer write with a `JsonOutput`, and its tree is immutable and built with no reflection.
  JSON Pointer, JSON Patch with `createDiff`, JSON Merge Patch, `JsonGenerator.PRETTY_PRINTING`, and `JsonConfig.KEY_STRATEGY` are implemented.
  A document of at most 1 MiB is parsed whole, and a larger one as it is read, a value at a time, so its bytes are never held at once.
  The module names the provider in its services file, so `jakarta.json.Json` finds it, and `new SilkJsonProvider()` skips that lookup.
  `JsonpCodecs.WRITER`, `OBJECT`, `ARRAY`, `VALUE`, and `object(fromObject)` put the JSON-P tree where a `JsonWriter` or a `JsonReader` goes, and a body they cannot read is a 400.
- `silk-json`: `JsonInput.peek()` answers the kind of the value that comes next, a `JsonInput.Kind`, with nothing read, and `JsonInput.position()` answers where the input stands as an index into the document's bytes.
- `spider-silk-gradle-plugin`: `spiderSilk { json() }` puts the processor on the `annotationProcessor` path and `jakarta.json.bind-api` on the compile classpath.
- `spider-silk-maven-parent`: the processor is on the compiler's processor path for every child.
- `benchmark`: a `json-post` case, in which each request sends the 100 records of `json-list` as a body, and `json-bench`, a JMH microbenchmark of the serializer and the parser alone against Jackson and fastjson2.
- `spider-silk-opentelemetry-agent`: an extension of the OpenTelemetry Java agent that reports the route a request matched as the server span's `http.route`.
  A span is named `GET /decks/{deckId}` where the agent named every request `GET /*`.
- `spider-silk-test`: `TestClient.putJson(path, json)` and `patchJson(path, json)` send JSON as `postJson` does, and all three take a `String` or a `JsonValue`.
- `spider-silk-core`: `App.DEFAULT_PORT`, the port `app.start()` binds, whichever server the factory builds.
- `spider-silk-core`: `req.attributes()` answers a `RequestAttributes`, with `get(key)`, `get(key, type)`, `set(key, value)`, and `remove(key)`, the shape `req.session()` has.
  A before-filter stores what it resolved for the handler there, such as the caller behind a token, and every later stage of the request reads it without `raw().setAttribute(...)`.
  The values are the servlet request's attributes, and a key that starts with `net.benelog.spidersilk.` is the framework's own and refused.
- `spider-silk-test`: `TestRequest.attribute(key, value)` puts a request attribute in place before the handler runs, as `session(key, value)` does for a session attribute.
- `spider-silk-core`: `req.errorStatus()`, beside `errorMessage()`, is the status a status page is filling, and null outside one.
  One handler registered as the status page of every error status answers each in one shape, which is how the manual now gives a JSON API one JSON error body.
- `spider-silk-test`: `TestForm`, a form body built with the `formParam(name, value)` and `file(...)` calls `TestRequest` takes, and `TestClient.postForm(path, form)`, `putForm(path, form)`, and `patchForm(path, form)` to send one.
  A name called twice is sent twice, so a checkbox group reaches `req.params(name)` and several files reach `req.files(name)`.
  A form with no file goes URL-encoded, and a form with a file goes as `multipart/form-data`, so a test no longer writes a boundary by hand.
- `spider-silk-core`: `JteTemplates.directory(path)` and `JteTemplates.precompiled()` name jte's development and production modes, as `StaticFiles.classpath(root)` and `StaticFiles.directory(path)` name where files come from.
  `directory(path)` renders the templates in a source directory and recompiles one whose file changed, and `precompiled()` renders the classes jte's `generate()` wrote into its default package, `gg.jte.generated.precompiled`.
  An application picked a mode with `new JteTemplates(new DirectoryCodeResolver(path))` or `new JteTemplates(TemplateEngine.createPrecompiled(ContentType.Html))`, importing three jte types and restating the `ContentType.Html` that `JteTemplates` fixes everywhere else.
  The constructors stay, and `new JteTemplates(engine)` remains the way in for an engine the application built itself.
- `example-flashcard`: the new-deck form answers the home page again under 422 with its message and the name as typed when `DeckService` refuses a blank name or one longer than the column holds, and a success still redirects.
  The JSON API and the rename form are held to the same rule and answer 422 with the message as text.
  The manual's new Form Validation chapter shows the pattern.
- The manual: a section on cross-site request forgery on the Sessions and Flash page, and a section that gives a JSON API one error shape on the Filters and Errors page.

### Changed

- Spider Silk requires Java 25, where it required Java 21.
  Every module is compiled for 25, and the Jib base image of `spider-silk-gradle-plugin` and `spider-silk-maven-parent` is `eclipse-temurin:25-jre`.
  An application compiles with `release = 25` or later.
- `spider-silk-gradle-plugin` and `spider-silk-maven-parent` no longer pass `--no-fallback` to `native-image`, which GraalVM 25 deprecates as having no effect, since it builds no fallback image.
- `silk-json`: the JSON API is a module of its own, which needs nothing but the JDK at run time, in the package `net.benelog.silkjson`, where it was `net.benelog.spidersilk.json` in `spider-silk-core`.
  Core depends on it, so an application has it as before, and an import of `net.benelog.spidersilk.json.Json` becomes `net.benelog.silkjson.Json`.
  An application that is not a Spider Silk one takes `net.benelog.silkjson:silk-json` alone.
- `spider-silk-core`: `JsonSink` and `JsonStreamWriter` are in `net.benelog.spidersilk`, beside `StreamWriter`, since a streamed answer is the framework's.
- `silk-json`: `JsonWriter<T>` is `(value, out) -> ...`, writing straight into a `JsonOutput`, where it used to return a `JsonValue` tree.
  A writer that builds a tree is `JsonWriter.tree(value -> Json.object()...)`, and `out.object().put(...).end()` is the tree-free form of the same mapping.
- `silk-json`: `JsonReader<T>` reads from a `JsonInput`, where it used to take a `JsonValue`.
  `JsonReader.object(fromObject)` reads as before, a lambda over the whole value is `JsonReader.tree(json -> ...)`, and `JsonReader.list` reads the elements one at a time.
- `spider-silk-core`: `JsonSink.write(value, writer)` is a method of the sink rather than a default, and `jsonArray` and `ndjson` write every value into one buffer that goes to the container as it fills, with no byte array per value.
- `spider-silk-core`: `bodyJson()` and `bodyJson(reader)` parse the body's bytes as they arrived, with no string of the body made first, unless the request declared a charset other than UTF-8.
  A malformed UTF-8 sequence inside a string is a 400, where it used to read as U+FFFD.
  `body()` keeps the bytes and decodes them on the first call.
- `silk-json`: `Json.parse` reports a failure's position as `Near character N` counted over the document's characters, from bytes as from text.
- `silk-json`: `JsonException` has a public constructor, so a reader of your own and a generated codec throw it directly.
- `spider-silk-core`: a `Text` or `Bytes` body answers with `Content-Length` on every method, where a body past the container's buffer used to go out chunked.
- `spider-silk-core`: `WebResponse.removeCookie(name)` is `WebResponse.expireCookie(name)`.
  It adds a `Set-Cookie` with `Max-Age=0` that tells the browser to delete the cookie, and does not take back a cookie this response set.
- `spider-silk-core`: `new StaticFiles(classpathRoot)` is `StaticFiles.classpath(classpathRoot)`, beside `StaticFiles.directory(path)`.
- `spider-silk-core`: `SseStream.send(event, data)` is `event(name).send(data)`.
  The name labels the next event only, as `id(...)` does, and two `String` arguments no longer compile in the wrong order.
- `spider-silk-core`: `UploadedFile.asText()` is `UploadedFile.text()`.
- `spider-silk-core`: `WebResponse` is annotated `@CheckReturnValue`, so Error Prone and IntelliJ flag a builder call whose new response is dropped, such as `res.header(...)` in a filter that then returns `res`.
  Core declares `error_prone_annotations` as `compileOnlyApi`: a Gradle build sees it at compile time only, and a Maven build gets it at compile scope.
- `spider-silk-core`: `StaticFiles.hostedPath(...)` throws `IllegalArgumentException` for a `*`.
  It takes a prefix, and `hostedPath("/assets/*")` used to answer every file under it with 404.
- `spider-silk-core`: `WebResponse.json(String)` is `WebResponse.rawJson(String)`.
- `spider-silk-core`: `WebResponse.json(value, writer)` and `json(JsonValue)` answer with a `WebResponse.Json` body, which holds the value and its writer, where they answered with `Text`.
  The servlet writes the document into the thread's buffer once every filter has answered, while exception handling still applies, and sends that buffer with no copy of it.
  A test that cast a JSON body to `Text` reads it with `((WebResponse.Json<?>) response.body()).toJson()`, and a `switch` over `Body` gains a `Json` case.
- `spider-silk-core`: `WebResponse.template(name, Map)` is `WebResponse.template(name, Model)`, and `WebResponse.Template` is `Template(String name, Model model)`.
  A model built with `Map.of` becomes `Model.of` with the same arguments, and a `HashMap` filled with `put` becomes a `Model` grown with `with`.
- `spider-silk-core`: `TemplateRenderer.render(template, model, out)` takes a `Model` instead of a `Map`.
  A renderer of your own hands `model.asMap()` to an engine that takes a map.
  `json` now takes only a `JsonValue` or a value with its `JsonWriter`, so a Java string can no longer be sent as a JSON document by mistake.
- `spider-silk-core`: `app.error(status, handler)` is `app.statusPage(status, handler)`.
- `spider-silk-core`: `app.guards()` is `app.hooks()`, and the sealed `Guard` is `Hook`.
  `Guard.Error` is `Hook.StatusPage`, and `Guard.ResponseFilter` is `Hook.EveryResponse`.
- `spider-silk-core`: `RequestCompletion.failure()` and `failed()` are `writeFailure()` and `writeFailed()`, and `exception()` is `thrown()`.
- `silk-json`: `Json.JsonValue`, `Json.JsonObject`, `Json.JsonArray`, `Json.JsonPrimitive`, and `Json.JsonException` are top-level types in `net.benelog.silkjson`.
  `Json.obj()` and `Json.arr()` are `Json.object()` and `Json.array()`.
- `spider-silk-core`: `RequestCompletion.thrown()` and `writeFailure()` are a `Throwable`, since an `Error` is reported through them too.
- `spider-silk-core`: the `WebResponse.Stream` body is `WebResponse.Streamed`.
- `spider-silk-core`: `app.server()`, the running server, is `app.runningServer()`.
- `spider-silk-core`: a path pattern containing whitespace is rejected at registration with an `IllegalArgumentException`.
  A description passed where the path goes used to register a route nothing could reach.
- `spider-silk-core`: `pathParam` read before routing, in a `beforeRequest` filter, says that no route has matched yet, and an undeclared variable names the route's pattern.
- `spider-silk-test`: `TestRequest.sessionAttr(key, value)` is `TestRequest.session(key, value)`.
- `spider-silk-core`: `body()`, `bodyJson()`, and each `bodyNdjson` line default to a 1MB limit, so a larger body answers 413 until `app.bodyLimits(...)` raises the limit.
  `body()` reads the request through `getInputStream()` rather than `getReader()`, so `raw().getReader()` after it throws `IllegalStateException`.
- `spider-silk-core`: a path pattern that binds one variable name twice, such as `/tenants/{id}/items/{id}` or `/files/{id}/{id*}`, is rejected at registration with an `IllegalArgumentException`.
  The later value used to overwrite the earlier one; the check covers routes, route-group prefixes, filter paths, and `Cors.forPath`.
- `silk-json`: `Json.parse`, and so `bodyJson`, accepts only RFC 8259 syntax.
  The numbers `01`, `+1`, `.5`, and `1.`, raw control characters inside strings, whitespace other than space, tab, LF, and CR, and non-ASCII hex digits in `\u` escapes are a `JsonException`, which `bodyJson` answers with 400.
- `silk-json`: `Json.parse` reads an integer outside the range of a long as a number, which `asDouble` answers and `asLong` rejects.
  It used to be a `JsonException` reporting "Number out of range".
- `spider-silk-core`: `attachment(name)` writes a name outside printable ASCII, or one holding a quote or a backslash, as RFC 6266's `filename*` beside an escaped ASCII fallback.
  A control character in the name throws `IllegalArgumentException`.
- `spider-silk-core`: `SseStream.id(...)` and `event(...)` throw `IllegalArgumentException` for a line break in the id or the event name, and `id(...)` for a NUL, before anything is written.
- `spider-silk-core`: with named origins, `Cors` adds `Vary: Origin` to every answer on a covered path, whether the request carried an allowed `Origin`, another one, or none.
- `spider-silk-undertow`: `UndertowServer` installs a servlet exception handler that closes the connection when a failure arrives after the response has started.
  Replacing it through `customizeDeployment(...)` gives up that behavior.
- `silk-json`: `JsonObject`, `JsonArray`, and `JsonPrimitive` are equal when they hold the same JSON, an object's members in any order and a number however it is written (`1`, `1.0`, and `1e0` are one number), with a `hashCode` to match, and `toString()` answers `toJson()`.
  All three compared and printed by identity.
- `silk-json`: a `JsonOutput` holds one top-level value, and a second one throws `IllegalStateException` unless `newline()` separates them as NDJSON, where `value(12).value(34)` wrote `1234`.
  `toBytes()`, `length()`, and `writeTo(stream)` throw for an output with nothing written, so a `JsonWriter` that writes nothing answers 500 rather than an empty `application/json` body.
- `spider-silk-undertow`: a read waits at most 30 seconds for the client, and a write at most 30 seconds for the client to take it, as on Jetty; `customizeBuilder(...)` can change both.
  Undertow had no timeout, so a client that stalled mid-body or stopped reading held a worker thread for good.
- `silk-json-processor`: the generated parameters and locals start with `$`, so a codec in a package whose first segment is `in`, `out`, `value`, `key`, `result`, `values`, `element`, or `entry` compiles.
- `spider-silk-core`: a path pattern segment is a literal, a whole `{name}`, a final `*`, or a final `{name*}`, and anything else is rejected at registration with an `IllegalArgumentException` that names the pattern.
  `/admin/**`, `/admin*`, and `/admin/*.json` used to register as literals no request spells, so a filter written that way guarded nothing, and `/y/{id` answered 404 for `/y/3`.
  The message for `**` points to `/admin/*`, which covers the prefix and everything under it.
  The check covers routes, route-group prefixes, filter paths, and `Cors.forPath`.
- `spider-silk-core`: a route whose every request an earlier route of the same method already matches throws `IllegalStateException` at registration, naming both routes.
  `/items/new` after `/items/{id}` used to register and never run, and `/files/{path*}` after `/files` and `/files/{name}/*` is refused the same way.
  Registration order still breaks ties, so `/study/today` before `/study/{mode}` registers and wins.
  An explicit `head` route is compared with earlier `head` routes only, since it answers HEAD before any GET route.
- `spider-silk-core`: `StaticFiles.hostedPath(...)` throws `IllegalArgumentException` for a brace, as it does for a `*`.
- `spider-silk-openapi`: a route path the router refuses, such as `/files/*.txt` or `/files/{name}.json` in a hand-built `Route` list, throws `IllegalArgumentException`, where the export wrote it as a literal and percent-encoded its braces.
- `spider-silk-core`, `spider-silk-tomcat`, `spider-silk-undertow`: `JettyServer`, `TomcatServer`, and `UndertowServer` take the port in their constructor, `new JettyServer(app, port)`, so a server factory cannot leave out the port `app.start(port)` was given.
  A factory that tuned the server and left out `.port(port)` compiled, and the server bound 8080 whatever `start(port)` asked for, so two such applications tested with `start(0)` collided.
  The constructor has the `WebServerFactory` signature, so `app.server(TomcatServer::new)` is a whole factory, a tuned one is `(a, port) -> new JettyServer(a, port).sessions(false)`, and the default factory is `JettyServer::new`.
- `spider-silk-core`, `spider-silk-tomcat`, `spider-silk-undertow`: the session cookie is `SameSite=Lax` on Jetty, Tomcat, and Undertow, the attribute `cookie(name, value)` sets, so a browser leaves it off a POST that a page on another site sends.
  Each container sent it with no `SameSite`, and each server's own customizer states another value, `Strict` or `None`, as the Sessions and Flash page shows.
- `spider-silk-core`, `spider-silk-tomcat`, `spider-silk-undertow`: the default multipart configuration caps a file and a whole request at 10MB on every server, so a larger upload answers 413 through `file`, `fileOrNull`, `files`, `param`, `params`, and `formParam` until `multipart(new MultipartConfigElement(...))` raises the cap.
  The default had no cap, and the container wrote an upload of any size to the temp directory before the handler ran.
- `spider-silk-test`: `WebTest.test(app, body)` takes a `WebTest.Body`, whose `run(client)` declares `throws Exception`, in place of a `Consumer<TestClient>`.
  A body calls what throws a checked exception without wrapping it, and `test` stops the app and rethrows the exception unchanged while declaring none itself.
  Every lambda and method reference compiles as before.
  A `Consumer<TestClient>` variable no longer does, and a test compiled against the old signature is recompiled.
- `spider-silk-core`: a template that `JteTemplates.precompiled()` finds no class for fails with a `TemplateNotFoundException` naming the missing class and the build step that writes it (`spiderSilk { jte() }`, or the jte-maven-plugin under `spider-silk-maven-parent`), rather than jte's bare "Failed to load deck.jte".
- The Quick Start in `README.adoc` and on the Installation page adds `logback-classic`, the logging backend the slf4j calls of embedded Jetty need.
  Without one, slf4j discards every line, the `Error while handling request` behind a 500 included.

### Removed

- `spider-silk-core`: `WebRequest.sessionAttr`, `setSessionAttr`, `removeSessionAttr`, and `invalidateSession`, replaced by `req.session()`.
- `silk-json`: `JsonObject.optString`, `optLong`, `optDouble`, `optBoolean`, `optObject`, and `optArray`, replaced by the getters above.
- `spider-silk-core`, `spider-silk-tomcat`, `spider-silk-undertow`: the one-argument constructors `JettyServer(App)`, `TomcatServer(App)`, and `UndertowServer(App)`, and their `port(int)` setters, replaced by the `(App, int)` constructors.
- `spider-silk-core`, `spider-silk-tomcat`, `spider-silk-undertow`: `JettyServer.DEFAULT_PORT`, `TomcatServer.DEFAULT_PORT`, and `UndertowServer.DEFAULT_PORT`, replaced by `App.DEFAULT_PORT`.

### Fixed

- `spider-silk-core`: a form whose `Content-Type` names a charset the JVM cannot decode, the empty `charset=` included, answers 415 from `param`, `params`, `formParam`, `file`, `fileOrNull`, and `files`, as `body()` does, on every server.
  Jetty answered 500 from each of them and from `contentType()`, which now answers the header as sent, and Undertow answered its own error page for `charset=`.
- `spider-silk-core`: a form body is read on POST, PUT, and PATCH on every server, where Tomcat read it on POST alone and Jetty on POST and PUT.
  On any other method, and on a request with no form body, `param` and `params` answer from the query string alone, so Tomcat no longer answers `?=a` with a 400 blaming a form body.
- `spider-silk-core`: a request path with an empty, `.`, or `..` segment, literal or percent-encoded, answers the app's 400 on every server before routing, and `statusPage(HttpStatus.BAD_REQUEST, ...)` renders it.
  Undertow bound `/a//b` to an empty variable and `/files/../secret` to a tail of `../secret`, and Jetty answered `/a//b` and `%2e%2e` with its own 400 page, which the status page never saw.
- `spider-silk-tomcat`: a request that arrives during the drain answers 503 with `Connection: close`, as on Undertow, where a request on a keep-alive connection was dropped with no response.
  The drain counts requests in a valve rather than pausing the connector and waiting out the thread pool, so `stopTimeout(...)` also applies on an executor passed to `executor(...)`, the virtual-thread one included, where the drain did nothing.
- `spider-silk-core`: an encoded percent in a path, `/one/100%25`, decodes to `100%` on Jetty, as on Tomcat and Undertow, where Jetty refused it with its own 400.
- `spider-silk-core`: `host()` keeps the brackets of an IPv6 literal on Undertow, `[::1]:9` rather than `::1:9`.
- `spider-silk-core`: a multipart part with no name is skipped by `file`, `fileOrNull`, and `files`, where Undertow answered 500.
- `spider-silk-core`: `accepts` and `acceptedTypes` split the `Accept` header only outside quoted parameter values.
- `spider-silk-core`: under `Cors.anyOrigin()`, every response on a covered path carries `Access-Control-Allow-Origin: *`, with or without an `Origin`, so a shared cache cannot serve an answer without it to a cross-origin caller.
- `spider-silk-core`: under `app.gzip()`, a `flush()` inside a streamed body delivers what was written, where only the gzip header reached the client until the writer returned.
- `spider-silk-core`: a request logger that throws an `Error` leaves the response alone, where the container replaced it with its own 500.
- `spider-silk-core`: `text(null)`, `html(null)`, `rawJson(null)`, and `bytes(type, null)` throw `NullPointerException` at the call, inside the handler, where `exception(...)` sees it.
- `spider-silk-core`: a parsed JSON number is written back as the digits it was parsed from, so `WebResponse.json(req.bodyJson())` sends the numbers it received.
  `9007199254740993.0` went out as `9.007199254740992E15`, and `1e3` as `1000.0`.
- `spider-silk-core`: a JSON type mismatch names the kind it found, such as `Not a JSON object: an array`, where the message, and the 400 `bodyJson(reader)` answered with it, quoted the whole value.
- `spider-silk-core`: `bodyNdjson` skips only lines of JSON's own whitespace, and a line of a form feed or an em space answers 400 naming it.
- `spider-silk-core`: `JettyServer.contextPath("app")`, like `TomcatServer` and `UndertowServer`, mounts the app at `/app`, where Jetty answered 404 to everything.
- `spider-silk-core`, `spider-silk-undertow`: the session cookie is `HttpOnly` on Jetty and Undertow, as on Tomcat.
- `spider-silk-undertow`: a cookie carries its `SameSite` attribute, `SameSite=Lax` from `cookie(name, value)` among them, where Undertow dropped it.
- `spider-silk-undertow`: `OPTIONS *` answers 404, as on Jetty, where Undertow answered a bare 500 and logged a stack trace, and a path escape that is not UTF-8 answers 400, where it reached `pathParam` as U+FFFD.
- `spider-silk-test`: `WebTest.test` returns when the body leaves a streamed response open, where closing the client waited for it for good.
- `spider-silk-test`: `TestRequest` parses a form body given as `body(...)` under a form `Content-Type`, and reads form fields on POST, PUT, and PATCH only, as the servers do.
- `spider-silk-core`: a query string whose escapes are not UTF-8, such as `?a=%FF`, answers 400 from `queryParam`, `param`, and `formParam` on every server.
  `queryParam` answered U+FFFD, and `param` a 400 blaming a form body on Jetty and Tomcat and U+FFFD on Undertow.
- `spider-silk-core`: `paramLong` and `pathParamLong` take an optional sign and ASCII digits only, where full-width and other digits read as numbers.
- `spider-silk-core`: `file(name)` and `fileOrNull(name)` find the first file past an empty file input of the same name, as `files(name)` does.
- `spider-silk-core`: a status page that throws is reported as `completion.thrown()`, where its 500 reported nothing thrown.
- `spider-silk-core`: under `app.gzip()`, a 304 carries the `Vary` and the weak `ETag` the compressed 200 carried.
- `spider-silk-core`: `JsonReader.list` holds the nulls its element reader answers, where `List.copyOf` threw and answered 500; `JsonReader` takes a nullable type argument.
- `spider-silk-tomcat`: a multipart form may carry 1000 parts and 8KB of headers per part, as on Jetty, where Tomcat's own 50 parts and 512 bytes answered 413.
- `spider-silk-undertow`: a path with an encoded slash answers 400, as on Jetty and Tomcat, where `%2F` reached a path variable undecoded.
- `spider-silk-undertow`: a multipart form over Undertow's 1000 parts answers 400 instead of 500.
- `spider-silk-test`: `TestRequest` reports the charset its `Content-Type` declares, so a body in an unknown charset answers 415 as on a server, and parses a `Cookie` header into cookies.
- `spider-silk-core`: `redirect(location)` percent-encodes as UTF-8 each character a header cannot carry, anything outside ASCII, a space, or a control character.
  Jetty replaced such a character with a space, Undertow kept its low byte, and Tomcat sent the 302 with no `Location`.
- `spider-silk-core`: `cookie(...)` throws `IllegalArgumentException` for a value RFC 6265 does not allow, inside the handler.
  The container refused it only while writing, a bare 500 that no exception handler saw.
- `spider-silk-core`: the 500 that replaces a response which failed while written carries the CORS and security headers, so a browser no longer reports a CORS failure in its place.
- `spider-silk-core`: `Accept`, `Accept-Encoding`, and `Access-Control-Request-Headers` sent on several lines are read as the lines joined, as RFC 9110 reads a list field, where only the first line was read.
- `spider-silk-core`: after `bodyNdjson` or `bodyReader()`, any other reader of the body throws `IllegalStateException`, as the `bodyStream()` javadoc said.
  `bodyStream()` after `bodyNdjson` answered the rest of the body without the part the NDJSON reader had buffered.
- `spider-silk-core`: under `app.gzip()`, a HEAD for a streamed body, such as a static file, runs no writer and carries no `Content-Length`, where it opened and compressed the whole file.
- `spider-silk-core`: a stamped static file in a directory root rewritten while served, at the same length with the stamp kept, gets a new `ETag`, where it kept the old one and answered the old one with 304.
- `spider-silk-core`: `Json` writes a lone surrogate as an escape, where it reached the client as `?`.
- `spider-silk-undertow`: a failed `start()` undeploys the app, so the `App` accepts registrations again, and `contextPath("")` is the root, as on Jetty and Tomcat.
- `spider-silk-freemarker`: `?url` works, with UTF-8 as the charset, where it threw for every template.
- `spider-silk-openapi`: two routes that OpenAPI would read as one path throw `IllegalArgumentException`, where one operation was silently dropped or the document named one path twice.
- `spider-silk-core`: `JsonValue.asLong()` and `getLong` refuse a decimal with more than 19 significant digits from its digit count.
  A million-digit fraction, which fits in a 1MB body, used to hold the request thread for about 17 seconds before its 400.
- `spider-silk-core`: an `Error` such as `AssertionError` or `StackOverflowError`, thrown by a handler, a filter, an exception handler, a status page, or a response writer, answers the framework's 500 with the usual headers and reaches the request logger.
  The container used to answer it with its own page, without the security or CORS headers, and the logger heard of nothing, or of a 200 that succeeded.
- `spider-silk-core`: `app.stop()` and the JVM shutdown hook close an SSE stream whose client stopped reading without waiting for its blocked write.
  That write held the stop until the connector's idle timeout, about 30 seconds on Jetty and 60 on Tomcat, and it now ends with the stop timeout.
- `spider-silk-core`: `body()`, `bodyJson()`, and `bodyNdjson(...)` answer a body that ends before its `Content-Length` with 400 instead of 500, and refuse it again on a later read.
- `spider-silk-tomcat`: `stop()` no longer shuts down an executor passed to `executor(...)`, which refused every request after a restart.
  It waits within the stop timeout for the requests running on it, and leaves it running.
- `spider-silk-tomcat`: the stop no longer adds Tomcat's two-second `unloadDelay` after the drain has already waited the stop timeout.
- `spider-silk-core`: a multipart upload the container refuses answers 413 for a size limit and 400 for a body that will not parse, through `file`, `fileOrNull`, and `files`.
  Jetty used to answer an oversized part as a missing file, null, or an empty list, and Tomcat as a 500.
- `spider-silk-core`: `param`, `params`, and `formParam` answer a form body the container cannot parse with 400, and a multipart one as `file` does, instead of a 500.
- `spider-silk-core`: `body()`, `bodyJson()`, `bodyReader()`, and `bodyNdjson(...)` answer a charset the JVM cannot decode with 415, before a byte is read, instead of a 500.
- `spider-silk-core`: `JsonArray.get(index)` throws `JsonException` for an index outside the array, so a reader given a short array answers 400 instead of 500.
- `spider-silk-core`: a static file whose modification time is a reproducible build's stamp, one before 2000 such as the 1970-01-01T00:00:01Z Jib writes, is tagged by a CRC-32 of its content and carries no `Last-Modified`.
  A same-length edit used to keep its `ETag` across releases, and browsers kept the old file on a 304.
- `spider-silk-core`: a JVM shutdown closes open SSE streams through a hook of the application's own, so Ctrl-C and SIGTERM no longer wait out the stop timeout for them.
- `spider-silk-tomcat`: `stopTimeout` drains requests in flight on Tomcat's own thread pool, which the drain used to skip, dropping a request after Tomcat's two-second `unloadDelay`.
- `spider-silk-openapi`: a path key gets a leading slash and loses a trailing one, the way the router reads the pattern, so `get("decks")` beside `post("/decks/")` is the one item `/decks`.
- `spider-silk-core`: `JsonValue.asLong()` and `getLong` convert a decimal or exponent number from its digits rather than the nearest double.
  `9007199254740993.0` reads exactly, and `1.0000000000000001` is rejected as a fraction.
- `spider-silk-core`: a gzip-compressed stream whose writer fails before writing anything answers 500, not a 200 with an empty gzip body.
- `spider-silk-core`: a response body that fails after the response is committed aborts the transfer on Jetty, Tomcat, and Undertow, so the client sees an incomplete response instead of a truncated one that looks complete.
  `RequestCompletion.writeFailure()` still reports the original failure, and the logged status stays 200.
- `spider-silk-core`: a static file served off the classpath is opened only when its body is written, so a response filter that replaces the response or throws no longer leaves the file open.
  A file served out of a jar no longer holds a descriptor on the jar per request, and a directory entry inside a jar answers 404.
- `spider-silk-core`: `JettyServer` expires a session after thirty minutes with no request, as Tomcat and Undertow do.
  Jetty's default was never, and its session cache does not evict, so every session stayed on the heap until the JVM exited.
- `spider-silk-core`: a flash message reaches exactly one request when several requests on one session arrive at once, on every server.
  The promotion locked the `HttpSession` object, and Undertow answers a new one on every request; each entry is now taken out with its own `remove`, and the write side locks by session id.
- `spider-silk-core`: static files and `WebResponse.file` answer `.mjs`, `.wasm`, `.woff`, `.htm`, `.xml`, `.webp`, `.avif`, `.pdf`, `.webmanifest`, and `.map` with their own content types rather than `application/octet-stream`.
- `spider-silk-core`: a redirect to a supplementary character whose low 16 bits fall in the surrogate range, such as U+1D800, percent-encodes the character rather than U+FFFD.
- `spider-silk-core`: a character outside the BMP sent unescaped in the query string reads as itself rather than as `??`.
- `spider-silk-core`: a static file whose name holds two dots, such as `a..b.txt`, is served; only a `..` segment is refused.
- `spider-silk-core`: the path patterns `{}` and `{*}` throw `IllegalArgumentException` at registration, where they became single-segment variables named `""` and `*`.
- `spider-silk-core`: the `jte-classes` directory each `JteTemplates` compiles into is deleted when the JVM exits.
- `spider-silk-core`: `JettyServer.stop()` returns when a request outlasts the stop timeout, as Tomcat and Undertow do, and logs a warning rather than throwing `IllegalStateException`.
- `spider-silk-core`: a graceful stop on Jetty gives a slow upload or download in flight the stop timeout to finish; only idle connections are closed at once.
- `spider-silk-core`: a Jetty start that fails part-way stops the thread pool passed to `threadPool(...)` without destroying it, so the same pool can start the server again.
- `spider-silk-undertow`: a request body over 2MB reaches the app, as on Jetty and Tomcat, limited by `bodyLimits(...)` and the multipart configuration.
  Undertow refused it with a bare 413 before the app ran; a form body is still held to 2MB, Tomcat's `maxPostSize`.
- `spider-silk-undertow`: `stop()` ends within its `stopTimeout` when a handler is blocked on something other than I/O, as on Jetty and Tomcat.
  Undertow waited for the handler to finish, and an interrupted stop skipped undeploying the servlet.
- `spider-silk-undertow`: a start that fails after the servlet was initialized opens the App's registration again, as on Jetty and Tomcat.
- `spider-silk-undertow`: the session cookie is `Secure` when the request is secure, and a session is found by its cookie only, as on Jetty.
  Undertow left `Secure` off over HTTPS and accepted a `;jsessionid=` in the URL.
- `spider-silk-undertow`: an encoded NUL (`%00`) or backslash (`%5C`) in the path answers 400, as on Jetty and Tomcat.
  Undertow decoded `%00` into the path variable and left `%5C` undecoded, so `a%5Cb` and `a%255Cb` read as one value.
- `spider-silk-tomcat`: `start()` fails, and registration stays open, when the context does not start, as on Jetty.
  A filter, listener, or initializer that threw left the context FAILED while Tomcat started anyway and answered 404 to every request.
- `spider-silk-tomcat`: the session id is taken from the cookie alone, as on Jetty, where a `;jsessionid=` in the URL was also taken.
- `silk-json`: `JsonOutput.value(double)`, `value(float)`, and `put(String, double|float)` refuse NaN and an infinity before the comma or the key goes out, so an output that carries on after the exception is still JSON.
- `silk-json`: `release()` does nothing on an output writing to a stream, whose buffer is its own, where the next `flush()` threw `IndexOutOfBoundsException`.
- `silk-json`: a long integer or an out-of-range number that `JsonInput` refuses is quoted by its first 32 characters, as a fraction already was, where a 100,000-digit integer put every digit in the message and in core's 400 body.
- `silk-json`: `JsonInput.of(String)`, and so `Json.parse(String)` and `reader.fromJson(text)`, refuse a surrogate without its pair with `JsonException`, as byte input refuses malformed UTF-8, where it read as `?`.
- `silk-json`: a `JsonKey` whose name holds a lone surrogate matches only the key written with its escape, where it also matched the key `a?`.
- `silk-json-processor`: a collection nested in a collection or a map, such as `List<List<Integer>>` or `Map<String, List<String>>`, generates a codec that compiles.
- `silk-json-processor`: a class binds the public getters, setters, and fields it inherits, the superclass's properties first, where they were silently left out.
- `silk-json-processor`: `@JsonbVisibility` on a type or a package is a compile error, where it was ignored.
  A package's `@JsonbDateFormat` and `@JsonbNillable` apply to its types.
- `silk-json-processor`: a `@JsonbCreator` parameter is matched to its property by its `@JsonbProperty` name, and by its Java name only without one.
- `silk-json-processor`: `@Nullable` on a record component or a creator parameter makes the member optional when the accessor carries none.
- `silk-json-processor`: `@JsonbDateFormat` on an `Instant` generates a codec that compiles, and writes the instant in UTC.
- `silk-json-processor`: `@JsonbDateFormat` applies to collection elements, map values, and an `Optional`'s value, and `OptionalInt`, `OptionalLong`, and `OptionalDouble` are accepted as elements and values.
- `silk-json-processor`: a mixin on a record names the components as written, so `isAdmin()` and `getaway()` are no longer read as `admin` and `away`, and a `Boolean isActive()` is a getter.
- `silk-json-processor`: a non-static inner class, a private nested type, a private constructor or `@JsonbCreator`, and a getter and setter of different types are a compile error on the type, where the generated code failed to compile.
- `silk-json-processor`: a wildcard, a raw type, or a type variable is a compile error instead of a processor crash, and a type not yet resolved defers the codec to a later round.
- `silk-json-processor`: two types whose codecs would share a name, such as `Outer.Inner` and `OuterInner`, are a compile error naming both.
- `spider-silk-jackson`: with `WRITE_BIGDECIMAL_AS_PLAIN` on, a `BigDecimal` whose scale lies outside ±9999 is refused with `StreamWriteException`, as Jackson's own generator refuses it, so `1e999999999` no longer builds a gigabyte of zeros.
  A small decimal such as `0.0000001` goes out in plain form, where it went out as `1E-7`.
- `spider-silk-jackson`: NaN and infinity go out as the strings `"NaN"`, `"Infinity"`, and `"-Infinity"`, as Jackson writes them under its default `WRITE_NAN_AS_STRINGS`, where they threw.
- `spider-silk-jackson`: the mapper's `JsonWriteFeature`s reach the generator, so `WRITE_NUMBERS_AS_STRINGS` writes every number as a string, as Jackson does.
  `new JacksonCodecs(mapper)` refuses a mapper with `ESCAPE_NON_ASCII` on with `IllegalArgumentException`, where the feature was silently ignored, since the output writes every string as UTF-8.
- `spider-silk-jackson`: binary written with the MIME or PEM base64 variant breaks its lines with a line feed inside the string, as Jackson writes it, where a literal backslash and `n` broke decoding.
- `spider-silk-jackson`: a creator that throws `NullPointerException`, such as a record's `requireNonNull` meeting a property the body left out, answers 400 instead of 500.
- `spider-silk-jetty-websocket`: depends on Jetty 12.1.13, the release core uses, where it pinned 12.1.14 and mixed two Jetty releases on one classpath.
- `spider-silk-jetty-websocket`: `WebSocketHandler` callbacks are never called concurrently for one connection, as documented; the `onError` and `onClose` an idle timeout raises on another Jetty thread wait for a running `onText` or `onBinary` to return.
- `spider-silk-openapi`: a `*` inside a segment, such as `/files/*.txt`, is exported as the literal the router matches, where it was refused as a wildcard, and braces inside a literal segment are percent-encoded, so `/files/{name}.json` no longer exports an undeclared parameter.
- `spider-silk-opentelemetry-agent`: `http.route` includes the servlet context path, `/shop/decks/{deckId}` under `/shop`, as the semantic conventions require.
- `spider-silk-test`: a form body whose escape will not decode in its charset, such as `%FF` under UTF-8, answers 400 from `TestRequest`, as Jetty does, where it decoded to U+FFFD.
- `spider-silk-core`: an `HttpException` thrown by an exception handler answers with its status and goes to `statusPage(status, ...)`, as one thrown by a handler or a filter does, where it answered 500.
- `spider-silk-core`: a `null` handler passed to `get`, `post`, `put`, `patch`, `delete`, `head`, or `options`, on `App` or `RouteGroup`, throws `NullPointerException` at registration, where the route registered and its requests answered 500.

## [1.1.0] - 2026-09-17

### Added

- `spider-silk-core`: `WebRequest.route()` reports the route that answered the request, as `app.routes()` lists it, from `beforeRoute` through the request logger.
  A tracing span or a metric groups by the pattern `/api/decks/{deckId}` without re-matching the path against the routing table.
- `spider-silk-core`: `RequestCompletion.exception()` and `threw()` report what a handler, a filter, or a template threw, whether an exception handler answered it or the framework's 500 did.
  A logger records failures from there instead of registering a catch-all `exception(...)` handler.

### Changed

- `spider-silk-core`: an `HttpException` is answered by its status and `error(status, ...)` without passing through an exception handler registered for a broader type.
  Only a handler for `HttpException` itself or a subtype of it catches one.
  A catch-all for `RuntimeException` or `Exception` therefore no longer turns a deliberate 404 into its own answer.

## [1.0.0] - 2026-09-16

The first release, and the first published to Maven Central.
From this version on, a change to a public signature follows Semantic Versioning.

### Added

- `spider-silk-core`: routing per method with path variables, route groups, and `/files/{path*}` tail variables.
- `spider-silk-core`: `WebRequest` and the immutable, sealed `WebResponse`, with typed parameter extraction through parsers.
- `spider-silk-core`: before, after, and response filters, status-code error handlers, and exception handlers.
- `spider-silk-core`: the `Json` API and the `JsonCodec<T>` seam, streamed JSON and NDJSON, jte templates, static files with pre-compressed siblings, and Server-Sent Events.
- `spider-silk-core`: sessions and flash messages, CORS, gzip, security headers, request logging, and route introspection through `app.routes()`.
- `spider-silk-core`: embedded Jetty with virtual threads and graceful shutdown, behind the `WebServer` seam.
- `spider-silk-test`: the `WebTest` harness and `TestRequest`.
- `spider-silk-tomcat` and `spider-silk-undertow`: the same application on an embedded Tomcat or Undertow.
- `spider-silk-freemarker`, `spider-silk-handlebars`, and `spider-silk-thymeleaf`: template engines besides jte.
- `spider-silk-jetty-websocket`: WebSocket endpoints beside the routes, on Jetty.
- `spider-silk-openapi`: the route list as an OpenAPI 3.1 document.
- `spider-silk-gradle-plugin` (plugin id `net.benelog.spidersilk`) and `spider-silk-maven-parent`: packaging conventions for precompiled jte, Jib on a JRE base, and GraalVM native images.
- JSpecify `@NullMarked` on every published package, checked by NullAway at compile time.

[Unreleased]: https://github.com/benelog/spider-silk/compare/v1.1.0...HEAD
[1.1.0]: https://github.com/benelog/spider-silk/compare/v1.0.0...v1.1.0
[1.0.0]: https://github.com/benelog/spider-silk/releases/tag/v1.0.0
