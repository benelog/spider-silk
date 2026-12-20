# 58 · What the request logger is told

## 58. `RequestCompletion` carries the exception the request was answered for

`RequestCompletion.exception()` holds what a handler, filter, or template threw, whether an exception handler or the framework's 500 answered it, because the logger already sees every outcome.

- It is null when nothing threw and for an `HttpException`, a status per [decision 57](057-what-exception-handler-catches.md).
- `failure()` stays [decision 53](053-consistent-api-contracts-before-1-0.md)'s transmission failure: one interrupts computing the answer, the other sending it.
- Previously the logger saw only the 500, and capturing the exception required [decision 57](057-what-exception-handler-catches.md)'s catch-all trap, which also answered a request it only meant to observe.
- Mapped exceptions are reported too, with their status, so the application decides that a 400 is the caller's mistake and a 500 its own.

Rejected: a separate `app.onException(...)` observer.
It would get the request and the exception but no answer, and the logger already has all three.

[Decision 59](059-names-first-reader-guesses-wrong.md) renamed the two components `thrown` and `writeFailure`.
