# 8–12 · JSON, static files, the request API, logging, shutdown

## 11. Request logging hook

The hook is one lambda, with no logging framework in core.

- It runs in a `finally` around the whole dispatch, after the error handler, so it reports the status actually sent.
- A logger that throws goes to the servlet log, since the response is already out and must not break.
