# 8–12 · JSON, static files, the request API, logging, shutdown

## 12. Graceful shutdown

Graceful shutdown is on by default, and each half can be turned off.

- Any stop timeout made `stop()` wait it out for idle keep-alive connections and then throw.
  `ServerConnector.setShutdownIdleTimeout` limits the drain to requests in flight.
- The hook is Jetty's `setStopAtShutdown`, one per JVM and deregistered on stop, so a suite starting a server per test does not accumulate hooks.
