# 45 · The fourth SSE field

## 45. `SseStream.retry(Duration)`, written where it is called

`stream.retry(Duration.ofSeconds(2))` writes a `retry:` line in milliseconds.
`SseStream` wrote only `id`, `event`, `data`, and [decision 15a](015a-sse.md)'s heartbeat, so `retry` used to need `WebResponse.raw`.

- Only the server knows it will close every stream on a deploy and wants browsers back sooner.
- **The line is written at the call, unlike `id`**, which waits for the next event.
  A delay is a stream setting, and a stream that sends nothing more would otherwise never send it.
- A negative delay throws, for [decision 24](024-redirect-default.md)'s reason: a browser silently drops a line it cannot read.

Rejected: a delay set once on `App` or `WebResponse.sse`.
The value travels in the body and can change mid-stream, so it is not a server setting.
