# 31. `.br` and `.gz` siblings: `precompressed()` on `StaticFiles`, not on by default

With `precompressed()`, `StaticFiles` serves a `.br` or `.gz` sibling a build left beside an asset.
Decision 27's `gzip()` recompresses every request and cannot produce brotli, since the JDK has no encoder.

- **Off by default.**
  - 27 says nothing is on until named, but 9 serves `classpath:/public` unasked.
  - The case for on: placing `app.css.br` is the naming.
  - It lost to upgrades, where a `.gz` left by a retired pipeline would start being served by a version bump, a content change nobody wrote.
  - It would also cost every static request up to two lookups for siblings usually absent.
  - So it is `precompressed()`, one more method on the value 9 hands to `staticFiles(...)`.
- **Validators come from the original.**
  - `ETag` from its modification time and length, and its `Last-Modified`.
  - The tag is weak on an encoded answer, as in 27, so a browser caching the plain body keeps its 304.
  - `Content-Type` comes from the original name, since `.gz` is the encoding.
- **`StaticFiles` sets `Vary: Accept-Encoding` itself**, because `Gzip` skips answers that already carry `Content-Encoding`.
  With `precompressed()` on, every answer varies, and `WebResponse.vary` dedupes the field.
- **A stale sibling is skipped.**
  - One older than the original is from a build that did not rerun, and serving it is a wrong answer, not a slow one.
  - The timestamps are already read, so the check is free.
  - Missing times do not mean stale.
- **Brotli wins over gzip regardless of `q=`**, being smaller and otherwise unavailable.
  Acceptance is read through `AcceptHeader`, decision 28's parser.
- **Not mirrored onto 22 and 23's acceptance tests**, since it touches no output stream, unlike 27's wrapping.
- The external-directory half shipped separately as `StaticFiles.directory(path)`.
