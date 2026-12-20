# 65 · SSE streams at JVM shutdown

## 65. The application's own shutdown hook closes open SSE streams

Ctrl-C and SIGTERM stop the server through its own hook, which calls the server's stop rather than `App.stop()`.

- **The first `deploy()` registers the hook, and the last `undeploy()` removes it.**
  It covers every server and an external container alike, and a suite starting a server per test accumulates none.
- **The JVM runs its hooks at once**, so the streams close while the server drains, and the drain ends with them.

Rejected: a pre-stop callback on `WebServer`, which is an interface change every server module would have to follow.
Rejected: `App.start` owning the only hook, which leaves a server started directly and an external container uncovered.
