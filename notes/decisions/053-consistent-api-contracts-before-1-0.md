# 53 · Consistent API contracts before 1.0

## 53. Filter scope, parameter absence, response mutation, and transmission results are explicit

This decision supersedes the API contracts in decisions [4](004-path-scoped-filters.md), [10b](010b-rest-of-request-api.md), [11](011-request-logging-hook.md), [37](037-type-of-elapsed-time.md), [46](046-response-header-map.md), [48](048-parser-on-named-source.md), and [52](052-filter-over-every-response.md) where they differ below, and those sections keep their original reasons.
The changes land before 1.0 without deprecated aliases.

- **Filter scope.**
  - `beforeRoute` and `afterRoute` replace `before` and `after` on `App` and `RouteGroup`, naming that only matched routes reach them.
  - `beforeRequest`, with an optional path pattern, runs before routing, over static files, missing routes, and automatic OPTIONS.
    It has no path variables, its early response or exception takes the normal error, response-filter, and decoration pipeline, and it must allow preflights itself because it precedes automatic CORS.
  - `Guard.BeforeRequest`, `Guard.BeforeRoute`, and `Guard.AfterRoute` report the scopes, all in the deployment snapshot and closed with the servlet lifecycle.
- **Filter results.**
  `afterRoute` and `responseFilter` must return a non-null response, and a null is a programming error handled as an exception.
  `BeforeFilter` keeps null as "continue", having no response yet.
- **Parameter absence.**
  - `queryParam(name)` and `formParam(name)` require a value, like their parser overloads.
    `queryParamOrNull` and `formParamOrNull` are the optional reads, replacing [decision 48](048-parser-on-named-source.md)'s overload-dependent policy.
  - A default makes a parser read optional, and a value in another source never counts as present.
- **Body readers** reject input with `IllegalArgumentException` or `DateTimeException`, like parameter parsers, so a malformed date is a 400 from a query string or a JSON field alike.
  Other reader exceptions stay server errors, and NDJSON errors still name the line and surface during consumption.
- **Response mutation.**
  - `WebResponse.withoutHeader(name)` is public and case-insensitive, so filters need no raw servlet writer to remove a header.
  - `body(replacement)` keeps headers, so the caller fixes Content-Length, ETag, Last-Modified, Content-Encoding, and a changed content type.
    Nothing is deleted automatically, because template rendering and compression also replace bodies and carry their metadata on purpose.
- **Transmission results.**
  - `RequestLogger` takes `(request, completion)`.
    `RequestCompletion` carries the response definition, the final servlet status as an int (a raw writer can set any code), the elapsed Duration, and any decoration or write exception.
  - Failure and status are independent: a pre-commit failure can yield a 500, a post-commit one a 200 with a partial body.
  - Handled exceptions appear as their response, normal SSE closure is normal completion, and completion does not confirm client receipt.
- **Migration.**
  Old filter and logger call sites fail to compile, but optional string reads must be moved to `OrNull` by hand because the required signatures still compile.
  The examples, agent references, and manual use the new contracts.
