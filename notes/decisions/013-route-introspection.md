# 13–16 · Introspection, routing index, streaming, threads

## 13. Route introspection *(the differentiator)*

`app.routes()` reads back the list the dispatcher walks, as data and with no reflection, where Javalin needs a plugin.
This decision and decisions [14](014-router-indexing.md) to [16](016-virtual-threads.md) decide whether Spider Silk is more than a teaching framework.

- **The handler is left out**, since a lambda's only name is what reflection digs out of its synthetic class.
  `PathPattern` stays package-private: plain strings are exposed, not a matching engine.
- **Descriptions waited on a need.**
  `PathPattern`'s `{deckId}` is OpenAPI's path-template syntax, so the minimal shape already yielded a valid document.
  A description means a parameter on all seven registration methods of `App` and `RouteGroup`, an annotation with the reflection taken out.
  The need arrived with [29](029-openapi-export.md), and [decision 30](030-route-descriptions.md) added the overloads without changing `routes()` or the export.
  Response types stay out, for the reason [29](029-openapi-export.md) gives.
- **The overview page and the OpenAPI export are not in core.**
  A spec format and its version drift are not the web tier's.
  The export became a module, [decision 29](029-openapi-export.md).
  The overview page stays in the example, since a page is a template and a look.
- **`guards()` lists the filters and handlers beside `routes()`**, read off the same registrations.
  - It is a sealed `Guard` of `Before(path)`, `After(path)`, and `Error(status)`, because one record with a half-null component would misreport a path scope or a status scope.
  - [Decision 4](004-path-scoped-filters.md)'s trailing `*` is reported verbatim, and matching stays the dispatcher's job.
  - `exception(Type, handler)` handlers stay out, since neither a path nor a status describes a type scope.
- **The automatic HEAD and OPTIONS answers are not listed**, since `routes()` lists only what was registered.
