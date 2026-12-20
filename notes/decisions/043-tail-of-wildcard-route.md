# 43 · The tail of a wildcard route

## 43. A named tail variable, `/files/{path*}`

`/files/{path*}` binds the rest of the path, slashes included, to `req.pathParam("path")`.
`/files/*` matched the same requests but dropped the tail, so handlers cut `req.path()` themselves.

- The bare `*` stays the filter form, and no existing pattern changes.
- **An empty tail matches and binds `""`**, as `/admin/*` covers `/admin`.
  The two forms match the same paths, so registering both under one method is refused as a duplicate.
- The router's index is untouched, as [decision 14](014-router-indexing.md) asks, since a tail is the last segment.
- **`routes()` reports the tail as a variable**, which [decision 13](013-route-introspection.md) makes useful.
  `spider-silk-openapi` writes `/files/{path}` with the description "The rest of the path, slashes included.", and refuses a bare `*`.
  OpenAPI has no wildcard, so the description is the only place to say so.

Rejected: `req.pathTail()`, which is meaningless on most routes.
