# 37 · The type of an elapsed time

## 37. `RequestLogger` reports a `Duration`

`RequestLogger.log` takes a `Duration` instead of a `long` of milliseconds, the API's one duration handed out as a number.

- `maxAge`, `hsts`, `stopTimeout`, and the cookie forms all take a `Duration`.
- The measurement is `System.nanoTime`, and milliseconds reported a 400-microsecond request as `0`.
  `took.toMillis()` gives the old number.
- The break is not mechanical: a lambda passing the value to a logger compiles and prints `PT0.4S` instead of `400`.
  [Decision 34](034-contract-checked-against-code.md)'s argument for breaking before 1.0 applies with more force.

Rejected: nanoseconds as a `long`.
It keeps the precision and loses the unit, the costlier half, while `Duration` names its unit at every call site.
