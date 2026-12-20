# 32 · The public surface, before 1.0

## 32. One name — `net.benelog.spidersilk` — and a pass over what is public

1.0 promises that what is public keeps its shape, so everything public was read once before it became permanent.
The name came first, since a package rename decides what the other answers are written in.

**The name.**
The group id `io.github.benelog.spidersilk`, the package root `spidersilk`, and a module name derived from the project name are now one string, `net.benelog.spidersilk`.
It is also the `Automatic-Module-Name` in every manifest and the Gradle plugin id.

- **`net.benelog`, not `io.github.benelog`.**
  Maven Central lends `io.github.<user>` to a publisher with no domain, and this project owns `spider-silk.benelog.net`.
  A group id claims ownership of a domain, whereas a GitHub handle moves with the account.
- **`net.benelog.spidersilk`, not `net.benelog`.**
  - The plugin marker artifact's group is the plugin id, `net.benelog.spidersilk`, so a shorter group would put two group ids in one repository.
  - A bare domain stops distinguishing anything once a second project publishes under it.
  - It follows `org.springframework.boot:spring-boot-*` and `org.eclipse.jetty:jetty-*`, and makes the group id equal the package root.
- **The module name is the package root, hyphens read as dots.**
  The old rule, `'spidersilk.' + project.name.substring('spider-silk-'.length())`, gave `spidersilk.jetty-websocket`, an illegal module name for a package named `spidersilk.jetty.websocket`.
  The module name and the `import` name are now the same string.

**What is public.**
Most of the surface was already deliberate, so the pass mostly wrote down why things stay.

- **`RouteGroup.resolve(String)` is private.**
  Nothing outside the class called it, and a caller holding a group has no use for it.
- **`WebRequest`'s constructor stays public, with the reason restated.**
  "Public so a test can build a request" named a caller, not a contract with boundaries.
  The contract: anything holding a servlet request and the path variables can build a handler's argument, and `TestRequest` in `spider-silk-test` is such a caller in another module.
- **`raw()` stays, documented with what it costs.**
  - Core reads through it, and `WebResponse.raw(...)` allows the outbound direction, so removing it would leave a one-directional escape hatch.
  - A read through it bypasses the framework: `accepts` records that an answer varies by `Accept` and a direct read does not, and a body consumed there is lost to `body()`.
  - A handler using it is tied to the servlet API.
- **What escapes is frozen where freezing is possible.**
  - `queryParams(name)` returned the live cached `ArrayList`, and `cookies()` an unwrapped `LinkedHashMap`.
    Both use `Collections.unmodifiableMap` now, not `Map.copyOf`, because the request's order is part of the answer.
  - Where an element is mutable by nature, the javadoc says so instead of copying:
    - `WebResponse.cookies()` returns the mutable `jakarta` `Cookie` objects it was given.
    - A `Bytes` body holds its `byte[]`, because a second copy is the cost a download cannot afford.
    - A `Template` holds its model, because a model takes null values that unmodifiable copies refuse.
- **`AppServlet` stays non-final.**
  A `web.xml` calls a no-argument constructor, so a subclass that builds its `App` is the only way to deploy that way.
  `dispatch` and `write` are private, so the two halves of [decision 18](018-webcontext-split-into-webrequest-and-sealed-webresponse.md)'s split are not an extension point.
- **`net.benelog.spidersilk.server` and `net.benelog.spidersilk.test` stay as they are.**
  - The server package is [decision 2](002-server-seam.md)'s seam: `WebServer`, `WebServerFactory`, and `JettyServer`.
    It is in core while `TomcatServer` is not because Jetty is the default, and the servers core does not bundle name what they are tied to.
  - In the test package, `StubServletRequest` and `TestClient`'s constructor were already package-private, and the three public types are the three a test calls.

**Not yet: japicmp or revapi.**
Binary-compatibility tooling needs a released baseline, so it belongs to the release after 1.0.
