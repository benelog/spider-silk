# 17–20 · Structural

## 20. `TestRequest`, and no mock library

[Item 18](018-webcontext-split-into-webrequest-and-sealed-webresponse.md) left handler tests needing no `MockHttpServletResponse`, but the request half still meant adding two Spring artifacts.
`TestRequest` builds the request, so testing a handler needs no mock library.

- **It lives in `spider-silk-test`, never core**, taking the servlet API `compileOnly` as core does, so consumers get only core and the JDK.
  Using the bundled server's transitive copy would tie it to one server, against the `WebServer` seam.
- **It builds the servlet request**, since `WebResponse`'s `with`-methods already are a builder and `WebRequest` is a view over the servlet request.
- **It is a hand-written stub**, answering what `WebRequest` reads and throwing elsewhere, so a gap fails loudly instead of returning null.
- **It is faithful where a handler can tell.**
  - `getParameterValues` returns query then form values, which [10b](010b-rest-of-request-api.md)'s subtraction relies on and a single-map mock cannot show.
  - The body is read once, and form parameter reads count as reading it: after one, `bodyStream()` is empty, and after streaming the body, no form fields remain.
  - Both orders were measured on Jetty, Tomcat, and Undertow, and none throws `IllegalStateException` when the stream follows a parameter read.
- **A query string in the path is rejected**, since a kept `?` would surface much later as a routing mismatch.
