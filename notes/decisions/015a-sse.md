# 13–16 · Introspection, routing index, streaming, threads

## 15a. SSE

`text/event-stream` is plain HTTP through `AppServlet`, so a servlet deployment gets it too, which is why this is in and [15b](015b-websocket-in-core-rejected.md) is out.
Core adds only the framing, with no new dependency.

- **An SSE endpoint is a `get` route**, so `routes()`, filters, and the request logger reach it, the property whose absence sinks [15b](015b-websocket-in-core-rejected.md).
- **Events are strings**: `stream.send(writer.write(value).toJson())` keeps the mapping at the call site.
- **The stream blocks and holds its thread**: one open stream is one server thread, which `AppServlet` can keep on any container.
  Many streams call for [item 16](016-virtual-threads.md)'s virtual threads.
- **Ending a stream is never an error.**
  Writing to a gone stream throws `SseStream.Closed`, caught by that type alone so the handler's own IO failures still reach the exception handlers.
  Writing after `close()` throws the same, or graceful shutdown would log a failure per open stream.
- **Shutdown closes streams.**
  An open stream never finishes, so [item 12](012-graceful-shutdown.md)'s drain would wait it out and fail.
  `App` closes registered streams first in `stop()`, and writes are synchronized so that close from another thread cannot cut a frame in half.
- **A HEAD of an SSE route answers headers without running the handler**, since a bodiless stream would never end.
- **The heartbeat is the application's**, since core does not choose a connector idle timeout.

Rejected: `AsyncContext`, a second dispatch model for a feature not yet shown to need one.
