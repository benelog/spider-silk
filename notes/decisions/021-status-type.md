# 21 · The status type

## 21. `HttpStatus`: an enum, not an int

A status is an enum, because an int accepts `42` and `4040` as readily as `404`.
It is the same bet as `paramEnum`.

- **The IANA registry, under RFC 9110 names**: `CONTENT_TOO_LARGE` and `UNPROCESSABLE_CONTENT`, not the older names Spring readers know.
  Deprecated registrations are left out.
  The numbers were cross-checked against an existing constant table, since a transposed digit is the bug the type exists to prevent.
- **`of(int)` is the sanctioned runtime path** for a handler mirroring an upstream number.
  It throws on a code the registry does not know, so enforcement moves to the boundary.
- **The getter answers the enum too**, avoiding the asymmetry `paramEnum` avoids.
  `WebTest`'s `statusCode()` stays an int, because its client is the JDK's and the boundary is this framework's API.
