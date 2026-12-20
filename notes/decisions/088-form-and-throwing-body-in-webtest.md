# 88 · A form and a throwing body in WebTest

## 88. `TestClient` sends a form built as `TestRequest` builds one, and a `WebTest` body may throw what a test method may

`TestForm` carries a form field by field, so one name holds several values or files, and `TestClient` sends it URL-encoded without a file and as `multipart/form-data` with one.
`WebTest.test` takes a `WebTest.Body` whose method declares `throws Exception`, and rethrows a checked exception unchanged.

- **The form is a value named after `TestRequest`.**
  `formParam` and `file` are `TestRequest`'s names, so the two halves of the harness read alike.
  - `postForm(path, TestForm)` sits beside `postForm(path, Map)`, which stays for the one-value case, and the two do not clash by erasure.
  - `putForm` and `patchForm` follow, since the framework reads a form on PUT and PATCH as well, and the JSON sends already come as a trio.
  - The multipart body is what a browser sends: names in UTF-8 with `"`, CR, and LF percent-escaped, and a new boundary per body.
- **A checked exception reaches the caller as it is.**
  The test fails with the body's own exception, as a test method that declares `throws Exception` does.
  - `test` declares none, so the hundreds of callers without a `throws` clause still compile.
  - The cost: a caller cannot `catch (IOException e)` around `test`, and an `InterruptedException` passes without the interrupt flag restored.

Rejected: wrapping a checked exception in an unchecked one, which hides the body's exception behind a wrapper.
Rejected: declaring `throws Exception` on `test`, which breaks every caller without a `throws` clause.
Rejected: keeping a `Consumer<TestClient>` overload, which makes every `client -> ...` lambda ambiguous.
