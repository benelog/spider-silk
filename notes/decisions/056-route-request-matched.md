# 56 · The route a request matched

## 56. `req.route()` reports the route that answered

`WebRequest.route()` returns the `Route` the router chose, as listed by `app.routes()` with the group prefix resolved, because the router knows it at match time and [decision 13](013-route-introspection.md)'s list is already data.

- It is null before routing or with no match, and set from `beforeRoute` through the handler, after-filters, exception and error handlers, response filters, and request logger.
- **Motivation: tracing.**
  With one `AppServlet` at `/*`, the OpenTelemetry agent named every span `GET /*`.
  Renaming it meant re-matching the path against `app.routes()` with the application's own matcher, which preferred literals while the router uses registration order, so spans could name a route that did not run.
- It lives on the request because every request-taking interface is functional and settled at 1.0 ([decision 36](036-argument-order-of-exception-handler.md)), and loggers and response filters need it too.
- A HEAD answered by a GET route reports that GET route.
