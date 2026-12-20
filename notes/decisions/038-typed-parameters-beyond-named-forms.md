# 38 · Typed parameters beyond the named forms

## 38. `param(name, parser)`, alongside the named forms rather than in their place

`param(name, parser)`, `param(name, parser, default)`, and `pathParam(name, parser)` read any type through a `Function<String, T>` at the call site, with no reflection.
Each new type used to cost two or four overloads, and `int`, `double`, `UUID`, and `LocalDate` had none.

- **The named forms stay.**
  `paramLong`, `paramBoolean`, and `paramEnum` (required and default forms, for parameters and path variables) are shorter for common types, as `req.paramLong("id")` against `req.param("id", Long::parseLong)` shows.
  The seam covers the rest, so the overload list stops growing.
- **The contract is [decision 8](008-jsoncodec-seam.md)'s, the one `bodyJson(reader)` has.**
  A parser that rejects the text answers 400 naming the parameter.
  Rejecting is throwing `IllegalArgumentException` **or `DateTimeException`**, because `DateTimeParseException` descends from `DateTimeException`, not `IllegalArgumentException`, and `LocalDate::parse` would otherwise give a 500.

Rejected: catching `RuntimeException`.
A parser never receives null, since `param(name)` answers 400 for an absent value first.
A `NullPointerException` or `IllegalStateException` from a parser is a parser fault, and 500 is the honest answer.
