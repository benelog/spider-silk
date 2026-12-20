# 29 · The OpenAPI export

## 29. `spider-silk-openapi`, outside core

The export moved from the example into a module, as [15c](015c-websocket-as-spider-silk-jetty-websocket.md) did for a server, because [decision 13](013-route-introspection.md) judged it not worth putting in every application's dependency.

- **Not a method on `App`**: pinning `3.1.0` in core would tie core to another document version forever.
  As a module it is a dependency an application chooses, like [17](017-split-spider-silk-test.md)'s split.
- **Core does not change by one line.**
  `routes()` suffices, since `{deckId}` is the path template and a `Route` is a record, which confirms [13](013-route-introspection.md)'s minimal shape.
- **`document(title, version, routes)` takes a list, not the `App`.**
  - The application picks the routes, for instance only `/api`, since the module cannot tell a page from an endpoint.
  - Taking the `App` would have made that guess mandatory and hidden it.
  - Title and version are required by OpenAPI and are not the module's to name.
- **A wildcard throws**, where the example silently dropped `*` routes.
  A missing route understates the API, and throwing moves the filter to the call site, like `HttpStatus.of`.
- **Two routes OpenAPI would read as one path throw too**, for the same reason.
  OpenAPI tells templated paths apart by their segments alone, so `/decks/{deckId}` beside `/decks/{id}` is an invalid document, and `/files/{name}` beside `/files/{name*}` loses an operation.
- **Omitted**: request and response schemas, servers, security schemes, none of which a route can supply.
  That is the door [13](013-route-introspection.md)'s deferred description parameter came through, and [decision 30](030-route-descriptions.md) opened it one line wide.
