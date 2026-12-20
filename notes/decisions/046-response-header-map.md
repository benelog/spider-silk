# 46 · The response header map

## 46. Header names compare without regard to case, and a field still holds one value

`WebResponse.headers()` stays a `Map<String, String>` whose keys compare case-insensitively, as HTTP field names do.
`header("content-type", ...)` then `header("Content-Type")` used to answer null.

- The package-private `headerIgnoringCase` workaround is gone.
- **The map stays single-valued**, the shape [decision 18](018-webcontext-split-into-webrequest-and-sealed-webresponse.md) published and [decision 32](032-public-surface-before-1-0.md) freezes.
  Cookies have their own list, and a repeated header such as `Link` goes through `WebResponse.raw`.
- **Insertion order is kept**, so the map is a package-private `Headers` over a `LinkedHashMap` keyed by the lower-cased name, not a sorted `TreeMap`.
- The first spelling and position go on the wire, and a later spelling changes only the value.
  `AppServlet` calls `setHeader` once per entry, so one field is one line.

Rejected: normalising only in the setter, which leaves `headers().get("content-type")` answering null.
