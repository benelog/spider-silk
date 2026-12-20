# 52 · A filter over every response

## 52. `responseFilter(filter)`, which sees every response and runs before CORS, security headers, and gzip

`app.responseFilter((req, res) -> ...)` runs on, and may replace, every response `AppServlet` answers.
[Decision 4](004-path-scoped-filters.md)'s after-filter misses early before-filter answers, exception-handler answers, router 404 and 405, automatic `OPTIONS`, and static files, and [decision 27](027-three-every-deployment-turns-on.md) left no application extension point there.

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
- **A throwing filter is answered once**, through [decision 34](034-contract-checked-against-code.md)'s most-specific exception handler and then `error(status, ...)`, so a styled 500 stays styled and decorated.
  The response filters do not run over that answer, or a filter that always fails would never produce a response.
- **`guards()` lists it as `Guard.ResponseFilter()`**, with no components, per [decision 13](013-route-introspection.md).
  The new sealed case breaks exhaustive `switch`es, a compile error accepted before 1.0 for [decision 34](034-contract-checked-against-code.md)'s reason.
- **It shapes responses and does not authorize requests.**
  The handler has already run, so a guard stays a before-filter, which still skips static files.
  A `Raw` writer's own writes and post-commit failures happen after the filter, as the javadoc says.

Rejected: making CORS, gzip, and security headers response filters.
An application could get their order wrong, and a CORS preflight is answered while `Allow` is computed, before any filter runs.
[Decision 27](027-three-every-deployment-turns-on.md)'s reasons for naming them on `App` stand.
