# 61 · A body that fails halfway

## 61. A body that fails after the response is committed is rethrown into the container

The status can no longer change, but the container can still abort the transfer, and an aborted transfer is the only signal left for the client.

- **A gzip stream that fails releases its Deflater without writing the trailer**, so a writer that fails before writing anything still becomes a 500.
- **Undertow finishes a started response normally after a servlet exception**, so `spider-silk-undertow` closes the connection from its exception handler.
  That behavior lives in the Undertow module, not in core.
- `RequestCompletion.writeFailure()` still reports the original failure.

Rejected: swallowing committed failures, which makes a truncated download look complete.
Rejected: a core-side abort API, which the servlet API has no way to carry out.
