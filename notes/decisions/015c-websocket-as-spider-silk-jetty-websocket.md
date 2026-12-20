# 13–16 · Introspection, routing index, streaming, threads

## 15c. WebSocket as `spider-silk-jetty-websocket`

The Jetty recipe is a module named for its server, as [22](022-spider-silk-tomcat-with-jetty-still-default.md)'s `spider-silk-tomcat` is, in place of the `app.ws(path, config)` [15b](015b-websocket-in-core-rejected.md) rejected.
`WebSockets` maps paths to a `WebSocketHandler` and is a `Consumer<Server>` for [item 3](003-jetty-configuration.md)'s `customizeServer`, so core does not change.

- **Jetty's `Handler`-level WebSocket, not the same-named `ee10` one.**
  `ee10` brings annotation scanning, ASM, CDI, and JNDI: thirty-four jars against ten, none of the ten scanning bytecode.
- **`customizeServer`, not `customizeContext`**, because the WebSocket container is built from the `Server`'s buffer pool and executor, and a context links to its server only after context customizers run.
- **Reflection is confined to one class.**
  Jetty looks up an endpoint's callback methods as `MethodHandle`s, cached per class.
  Every connection uses the module's `SessionListener` adapter, so that is the only class looked up, and the application's `WebSocketHandler` is reached by an interface call, as with jte's generated classes.
- **Jetty's `Session` is not wrapped**, since the module's name already rules out portability and a facade would hide the knob, [item 16](016-virtual-threads.md)'s argument.
- **A refused upgrade is answered.**
  A Jetty creator returning null writes no handshake, and the client hangs.
  A `WebSocketFactory` returning null answers 403, or the status it set.
  That and mapping a path are all the module adds to Jetty.

After an upgrade, [15b](015b-websocket-in-core-rejected.md)'s point stands: the router, `before`/`after`, `error(status, ...)`, the request logger, `routes()`, and `WebTest` stop at the servlet.
The tests use a real Jetty and the JDK's `java.net.http.WebSocket` client, since no harness can stand in.
