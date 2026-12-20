# 47 · A call site that says whether it reads or writes

## 47. `setSessionAttr(key, value)` for the write, and `paramOrNull(name)` for the optional string

A session write is `setSessionAttr(key, value)`, so `sessionAttr` is only ever a read.

- The write used to share a name and arity with [decision 41](041-session-read-under-type-and-ended.md)'s read, so `sessionAttr("user", null)` picked the read and never removed the attribute.
  The "price paid by nobody" was paid by every ordinary removal.
- A literal `null` type now fails naming `removeSessionAttr(key)`.
- No deprecated overload stays, for [decision 35](035-argument-order-of-body.md)'s reason.
- `TestRequest.sessionAttr(key, value)` keeps its name, as a builder with no read beside it.
- **`paramOrNull(name)` names the null default**, because `param(name, null)` is ambiguous with [decision 38](038-typed-parameters-beyond-named-forms.md)'s parser form.
  `OrNull` is [decision 42](042-upload-streamed-absent-or-repeated.md)'s suffix.

Rejected: dropping `param(name, defaultValue)` so `null` resolves to the parser, which trades a compile error for a runtime `NullPointerException`.
