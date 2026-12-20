# 24 · The redirect default

## 24. `redirect` defaults to 302, and only accepts a 3xx

`redirect` defaults to 302, because a 302 can be taken back and a 301 cannot.

- Browsers and intermediaries cache a 301, often indefinitely, so a wrong one outlives the fix.
- `HttpServletResponse.sendRedirect`, Javalin, Spark, Spring Web MVC, Express, Rails, and Django all default to 302.
- `redirect(location, HttpStatus)` overrides it, taking the enum for [decision 21](021-status-type.md)'s reason.
- A status outside 3xx is rejected, because a `Location` on a 200 is no redirect, and failing at the call beats a response no client will follow.

Rejected: `redirectPermanent(...)`.
`redirect(url, HttpStatus.MOVED_PERMANENTLY)` already names the status, the argument that kept `virtualThreads()` out in [decision 16](016-virtual-threads.md).
