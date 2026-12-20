# 67 · A stream whose client stopped reading

## 67. Closing an SSE stream does not wait for a blocked write

A client that stops reading blocks the write in a flush until the connector gives up, which was 30 seconds on Jetty, and `close()` used to wait for it on the stream's monitor.

- **The stream holds a lock `close()` only tries.**
  A close that finds a write under way marks the stream closed, and the write closes the output on its way out.
  The write checks the flag after unlocking, so a close cannot slip between the two.
- **The server's stop timeout ends the blocked write**, since the drain stops waiting for the request and the connector closes its connection.
- **`isOpen()` reads a volatile flag**, so a loop that asks it does not wait behind a write either.
- **Tomcat's `unloadDelay` is 100ms**, since it waited two seconds more after the drain had waited the stop timeout.
  Zero is not usable: Tomcat waits a twentieth of it at a time, and `wait(0)` never returns.

Rejected: closing the servlet output from the stopping thread while another thread writes to it, which the servlet API leaves undefined.
