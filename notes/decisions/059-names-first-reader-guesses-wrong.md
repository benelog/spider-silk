# 59 · Names a first reader guesses wrong

## 59. A pass over the public names, taken as a breaking 1.2.0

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
