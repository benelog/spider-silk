# 85 · How large an upload the servers take by default

## 85. The default multipart configuration caps a file and a request at 10MB on every server

Each server's default `MultipartConfigElement` caps one file and the whole request at 10MB, keeps the 1MB in-memory threshold, and answers an upload over it 413.
`multipart(...)` raises it as before.

- **The limit stays the container's.**
  [Decision 60](060-how-much-of-request-body-core-holds.md) leaves forms and uploads to the container's configuration, and only the default each server ships changes.
- **One number on all three servers**, so switching servers changes no answer.
- **10MB**, ten times the `body()` default: a CSV import or a photo fits, and the example application already stated 10MB.
- **A test per server posts one byte over it** and reads the 413 through `file`, `fileOrNull`, `files`, `param`, `params`, and `formParam`.
- Tomcat's `maxPostSize` and Undertow's 2MB form cap bound a form-encoded body and stay as they were.

Rejected: no default, for [decision 60](060-how-much-of-request-body-core-holds.md)'s reason: every endpoint is unbounded unless someone remembers.
Rejected: the limit on `App` beside `BodyLimits`, which [decision 60](060-how-much-of-request-body-core-holds.md) keeps for the reads core does itself.
Rejected: a public default-size constant, since an application that wants another cap passes a `MultipartConfigElement` of its own anyway.
