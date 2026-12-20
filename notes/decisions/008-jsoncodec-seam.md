# 8–12 · JSON, static files, the request API, logging, shutdown

## 8. `JsonCodec<T>` seam

Codecs stay hand-written, so the mapping stays visible, but they are no longer re-inlined in every handler.

- **Two interfaces, not one.**
  Most codecs are write-only and would otherwise fill `read` with `UnsupportedOperationException`.
  Each half is a SAM and therefore a lambda, and `JsonCodec.of(writer, reader)` combines them.
- **Codecs live in the web layer, not on the record.**
  A codec on `Deck` would make the domain import `net.benelog.spidersilk.json.Json` to state its own wire format.
  Core ships only the interfaces, and the example shows where codecs sit.
- **Collections compose** through `JsonWriter.list(...)` and friends, by function composition.
- **`read` throws, and `req.bodyJson(reader)` turns `IllegalArgumentException` into a 400**, the same contract as `pathParamLong`.

Rejected: a `Result` or `Validator` type in core, since business rules already throw from the service layer.
