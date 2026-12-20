# 69 · Readers of one body, and a HEAD whose length is unknown

## 69. A body goes to one reader, and a HEAD under gzip carries no length

- **One reader takes the body.**
  After `bodyStream()`, `bodyReader()`, or `bodyNdjson`, any other reader throws `IllegalStateException`.
  Asking for the same stream or reader again answers it, because it is the container's.
  `bodyNdjson` twice throws, since the first one's buffer holds part of the body.
- **A HEAD that gzip would compress runs no writer.**
  The compressed length is known only by compressing the whole body, which for a static file means reading it.
  The HEAD carries the GET's `Content-Encoding` and `Vary` and no `Content-Length`, and the headers are committed so the container cannot announce a length of 0.

Rejected: compressing on HEAD to report the exact length, which is what [decision 9](009-static-file-caching.md)'s "a HEAD opens nothing" rules out.
