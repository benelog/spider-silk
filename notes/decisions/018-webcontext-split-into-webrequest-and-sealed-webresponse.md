# 17–20 · Structural

## 18. `WebContext` split into `WebRequest` and a sealed `WebResponse`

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
