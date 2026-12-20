# 66 · An `Error` from the application

## 66. An `Error` is answered and reported as an exception is

`AppServlet` catches `Throwable` wherever it caught `Exception`: in dispatch, the response filters, the exception and status-page handlers, and the write.

- **The answer is the framework's 500**, through the same decoration, so it carries the security and CORS headers.
  `exception(Type, handler)` takes an `Exception` type, so no handler sees an `Error`.
- **The logger hears of it**, as `thrown()` or `writeFailure()`, which became a `Throwable`.
  Left to the container, an `Error` from dispatch skipped the logger, and one from a writer was logged as a 200 that succeeded.
- **`VirtualMachineError` is included.**
  `StackOverflowError` is one, and the most common `Error` a handler throws; the stack has unwound by the time the servlet sees it.
  The container would answer it with a 500 of its own anyway, only without the headers and the log.

Rejected: rethrowing a `VirtualMachineError` to the container, which gives up the headers and the log for no gain.
Rejected: `exception(...)` handlers for `Error` types, which would invite an application to recover from one.
