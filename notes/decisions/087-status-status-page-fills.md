# 87 · The status a status page fills

## 87. `req.errorStatus()`, so one status page answers every status in one shape

Inside a status page, `req.errorStatus()` reports the status being filled, beside `errorMessage()`, so one handler registered for several statuses answers each in one shape.

- It is set where every status page runs, so it covers the router's 404 and 405, an `HttpException`, the framework's 500, and a `WebResponse.empty(status)` alike.
- It is cleared once the page answers, so it is null in a handler, a filter, and the request logger, whose status is `RequestCompletion.statusCode()`.
- The manual gives a JSON API one error shape as a loop registering one handler for every status from 400 up.
  The loop covers every `HttpException` and the uncaught 500 too, so no `exception(Exception.class, ...)` is needed, and the 500 keeps its servlet log line.
- HTML and JSON share the one page through a branch on `req.path()`.
  A branch on `req.accepts(...)` throws its 406 inside the page for a caller that takes none of the types, so a page that negotiates reads `acceptedTypes()`.

Rejected: a catch-all `statusPage(handler)`, since the loop says which statuses take the shape and `hooks()` reports each.
Rejected: per-status shorthands and a path-scoped status page, for [decision 6](006-status-code-error-handlers.md)'s reasons and the rejected table's.
