# 41 · The session, read under a type and ended

## 41. `sessionAttr(key, Class<T>)` and `invalidateSession()`

`sessionAttr(key, User.class)` casts with `Class.cast` and fails on the reading line, naming the key and both types.
The unchecked `sessionAttr(key)` fails on the assignment instead.

- The type is written at the call site, so this is not reflection, any more than `paramEnum(name, Class<E>)` is.
- The unchecked form stays for obvious types, and it is the only one that reads a type variable.
- **A wrong type is an `IllegalStateException` and a 500, not a 400.**
  The application put the value there, so the mismatch is its own, as with `pathParam(name)`.
- `sessionAttr(key, User.class)` reads rather than writes, because `Class<T>` is more specific than `Object`.
  Storing a `Class` needs an `(Object)` cast, a price paid by nobody.
- **`invalidateSession()`** replaces `raw().getSession(false).invalidate()`, the escape hatch [decision 40](040-reads-that-only-raw-reached.md) had just narrowed.
  With no session it does nothing, so logging out twice is not an error.

Rejected: a `ClassCastException` with a better message.
It would read as the framework failing to cast, not the application disagreeing with itself.
