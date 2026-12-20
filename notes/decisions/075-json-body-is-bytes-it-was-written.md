# 75 · A JSON body is the bytes it was written as

## 75. `WebResponse.json` answers with `Bytes`, written as UTF-8 straight from the tree

The tree is written once, as UTF-8 into a byte array, and that array is the body.
The benchmark's list of 100 records answered 0.6 times what Spring Boot with Jackson did, and now answers 1.05 times as much on Jetty and 1.02 times on Tomcat.

- **The string went.**
  - The tree became a `StringBuilder` filled a character at a time, then a `String`, then the servlet encoded it again.
  - A body of 10 KB cost 114 KB of allocation and 24 µs, against Jackson's 440 B and 9 µs.
  - `rawJson(String)` keeps `Text`, since its text is the caller's.
  - A test that cast a JSON body to `Text` casts it to `Bytes` and reads it as UTF-8, a break taken on purpose.
- **A built object holds a string or a number as it is.**
  - `JsonObject` is two arrays instead of a `LinkedHashMap`, and grows an index past 16 members.
  - `put(key, "x")` stores the `String`, and a read wraps it in a `JsonPrimitive`, so a record of five fields costs three allocations instead of about a dozen.
- **The writer is package-private `JsonOutput`, with no `String.charAt` in its loops.**
  - `charAt` has one profile for the process, and once a string outside Latin-1 passes through it, every loop calling it compiles slower.
  - A string is copied once with `getChars` and checked in that array.
  - A key repeated across the objects of one document is encoded once and copied after that.
- **A platform thread keeps its buffer, up to 64 KB, as a plain `byte[]` in a `ThreadLocal`.**
  - The next document neither grows nor zeroes it, and a container that undeploys the application holds none of its classes.
  - A virtual thread keeps nothing, since it lives for one task.

Rejected: writing straight to the servlet's stream, which needs a new `Body` kind and leaves a test nothing to assert on.
Rejected: keeping `Text` and building the string from bytes, which keeps one of the two copies and the second encoding pass.
