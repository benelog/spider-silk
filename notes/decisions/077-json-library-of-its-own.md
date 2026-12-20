# 77 · A JSON library of its own

## 77. The JSON engine is `silk-json`, a module tied to nothing, which core is built on

The engine, the tree, the writers and readers, and `@JsonBound` moved out of `spider-silk-core` into `silk-json`, under the group and the package `net.benelog.silkjson`, and the processor became `silk-json-processor`.
Core depends on it, and it needs nothing but the JDK at run time.

- **It is worth having on its own.**
  - It reads at fastjson2's speed with neither `sun.misc.Unsafe` nor reflection, generates codecs from the JSON-B annotations, and runs in a native image with no configuration ([decision 76](076-one-json-engine-two-ways-to-state.md)), which serves an application on any framework.
  - The package had no tie to the web already, apart from two types.
    `JsonSink` and `JsonStreamWriter` frame a streamed answer, so they went to `net.benelog.spidersilk`, beside `StreamWriter`.
- **The name is the library's, not the framework's.**
  - `spider-silk-json` would read as a part of the framework, and keep the library out of applications that are not Spider Silk ones.
  - `silk-json` says what it is and where it comes from, and no artifact on Maven Central had the name.
  - The package moved in the release that already breaks `JsonWriter` and `JsonReader`, so an application changes its imports once.
- **It stays in this repository until its API settles.**
  - A faster `readDouble`, the JSON-P and JSON-B runtimes, and `@JsonbTypeInfo` are still ahead, and a change across two repositories is released twice.
  - It is released with the framework, at the framework's version, and a repository of its own can start a version line of its own.

Rejected: `spider-silk-json`, which names the framework rather than the library.
Rejected: a repository of its own now, which doubles the release, the manual, and the benchmark while the API still moves.
