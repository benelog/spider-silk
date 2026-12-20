# 28 · The Accept header

## 28. Content negotiation: `accepts(...)` answers with a type, not a serializer

Handlers used to parse `Accept` themselves, and `accepts(...)` replaces that without reflection.

- **`accepts(candidates...)` returns one of its own arguments**, not a media-type object or a chosen serializer, so the branch is a plain `switch`.
  Picking a writer by type is [decision 8](008-jsoncodec-seam.md)'s territory and stays refused.
- **It never returns null.**
  - Nothing acceptable is a 406, like `param`'s 400 and `pathParamLong` throwing, [decision 10b](010b-rest-of-request-api.md)'s rule.
  - No `Accept` means "anything", so the first candidate wins and argument order is the handler's preference.
- **One parser**: package-private `AcceptHeader` also parses `Accept-Encoding` for [decision 27](027-three-every-deployment-turns-on.md)'s `gzip()`.
  - `q=0` is a refusal, even under a wildcard.
  - Ties sort by specificity (`text/html`, `text/*`, `*/*`), visible only through `acceptedTypes()`.
- **Asking adds `Vary: Accept` automatically**, so a shared cache never hands JSON to a browser and a handler cannot forget the header.
- **`acceptedTypes()`** is the parsed list, empty when there is no `Accept`, which means anything, not nothing.
