# 48 · A parser on a named source

## 48. `queryParam(name, parser)` and `formParam(name, parser)`, with the contract `param(name, parser)` has

[Decision 10b](010b-rest-of-request-api.md) chose the source and [decision 38](038-typed-parameters-beyond-named-forms.md) added a parser, and these give both at once.

- Absent answers 400 naming the source, a rejected value answers 400 naming the parameter, and any other exception stays a 500.
- The other source's value of the same name counts as absent.
- The one-argument forms stay null-answering, as [decision 10b](010b-rest-of-request-api.md) settled, and the parser forms are required unless given a default.

Rejected: a `(name, defaultString)` form, which repeats [decision 47](047-call-site-that-says-whether-it-reads.md)'s `null` ambiguity and adds no capability.
