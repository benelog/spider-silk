# 22–23 · The other servers

## 22. `spider-silk-tomcat`, with Jetty still the default

Tomcat ships as a module, following [17](017-split-spider-silk-test.md), and Jetty stays the default.
It cashes in [decision 2](002-server-seam.md): `WebServer` has four methods so a second server is a small job.

- **Servlet level**: it first tracked Servlet 6.0 like core, and has since moved to Tomcat 11.0.x, which is Servlet 6.1.
  Core calls nothing Servlet 6.1 added, so the skew does not reach an application.
- **Costs that keep Jetty the default:**
  - A working directory on disk, where Jetty runs diskless.
  - Logging through JULI rather than slf4j.
  - No graceful shutdown of its own, so [decision 12](012-graceful-shutdown.md)'s guarantee is rebuilt by pausing the connector and draining the request pool.
  - A shutdown hook and JVM lifetime that [decision 1](001-embedded-jetty-and-lifecycle.md) and [decision 12](012-graceful-shutdown.md) get from Jetty for free.
- **Two asymmetries stay visible:**
  - No `sessions(false)`, because Tomcat cannot drop its session manager and a no-op method would be worse than none.
  - `stopTimeout` waits on the connector's thread pool, so a virtual-thread executor passed to `executor(...)` makes the drain a no-op.
    The Javadoc says so, because tracking in-flight requests ourselves would be a second lifecycle model.
- **What Tomcat buys is operational**: existing organisational knowledge, Spring Boot's default runtime for anyone migrating, and an advisory pipeline enterprises already track.
  That is a reason to want it, not to make it the default.
