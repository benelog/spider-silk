# 1–7 · Server, lifecycle, routing, and the test harness

## 2. Server seam

`WebServer` is four methods, and `App.server(factory)` swaps the implementation.

Rejected: `ServiceLoader`, which is reflection and classpath discovery.
