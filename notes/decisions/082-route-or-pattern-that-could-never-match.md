# 82 · A route or pattern that could never match

## 82. Malformed segments and covered routes throw where they are written, before 1.2.0 ships

A pattern segment is a literal, `{name}`, a final `*`, or a final `{name*}`, and a route that earlier routes of its method already answer in full throws.
Registration order stays the tie-break, and the check reports the cases that order would leave dead.

- **Malformed segments are refused, not read as literals.**
  `/admin/**`, `/admin*`, and `/admin/*.json` registered and guarded nothing, a guard that failed open.
  The `**` message names `/admin/*`, the spelling that means what an Ant-style reader intended.
- **Coverage is decided by probing the router, not by a second rule.**
  - A pattern offers one probe path per length it matches, its literals in place and `{}` for each variable, which no literal can be.
  - A route is dead when every probe already finds an earlier route, and a tail is probed up to one past the longest earlier route.
  - Two routes can cover one between them (`/files` and `/files/{name}/*` before `/files/{path*}`), and both are named.
- **Methods are separate tables.**
  An explicit `head` route answers HEAD before any GET route, so it is weighed against earlier `head` routes only, and a GET route it overlaps still answers its GETs.
- **A null handler is refused at registration**, as a null filter already was.
- `OpenApi` refuses what the router refuses, and `StaticFiles.hostedPath` refuses a brace as it refuses a `*`.

Rejected: ordering routes by specificity instead of registration.
It would make `/items/new` after `/items/{id}` work, but the table would no longer be the list `app.routes()` reports in the order it is consulted.
