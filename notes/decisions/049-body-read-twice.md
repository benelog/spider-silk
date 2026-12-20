# 49. `body()` keeps the text it read, and the unread body goes out once

`body()` reads the body once and keeps the text.
A second call used to answer `""`, so a signature-checking filter left `bodyJson()` rejecting a valid body.

- `bodyJson()` and `bodyJson(reader)` parse the kept text.
- **The text is a servlet request attribute**, because decision 11's logger and `withPathParams` see different `WebRequest` copies.
- **The unread modes do not mix with it.**
  `bodyStream()`, `bodyReader()`, and `bodyNdjson()` still hand the body over, and decision 33 keeps NDJSON lazy.
  Whichever of the two modes goes second throws `IllegalStateException`.
- A form `param()` read and `raw()` stay outside the bookkeeping.
  After a form parse `body()` answers `""`, as decision 20's stub models, and `raw()` reads behind the framework's back, as decision 32 says.

Rejected: caching bytes so `bodyStream()` can replay them, which holds large uploads in memory.
