# 83 · The port a server factory cannot drop

## 83. Each server takes the port in its constructor, as a breaking 1.2.0

`JettyServer`, `TomcatServer`, and `UndertowServer` take the port in their constructor, and the `port(int)` setter goes, with no deprecated alias, for [decision 59](059-names-first-reader-guesses-wrong.md)'s reason.
A factory received the port and had to pass it on by hand, and one that tuned the server and forgot `.port(port)` compiled and bound 8080 whatever `start(port)` asked for.

- **The constructor is the factory's signature.**
  `(App, int)` matches `WebServerFactory.create`, so `TomcatServer::new` is a whole factory, and the default is `JettyServer::new`.
  A tuned factory is `(a, port) -> new JettyServer(a, port).sessions(false)`, with the port in the one call that cannot be left out.
- **`WebServerFactory` keeps its `(App, int)` shape.**
  A custom `WebServer` with the same constructor is named the same way.
- **One default port, on `App`.**
  Only `app.start()` still needs a default, and it applies to whichever server the factory builds, so `App.DEFAULT_PORT` replaces the three per-server constants that nothing read any more.
- `port()` still answers the port actually bound, which is how `start(0)` is read back.

Rejected: keeping `port(int)` as a deprecated alias, and keeping `JettyServer.DEFAULT_PORT` as the default for every server.
