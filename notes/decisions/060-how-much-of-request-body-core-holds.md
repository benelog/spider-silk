# 60 · How much of a request body core holds

## 60. `body()` and each `bodyNdjson` line are bounded in bytes, 1MB each by default

A body over its limit is a 413; `app.bodyLimits(BodyLimits)` changes the limits, and `BodyLimits.unlimited()` lifts them.

- **Bytes, counted as they arrive.**
  Memory is bytes whatever the charset, and Content-Length counts bytes.
  The header is checked first to refuse without reading, but it never bounds the read.
- **NDJSON bounds a line, not the body.**
  The lazy stream exists so that the number of records is free.
  Lines are split on the bytes, so a line with no newline is refused at the limit instead of being buffered whole.
- **A refused body stays refused.**
  A handler that catches the 413 cannot read on and get the rest of a body whose start is gone.
- **`bodyStream()`, `bodyReader()`, forms, and multipart are not counted.**
  A stream's reader decides what to keep, and the container parses forms and uploads under its own limits.
- **The limit is on `App`, not the server**, because the reads are core's: it holds under every server and in an external container.

Rejected: no default, which leaves every endpoint unbounded unless someone remembers.
Rejected: one limit for the body and the NDJSON line together, because a limit that fits a line would cap an import.
Rejected: a limit in characters, which does not bound memory for multibyte input.
Rejected: limiting `bodyStream()`, the escape hatch for large uploads.
