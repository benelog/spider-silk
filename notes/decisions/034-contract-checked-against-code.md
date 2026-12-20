# 34 · The contract, checked against the code

## 34. Six places the contract and the behaviour disagreed

The input contract is "a value or a 400", and six places did something else.
[Decision 32](032-public-surface-before-1-0.md) read what was public, and this one read what it did.
Each fix is cheaper before 1.0, because correcting a behaviour callers coded around is a breaking change disguised as a bug fix.

- **`Json.JsonException`, a subtype of `IllegalArgumentException`.**
  - `Json`'s accessors threw the plain type, as did `pathParam` for an undeclared variable, so the example's `IllegalArgumentException`-to-404 mapping answered 404 for a bad body and for a handler typo.
  - The subtype keeps [decision 8](008-jsoncodec-seam.md)'s reader contract, where a reader's plain `IllegalArgumentException` is still a 400 through `bodyJson(reader)`, and lets parsing failures be mapped separately.
  - The `pathParam` case became `IllegalStateException`, since a pattern/handler mismatch is not bad input.
- **The most specific exception handler runs.**
  - First-registered-wins made every handler after `Exception.class` silently unreachable.
  - Throwing on a subtype after its supertype, as [decision 14](014-router-indexing.md)'s router throws on an unreachable route, would forbid a readable order.
  - All types matching one exception lie on one inheritance chain, so specificity is well defined.
  - `isAssignableFrom` is `Class` API like the `isInstance` already in use, not scanning.
- **Registration closes at `start()`.**
  Request threads read the router's maps without a lock, and [decision 13](013-route-introspection.md)'s claim that `routes()` is the list the dispatcher walks holds only while it does not change.
  Registering on a running `App` throws, and `stop()` reopens registration for suites that reconfigure between starts.
- **Three strict readings.**
  - `paramBoolean` read `yes` as false via `Boolean.parseBoolean`, where `paramLong` answers 400 for `x`.
    It now accepts only `true` and `false`, and gained the required form.
  - `asLong` truncated `1.5` to 1, and now rejects fractions while still reading `2.0` and `1e3`.
  - `AppServlet` forced UTF-8 over a declared request charset, and now defaults only where none was declared.

Rejected: turning an uncaught `JsonException` into a 400 in the framework.
A reader-less `bodyJson()` would answer 400 through a mapping nobody wrote, in an API whose point is that mappings are written.
The example and the agent skill carry the explicit line, which specificity matching lets sit after the `IllegalArgumentException` one.
