# 70 · A request path each container reads its own way

## 70. A path is refused alike on every server, and a server module makes up for what its container leaves out

Jetty, Tomcat, and Undertow each normalise and check a request-target in their own way, so the same URL bound different variables, or none, on each.

- **An empty, `.`, or `..` segment is a 400, decided in core from the raw URI.**
  - Jetty refused `//` and `%2e`, Tomcat collapsed and resolved them, and Undertow bound `{x}` to `""` and a tail to `../secret`.
  - The raw URI is the one thing every container reports alike, so the check lives in `AppServlet` rather than in each server module.
  - A trailing slash is an empty last segment, and stays.
- **What only Undertow leaves out is made up in `spider-silk-undertow`.**
  - The front handler answers `OPTIONS *` with 404, as Jetty does, and a path escape that is not UTF-8 with 400, beside the encoded slash it already refused.
  - A commit listener marks each cookie that carries a `SameSite` attribute, which Undertow's servlet adaptor reports and its serialiser then drops.
- **Container defaults a handler cannot see are set alike.**
  - The session cookie is `HttpOnly` on every server, as Tomcat already sent it.
  - A context path without its leading slash is mounted under it, where Jetty took it as given and answered 404 to everything.

Rejected: resolving `..` in core, which gives two URLs for one resource and a tail that can still climb out of its root.
Rejected: a flag in core for Undertow's gaps, since server-specific code belongs in the server's module.
