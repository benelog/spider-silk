# 40 · The reads that only `raw()` reached

## 40. Eight read-only delegates on `WebRequest`, and `SecurityHeaders` stops going behind the API

`isSecure()`, `remoteAddress()`, `contentType()`, `queryString()`, `scheme()`, `host()`, `headers(name)`, and `headers()` are `WebRequest` methods, where each went through `raw()` before.
They are ordinary request questions, and `SecurityHeaders` calling `request.raw().isSecure()` was core bypassing its own API.

- **The bar is [decision 32](032-public-surface-before-1-0.md)'s**: a use a handler or `RequestLogger` has today, such as a logger's client address, a signature's raw query string, or HSTS's scheme, not parity with `HttpServletRequest`.
- **`raw()` stays what [decision 32](032-public-surface-before-1-0.md) made it**, the escape hatch for an async context, a client certificate, or a container attribute.
  The eight are read-only, so the class's one deliberate write is unchanged.
- **`host()` carries the port when it is not the scheme's default.**
  Otherwise `scheme() + "://" + host() + path()` breaks on every development server off port 80.
  Both halves come from the container, so `X-Forwarded-Host` applies as it does to `scheme()`, and `header("Host")` still reads the raw header.
- **`headers()` answers `Map<String, List<String>>` in request order**, with case-sensitive names, the shape `cookies()` has.
  Case-insensitive lookup is what `headers(name)` already provides.
- **`TestRequest` gains only `remoteAddress(addr)`.**
  `secure()`, `header("Content-Type")`, and `queryParam(name, value)` already state the rest.
  The host is set with `header("Host", ...)`, and the stub derives name and port from it as a container does.
