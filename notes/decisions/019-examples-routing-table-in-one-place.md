# 17–20 · Structural

## 19. The example's routing table, in one place

The example registers every route in one explicit list, which [item 13](013-route-introspection.md)'s trust in `app.routes()` depends on.

- **A handler has one of three shapes**: a lambda with no state, an `Action` class answering one route, or public methods registered by reference when one class answers several.
- **Handler methods are public**, the price of the path and its handler sitting on one line in a list nothing else adds to.
- **`Action` is a class-naming convention**, not a rename of `Handler` (see the [rejected list](../decisions.md#rejected--decisions-with-the-reason)).

Rejected: a `Controller` interface with `register(App)`.
The table became the union of seven `register` methods, readable only by opening seven files, which is annotation scanning by hand.
