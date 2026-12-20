# 68 · A header value the container would refuse

## 68. A header value core writes is made valid, or refused, where it is set

A container checks a header value only while the response is written, after the handler has returned, and each one fails in its own way: Jetty replaced a character, Undertow kept its low byte, and Tomcat dropped the header or threw.

- **A redirect location is percent-encoded**, since a browser encodes the same text in an `href` the same way.
  Only what a header cannot carry is encoded: anything outside ASCII, a space, and a control character, so an escape already there stays one escape.
- **A cookie value is refused**, with `IllegalArgumentException` at `cookie(...)`, inside the handler, where `exception(...)` sees it.
  A cookie has no encoding every reader agrees on, so choosing one is the application's call.

Rejected: refusing a non-ASCII redirect, since `redirect("/decks/" + name)` is ordinary code and the encoding is not in doubt.
Rejected: URL-encoding a cookie value, which the reading side would have to know to decode.
