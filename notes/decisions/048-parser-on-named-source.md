# 48. `queryParam(name, parser)` and `formParam(name, parser)`, with the contract `param(name, parser)` has

Decision 10b chose the source and decision 38 added a parser, and these give both at once.

- Absent answers 400 naming the source, a rejected value answers 400 naming the parameter, and any other exception stays a 500.
- The other source's value of the same name counts as absent.
- The one-argument forms stay null-answering, as decision 10b settled, and the parser forms are required unless given a default.

Rejected: a `(name, defaultString)` form, which repeats decision 47's `null` ambiguity and adds no capability.
