# 86 · A value one stage of a request hands the next

## 86. Request attributes are one object, in the shape the session has

A value one stage of a request works out for the next is stored and read through `req.attributes()`, a `RequestAttributes` with `get(key)`, `get(key, Class<T>)`, `set(key, value)`, and `remove(key)`.

- It follows [decision 59](059-names-first-reader-guesses-wrong.md)'s session object: the same names, null under the plain name, and [decision 41](041-session-read-under-type-and-ended.md)'s typed read that fails on its own line naming the key and both types.
- There is no `invalidate()`, since a request ends by itself.
- The values are the servlet request's attributes under the application's own keys, where the body and the flash already live, so every `WebRequest` over that request sees them.
  A value a servlet filter or the container set with `setAttribute` reads back, and `raw().getAttribute` reads what this wrote.
- Keys starting `net.benelog.spidersilk.` are refused on every method, because the body's bytes and its marker live there and a write would corrupt them.
- `TestRequest.attribute(key, value)` is singular, as `header`, `cookie`, and `queryParam` are for one value.
  It writes through `attributes().set` at `build()`, so a reserved key fails there as it would behind a server.

Rejected: a namespace of the application's own keys, which would hide what a servlet filter or the container stored and make `raw().getAttribute(key)` miss a value `attributes()` wrote.
