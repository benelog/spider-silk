# 1–7 · Server, lifecycle, routing, and the test harness

## 3. Jetty configuration

Commonly tuned settings are methods, and three customizers reach the real Jetty objects for the rest.
Sessions default on, because `req.flash`/`req.sessionAttr` need them.
