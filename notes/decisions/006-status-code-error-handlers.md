# 1–7 · Server, lifecycle, routing, and the test harness

## 6. Status-code error handlers

One place renders a 404 or 500, whatever set the status.

- A response that already carries a body is left alone, which the sealed `WebResponse.Body` states without sniffing the servlet response.
- `error(HttpStatus.NOT_FOUND, handler)` names the status, as `redirect(url, HttpStatus.MOVED_PERMANENTLY)` does in [decision 24](024-redirect-default.md).

Rejected: per-status shorthands such as `notFound(handler)`, which existed and went.

- The shorthand hides the status, the one thing the call should say.
- A reader who has seen `notFound` expects `serverError` beside it, and the 500 page is written as often as the 404.
