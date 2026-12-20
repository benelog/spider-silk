# 39 · A file a handler chose

## 39. `WebResponse.file(Path)`, and the content-type table stays private

`WebResponse.file(path)` answers with the content type the name implies, the size as `Content-Length`, and a `Stream` body.
Handlers were writing `stream(contentType, out -> Files.copy(path, out))` plus their own content type, while `ContentTypes.byPath` and `StaticFiles` already did this.

- **The table stays package-private.**
  - Under [decision 32](032-public-surface-before-1-0.md) a public table is permanent, and its fourteen extensions are deliberately incomplete: `.pdf`, `.webp`, and `.mp4` would each become a request to extend a published list.
  - A handler that disagrees with the implied type writes `.contentType(...)`.
  - A database blob with a stored filename has no `Path`, and that handler writes its own content type rather than getting a permanent public list.
- **A missing file throws `UncheckedIOException`, as `bodyStream()` does, and does not answer 404.**
  - Only the handler can tell a cleaned-up export from a wrongly built path, so the 404 is its line.
  - The check runs in the factory, not the writer, because of [decision 18](018-webcontext-split-into-webrequest-and-sealed-webresponse.md)'s trap: a body produced after dispatch has left its `try` block cannot reach `app.exception(...)`.
  - One `readAttributes` call gives the size and whether it is a regular file, so a directory fails before the headers commit.
- **`StaticFiles` is not refactored onto this.**
  It works on a `Resource`, not a `Path`, and carries the `ETag`, `Last-Modified`, and [decision 31](031-pre-compressed-sibling.md)'s pre-compressed sibling branch.
  Only the handler knows whether its file can change.

Rejected: a `file(contentType, path)` overload.
[Decision 35](035-argument-order-of-body.md) would put the content type first, `.contentType(...)` already overrides, and that decision removed two ways of saying one thing.
