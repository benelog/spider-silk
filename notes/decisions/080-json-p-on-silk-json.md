# 80 · JSON-P on silk-json

## 80. `silk-json-jsonp` implements JSON-P 2.1 on silk-json, as a module apart from core

`SilkJsonProvider` parses with `JsonInput`, writes with `JsonOutput`, and builds an immutable tree of its own, and the build runs the JSON-P TCK 2.1.1 against it in `check`.
`JsonpCodecs` hands the JSON-P tree to core through `JsonWriter` and `JsonReader`, so core's API stays silk-json's (`notes/jakarta-json-support.md` has the review).

- **A module of its own, under silk-json's name.**
  - Implementing `jakarta.json` needs `jakarta.json-api`, and silk-json needs nothing but the JDK at run time ([decision 77](077-json-library-of-its-own.md)).
  - It depends on silk-json and the API alone, so an application that is not a Spider Silk one takes it, as it takes silk-json.
  - The name is `silk-json-jsonp` and the package `net.benelog.silkjson.jsonp`, from the build's rule that the project name is the package ([decision 32](032-public-surface-before-1-0.md)).
- **silk-json gained two methods, and nothing else changed.**
  - `JsonInput.peek()` answers the kind of the next value from its first byte, which a pull parser needs before it reads.
  - `JsonInput.position()` answers the byte index, from which the parser counts a line and a column only when asked.
- **A small document is read whole, and a large one streams around `JsonInput` rather than through it.**
  - `JsonInput` reads a byte array, and refilling a buffer would touch the hot paths tuned a word at a time ([decision 76](076-one-json-engine-two-ways-to-state.md)).
  - A document of at most 1 MiB is parsed by one `JsonInput`, as before.
  - Past that, `StreamingJsonParser` hands the bytes it has buffered, at most 64 KiB at a time, to one `JsonInput`, which reads as many values as they hold.
  - Where such a run's bytes end inside a value, the run stops before that step, and the parser enters the containers the run was in and reads the step off the stream, so failures and locations are those of the document held whole.
  - A value no run holds goes to a `JsonInput` of its own, a number or a literal as the bytes a number or a word is made of, and what its parser leaves goes back to the stream.
  - The TCK runs a second time with every document streamed in pieces of 16 bytes, and a test parses 128 MB in a heap of 64 MB.
  - UTF-8 bytes go to the parser as read, and a `Reader` or UTF-16 or UTF-32 is encoded once more, a buffer at a time.
  - A parser reads the start of its stream when it is made, and a reader in `read()`, which is where the TCK expects each one's I/O error.
- **The services file is the spec's entry point, not a lookup of this project's.**
  - `jakarta.json.Json` calls `ServiceLoader` on every call, inside the API jar.
  - The module only names the provider there, and `new SilkJsonProvider()` reaches nothing.
  - Server discovery stays rejected: no code of core or silk-json reads a services file.
- **Behaviour the spec leaves open follows Parsson.**
  - Pretty printing is Parsson's layout, laid over the compact bytes by a filter, so `JsonOutput` stays compact.
  - A double goes out as `Double.toString` writes it, as Parsson writes it, where the javadoc names `BigDecimal.valueOf(value).toString()`.
  - A tilde outside an escape in a pointer stands for itself, which the TCK accepts and RFC 6901 leaves to the application.
- **Inside `JsonpCodecs.object(fn)`, the tree's exceptions are a 400.**
  - JSON-P answers a missing key with `NullPointerException` and a wrong kind with `ClassCastException`, which would be a 500 ([decision 8](008-jsoncodec-seam.md)).
  - The tree throws them as marked subclasses, whose message names the key, and any other one answers 400 with a general message.

Rejected: `silk-json-p`, whose package by the build's rule is `net.benelog.silkjson.p`.
Rejected: the JSON-P tree in core's API, which changes every JSON signature of core and loses the 400 for a missing key (`notes/jakarta-json-support.md`).
Rejected: buffer refills inside `JsonInput`, before a benchmark shows what they cost its hot paths.
Rejected: a `JsonInput` per value of a large object or array, which made a parser and a key table per record and read 1.5 to 3.8 times slower than the document held whole.
Rejected: scanning a run's bytes for the end of its last whole value before parsing them, a second pass over every byte that a run stopping at the step it cannot finish does without.
