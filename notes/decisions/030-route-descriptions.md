# 30 · Route descriptions

## 30. An overload, not an annotation

A route takes an optional description as a `String`, because [29](029-openapi-export.md) gave [13](013-route-introspection.md)'s deferred parameter a reader: OpenAPI's `summary`.

- **Between path and handler**: `get(path, description, handler)`, seven methods each on `App` and `RouteGroup`.
  After the handler, it would push the lambda's closing brace away from the call.
  It is an annotation without the classpath scan.
- **A third `Route` component, `""` when absent.**
  - Not null, per the guard write-up's rule against half-null components.
  - A `Guard` needed three records because a path and a status differ, but described and undescribed routes are one kind.
  - `Route(method, path)` stays as a second constructor, so existing code compiles.
- **The framework never reads it.**
  Neither dispatcher, router index, nor duplicate check sees it, and `routes()` only hands it back.
  A description that changed behaviour would be a configuration language inside a documentation field.
- **`spider-silk-openapi`** maps a non-empty description to `summary` and omits the field otherwise, sparing UIs a blank line.
- [29](029-openapi-export.md)'s second bullet still holds: core changed here for its own need, not the export's.
