# 27 · The three every deployment turns on

## 27. CORS, gzip, and security headers: named on `App`, not filters and not plugins

Each is one method on `App` taking an inert value: `cors(Cors)`, `gzip(Gzip)`, `securityHeaders(SecurityHeaders)`.
They cannot be `before`/`after` filters, which run only after a route matches.

- **Answers with no matched route:**
  - A CORS preflight is an unregistered `OPTIONS`, [decision 10b](010b-rest-of-request-api.md)'s automatic answer.
  - A cross-origin 404 without CORS headers shows up in the browser as a CORS failure.
  - Error pages need security headers.
  - Static files, [decision 9](009-static-file-caching.md), are answered before routing.
- Running filters for unmatched paths would change `before`/`after` for existing applications.
- **Applied in `AppServlet`** between computing the answer and writing it, like [decision 9](009-static-file-caching.md)'s `staticFiles(StaticFiles)` and [decision 11](011-request-logging-hook.md)'s `requestLogger`.
  Unlike Javalin's plugin registry, nothing self-registers and nothing is on until named.
- **Compression transforms [decision 18](018-webcontext-split-into-webrequest-and-sealed-webresponse.md)'s sealed `WebResponse`**, not a servlet wrapper:
  - An in-memory body is compressed there, so its announced length is exact.
  - A `Stream` body wraps the output stream and drops `Content-Length`, so a large file never sits in memory.
  - SSE is excluded, since buffering it would stop it arriving.
  - `Raw` is excluded by definition.
- **Validators**: a compressed `ETag` is weak (same file, different bytes), which `StaticFiles` already accepts back, so revalidation works.
- **`Vary: Accept-Encoding`** goes on every compressible answer via `WebResponse.vary(field)`, since `header(name, value)` overwrites and CORS also adds a field.
- **A declined body keeps its type**, so [decision 11](011-request-logging-hook.md)'s `requestLogger` still sees a `Text`.
  - Returning the already-encoded bytes would make the body type `decorate` passes on depend on whether gzip is on.
  - A `Text` is measured before encoding: a char is one to three bytes, so length decides most cases, and the rest are counted without allocating.
  - Only a body at the threshold that comes out no smaller is encoded twice.
- Gzip's stream wrapping is container-sensitive, so it is in the acceptance tests decision [22](022-spider-silk-tomcat-with-jetty-still-default.md) and [23](023-spider-silk-undertow.md) mirror.
