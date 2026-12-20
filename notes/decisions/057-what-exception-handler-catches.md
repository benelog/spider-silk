# 57 · What an exception handler catches

## 57. An `HttpException` passes a broader exception handler by

Only a handler for `HttpException` or a subtype catches one.
A `RuntimeException` or `Exception` handler never sees it, so it answers with its status and message via `error(status, ...)`, as with no handler at all.

- Under [decision 34](034-contract-checked-against-code.md)'s most-specific rule, a logging catch-all for `RuntimeException` swallowed every `HttpException`, turning deliberate 404s into 500s unless it re-added `if (e instanceof HttpException http) return ...status(http.status())`.
- The trap is silent, because a catch-all reads as covering failures, and a deliberate status is not one.
- `HttpException` is the one exception whose meaning, a status, the framework defines, so only it is withheld from handlers that did not name it.

Rejected: keeping [decision 34](034-contract-checked-against-code.md)'s rule and documenting the trap.
The re-added line was the framework's own `fail` again, and a rule restated in every catch-all is in the wrong place.
