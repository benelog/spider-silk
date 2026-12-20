# 36. The request first, in `ExceptionHandler` too

`ExceptionHandler.handle` takes `(WebRequest request, E exception)`, where it was the one handler interface taking the exception first.
`Handler`, `BeforeFilter`, `AfterFilter`, and `RequestLogger` name the request first, so decision 18's naming rule now has an argument rule: the request first, then the rest.

- The old order read like a `catch` clause, as Javalin's `(e, ctx)` does, and lost to consistency across five interfaces.
- The interface is functional, so its shape is final at 1.0.
- No deprecated overload was kept, for the reason decision 35 gives.
- A lambda touching the exception, such as one calling `e.getMessage()`, stops compiling until swapped.
  One using neither parameter compiles either way, where the order does not matter.
- It is taken before 1.0 for the reason decision 34 gives, that the cost only grows.
