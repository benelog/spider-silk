# 50 · What an immutable response is immutable about

## 50. A response copies its cookies and its template model, and not its bytes

`WebResponse` clones a `Cookie` when it is added and again when it is read, and `Template` copies its model into a read-only map.
Before, [decision 18](018-webcontext-split-into-webrequest-and-sealed-webresponse.md)'s immutable response could change after an `AfterFilter` or a test had read it.

- `Cookie.clone()` keeps `SameSite`, and a test asserts it.
  Cloning is a declared method, not reflection.
- **The model copy keeps nulls and order**, so it is not `Map.copyOf`, and it is shallow.
  It sits in the record's compact constructor, because `new WebResponse.Template(...)` bypasses the factory.
  The FreeMarker, Handlebars, and Thymeleaf tests confirm no renderer writes into the model.
- **Bytes and writers are handed over.**
  A download's second copy is what the caller avoided, and a writer has no content to copy.

Rejected: a defensive copy of `Bytes`, which doubles every in-memory download's memory.
