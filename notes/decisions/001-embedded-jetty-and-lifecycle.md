# 1–7 · Server, lifecycle, routing, and the test harness

## 1. Embedded Jetty and lifecycle

`start(port)` binds and returns rather than blocking, because Jetty's threads are non-daemon and hold the JVM up.
`start(0)` plus `port()` makes tests portable.
