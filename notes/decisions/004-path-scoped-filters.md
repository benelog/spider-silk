# 1–7 · Server, lifecycle, routing, and the test harness

## 4. Path-scoped filters

A before-filter that returns a response ends the request, so the handler cannot answer a caller the guard turned away.

- [Item 18](018-webcontext-split-into-webrequest-and-sealed-webresponse.md) made the halt a signature: returning a value halts, returning nothing continues.
  It used to be inferred from a `bodyWritten` flag.
- `WebResponse.empty(401)` still halts, since it is an answer.
- A filter that only reads does not halt.
