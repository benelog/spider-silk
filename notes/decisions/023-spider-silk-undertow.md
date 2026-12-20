# 22–23 · The other servers

## 23. `spider-silk-undertow`

A third server was built to show what the seam costs, not just that it works.

- **Undertow was the easiest of the three to embed**, unexpectedly.
  - Its graceful shutdown is a request-counting handler, so [decision 12](012-graceful-shutdown.md)'s guarantee is a wire-up.
  - Counting requests, it is the only one whose drain survives a virtual-thread executor.
  - It needs no working directory, and its logging finds slf4j itself.
- **The default still did not move, for non-technical reasons.**
  - Jetty's lifecycle is entirely its own, so less of this project's code sits between an application and its server.
  - Undertow is a WildFly component rather than a standalone product, so its operational familiarity and tooling are thinner than Tomcat's.
    That is advice for the manual, not a default for core.
- **Each server module carries its own copy of the acceptance tests**, asserting what core promises against each container.
  A shared parameterised suite would need a module every server depends on only to save test duplication.
