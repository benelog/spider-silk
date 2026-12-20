# 8–12 · JSON, static files, the request API, logging, shutdown

## 10b. The rest of the request API

The query string is parsed here, because the servlet API merges it with the form body.

- `formParam` subtracts the query values **by count, not by position**, so a name in both places still splits correctly.
- HEAD runs the GET route and drops the body, so the headers match the GET's.
  `AppServlet` overrides `service` instead of using `HttpServlet`'s HEAD machinery, so this holds on any container.
- OPTIONS answers from the router, and `head`/`options` register a route when the automatic answer is wrong.
