# 84 · The session cookie's SameSite, and cross-site request forgery

## 84. The session cookie is `SameSite=Lax` on every embedded server, and the rest of cross-site request forgery is a request filter the manual prints

The session cookie goes out with `SameSite=Lax`, the value `cookie(name, value)` already set, and an application states another value through its server's own customizer.
Core gains no CSRF type: the Sessions and Flash page prints a `beforeRequest` filter that a test runs as printed.

- **Each server module sets it, beside `HttpOnly`.**
  - Jetty calls `SessionHandler.setSameSite(LAX)`.
  - Tomcat sets the `SessionCookieConfig` attribute in the initializer that already sets the tracking modes, since it takes the attribute only while the context starts, and an initializer a `customizeContext` adds runs after it.
  - Undertow sets the attribute on the deployment's `ServletSessionConfig`, and [decision 70](070-request-path-refused-alike-on-every-server.md)'s commit listener sends it.
- **No setter.**
  A customizer reaches the value on every server, and a test per server runs the snippet the manual prints.
- **`Lax`, not `Strict`.**
  `Strict` drops the session on the first page reached from a link on another site.
- **The filter reads `Sec-Fetch-Site`, and `Origin` against `req.scheme()` and `req.host()` where a browser sends no `Sec-Fetch-Site`.**
  - It refuses `same-site` too, the case `Lax` leaves open.
  - A request with neither header passes, because that is what a client that is not a browser sends, and it carries no visitor's cookie.
- **`bodyJson` still reads a body of any `Content-Type`.**
  The page states that a cross-site `text/plain` POST reaches it, and that the filter answers it.

Rejected: a token helper in core, which needs a store and a template hook, where `Sec-Fetch-Site` covers every current browser.
Rejected: Tomcat's `Rfc6265CookieProcessor.setSameSiteCookies`, which applies to every cookie without its own `SameSite`, not to the session cookie alone.
Rejected: refusing a `bodyJson` body that is not declared as JSON, left as a separate call.
