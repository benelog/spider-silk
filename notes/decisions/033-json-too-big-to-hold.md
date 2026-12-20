# 33 · JSON too big to hold

## 33. Streamed JSON and NDJSON, on the `Stream` body already there

`jsonArray(sink -> ...)` and `ndjson(sink -> ...)` write elements as they are produced, and `req.bodyNdjson(reader)` reads them the same way.
`WebResponse.json(list, JsonWriter.list(w))` holds a large answer in memory twice, as a tree and as its bytes, which suits an answer that fits but not an export.

- **No new `Body` kind.**
  Both are a `WebResponse.stream(...)` body from two static factories that supply the framing.
  A seventh member of the sealed `Body` would be a change every server module, filter, and the compression must answer for, for nothing new.
  The inherited costs are documented: headers commit before the writer runs, a HEAD runs the writer to find the length, and gzip applies, since `application/x-ndjson` joined `Gzip.DEFAULT_TYPES`.
- **The framing belongs to the response, the mapping to the writer.**
  A `JsonSink` takes one value at a time and the factory writes brackets, commas, and newlines, so one hand-written `JsonWriter<T>` serves held and streamed answers.
- **`JsonSink.write` throws `UncheckedIOException`, not `IOException`.**
  Values come from a database cursor whose row callback is a `Consumer`, and a checked exception would make `card -> sink.write(card, CARD)` illegal there.
  The exception only means the client is gone after the commit, and `req.body()` set the precedent.
- **NDJSON is bulk transfer, and SSE stays the live one.**
  Each line stands alone, so a consumer acts on record one immediately and a cut-off transfer leaves whole records.
  It neither flushes per value nor reconnects, which is [decision 15a](015a-sse.md)'s job.
- **`bodyNdjson` is lazy, and says which line.**
  A hundred thousand records never become a list, and a rejected line answers 400 naming it.
  The failure surfaces where the stream is consumed, so the javadoc says to consume it before returning the response.
- **No streaming parser in core.**
  A hand-written `JsonReader` reads a tree, and a pull parser would be a second JSON API.
  A document too large to hold should be NDJSON, and a format the application does not own goes through `bodyStream()` to another library's parser.

**The seam for that library is written down.**
`WebResponse.json(String)`, `bodyStream()`, and `bodyReader()` are the whole of it, with a manual page.
Hand-written mapping is core's rule for core, not for an application with a wire format it does not own.

- avaje-jsonb generates adapters at compile time with no reflective fallback, so a native image needs no entry.
- Its field names still come from record components, so a rename silently changes the wire, the stronger promise the rejected `json(Object)` was rejected for.
- No reflection was the mechanism that kept the rule, never the whole rule.
