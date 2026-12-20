# 76 · One JSON engine, two ways to state a mapping

## 76. `JsonOutput` and `JsonInput` are the engine, and a mapping is a lambda over them or a codec the build generates

Every document goes through one byte-level writer and one byte-level pull parser, and a mapping is either written against them or generated from the type by `silk-json-processor`.
The tree of [decision 75](075-json-body-is-bytes-it-was-written.md) stayed as a value type, and stopped being the way out and in.

- **The tree was the cost.**
  - A list of 100 records took 12.6 µs and 29.8 KB to write through the tree and 25.5 µs and 82 KB to read through it, against Jackson's 12.0 µs and 25.0 µs: level, not ahead.
  - Written straight into the output and read straight off the input, the same list takes 5.2 µs and 11 KB and 6.0 µs and 18 KB, and the 27-byte object takes 25 ns against Jackson's 133 ns.
  - fastjson2 writes it in 4.4 µs and reads it in 6.0 µs, with `sun.misc.Unsafe` under both, which the JDK is retiring and core will not take.
- **`JsonWriter<T>` became `(value, out) -> ...`**, and the fluent form, `out.object().put(...).end()`, keeps the hand-written mapping one lambda long.
  - `JsonWriter.tree(fn)` keeps the old shape for a mapping that reads better as a tree.
  - A `JsonReader<T>` reads from the input, `JsonReader.object(fn)` still hands a hand-written reader the tree of one object, and `JsonReader.list` reads elements one at a time.
- **Keys are matched as bytes.**
  - `JsonKey.of(name)` holds the member as written, with and without the comma before it, so a generated codec neither escapes a key per record nor makes a string of one per member read.
  - A generated read tries the key declared next with `nextKeyIs`, which compares comma, quotes, and colon in place, and goes through `nextKey()` only for a key out of that order.
  - A key repeated across the records of one document is encoded once on the way out and is one string on the way in.
- **Bytes go in and out eight at a time, through the JDK's byte-array view.**
  - `MethodHandles.byteArrayViewVarHandle` checks its index as an array access does, and the compiler makes each call one load or one store.
  - It looks up no class and no member, so [decision 8](008-jsoncodec-seam.md)'s rule holds, and a native image built from it needs no configuration.
  - A string is scanned a word at a time for a byte it cannot hold as itself, a short integer is counted and converted with three multiplications, and a key is written with two stores.
  - Reading the list went from 13.0 µs to fastjson2's 6.0 µs this way, and writing it from 7.0 µs to 5.2 µs.
  - A quote or a backslash is escaped in the loop that writes plain ASCII, and that loop compares each character instead of looking it up in a table, which took writing the list from 5.3 µs to 4.7 µs against fastjson2's 4.5 µs.
  - fastjson2's lead on the way out is a string with nothing to escape, 4.4 µs against 3.6 µs for the same list, since it reads a `String`'s own bytes where core widens them with `getChars` and narrows them back a character at a time.
- **Each kind of string and key then got a path of its own (2026-10-11).**
  - A string outside ASCII is checked and decoded into chars in one pass, its ASCII prefix widened unchecked, which took reading the list in Korean from 11.0 µs to 5.6 µs against fastjson2's 7.9 µs.
  - A generated read chains the declared keys first, and `keyIndex` switches on `JsonInput.keyHead()`, the four bytes where the next member stands, which took reading the list from 6.0 µs to 5.5 µs and reading it with its keys reversed from 9.5 µs to 8.0 µs.
  - `put(JsonKey, ...)` checks the state once and writes key and value, a number below 1000 goes out with one store, and a three-byte character with one `putInt`, which took the list with nothing to escape from 4.4 µs to 4.2 µs and the Korean one from 4.4 µs to 4.0 µs.
  - A string of 64 characters or more is narrowed by the `US_ASCII` encoder, which stops at the first character past ASCII, and checked a word at a time, which took writing 100 records with a 200-character description from 15.0 µs to 8.6 µs and costs the list 2% to 2.5%.
- **The shapes other programs write, and values from a fixed set, got paths of their own too (2026-10-11, later).**
  - `nextKeyIs` passes over whitespace before a key and after its comma, and checks a comma and one space first, which took reading the list as Python's `json.dumps` spaces it from 10.0 µs to 6.6 µs, and indented from 11.6 µs to 8.6 µs, against fastjson2's 7.1 µs and 8.1 µs.
  - Once a generated read has left the declared order, each key goes straight to `keyIndex`, which took the reversed list from 8.2 µs to 7.2 µs against fastjson2's 6.1 µs.
  - An integer of 8 to 16 digits is read two words at a time, which took 100 ids of 18 digits from 6.5 µs to 5.9 µs and of 13 digits from 6.1 µs to 5.9 µs.
  - An empty or one-character string comes from a table, which took records of such strings from 3.4 µs and 13.9 KB to 2.8 µs and 5.5 KB.
  - `JsonKey.names(constants)` encodes an enum's names once, `put(key, name)` copies one, and `readOneOf(names)` compares them in place, which took 100 orders from 2.9 µs to 2.4 µs out and from 4.6 µs to 3.0 µs in, against fastjson2's 2.7 µs and 3.1 µs.
    A generated codec keeps one table per enum type, so an enum in a collection or a map is written with `value(name)` and read the same way.
  - A long string finds its quotes and backslashes with `String.indexOf`, checks the narrowed bytes for control characters only, and moves those bytes up past an escape rather than narrowing them again, which took the 200-character descriptions from 8.9 µs to 6.9 µs against fastjson2's 6.3 µs.
  - The threshold stays 64: a plain string pays on the long path from about 16 characters on Temurin 21, Temurin 25, and GraalVM's compiler alike, but one with an escape only from 48 to 64 characters on Temurin 25 and from 64 to 96 on the other two, and the list's 26- to 28-character strings with quotes took it to 6.5 µs against 4.8 µs.
  - Writing a string's bytes with no check at all, the floor, writes the plain list in 2.7 µs against fastjson2's 3.7 µs, and checking the copy a word at a time takes it to 4.0 µs: the gap left on short strings is the string's representation, all of it.
- **A number with a fraction is converted from its digits and to them, with no string made.**
  - A significand up to 2^53 with a power of ten from -22 to 22 takes one multiplication or division (Clinger), the rest of 19 digits takes Eisel-Lemire's 128-bit product, and only a longer number or an undecided rounding goes to `Double.parseDouble`.
  - Reading 100 places with three such numbers each went from 12.6 µs and 43.9 KB to 5.3 µs and 11.1 KB, against fastjson2's 5.2 µs and Jackson's 24.7 µs.
  - `readFloat` rounds once from the digits, since `(float) readDouble()` rounds twice and can land on the wrong float.
  - On the way out, Giulietti's Schubfach, the algorithm of `Double.toString` since JDK 19, finds the shortest decimal, and its digits are laid out in the buffer eight to a word.
  - Writing the places went from 16.5 µs and 35.6 KB to 9.3 µs and 8.5 KB, against fastjson2's 9.4 µs and Jackson's 19.2 µs.
  - `value(float)` writes the text of `Float.toString`, since the `double` a float widens to writes `0.1f` as `0.10000000149011612`.
- **The processor is a module of its own, and ships nothing.**
  - It runs inside javac, and the code it writes calls the type's own accessors and constructor, so [decision 8](008-jsoncodec-seam.md)'s rule holds: no reflection, no registry, no `ServiceLoader`, and no native-image entry.
  - The vocabulary is Jakarta JSON Binding's, read by qualified name, so the processor depends on the API no more than the runtime does, and a type annotated for Yasson keeps its annotations.
  - `@JsonBound(Other.class)` on a mixin binds a type the web tier does not own, which is how the example binds `DeckSummary` without the domain importing the framework: [decision 8](008-jsoncodec-seam.md)'s seam, kept.
  - Declaration order, not JSON-B's lexicographical default, and a component is required unless it is `@Nullable` or an `Optional`, which is [decision 34](034-contract-checked-against-code.md)'s contract carried into the generated code.
- **The rename [decision 33](033-json-too-big-to-hold.md) held against generated code is now an option.**
  `-Asilkjson.names=explicit` fails the build on a property without a `@JsonbProperty` name, and the manual states the trade either way.
- **The body is kept as bytes**, and `bodyJson` parses them as they arrived, so a malformed UTF-8 sequence is a 400 rather than a replacement character in a value.
- **A `Bytes` body carries its length on every method**, which [decision 75](075-json-body-is-bytes-it-was-written.md) left to HEAD alone, so a 10 KB answer no longer goes out chunked.

Rejected: a registry from `Class` to codec in core, which is `json(Object)` with the reflection taken out and the lookup by name left in.
Rejected: generating on top of jackson-core, as avaje-jsonb does, since its generator wrote the same list in 13.7 µs.
Rejected: an output that writes a generated codec's bytes unchecked, which wrote the list 5% faster than the checked calls and would let a codec write a document that is not JSON.
Rejected: writing a double's digits from a table of pairs, which wrote the places in 10.0 µs against the word's 9.3 µs.
Rejected: counting a number's digits eight at a time, which read the places in 5.7 µs to 6.1 µs against the byte loop's 5.3 µs, since a run of two to six digits ends before a word pays.
Rejected: a pass over the whole string that only flags what needs an escape, before or while writing it, since the JIT compiler of JDK 25 vectorizes neither the narrowing of a `char` to a `byte` nor the flag, and the list took 7.4 µs to 9.2 µs against 5.3 µs.
Rejected: the escaping loop nested around the plain one, which measured no faster than leaving the rest of the string to the slow loop.
Rejected: decoding in one pass only a string whose ASCII prefix is under 16 bytes, which measured the same or slower than widening the prefix on every shape (8.1 µs against 6.9 µs with Korean at the tail).
Rejected: splitting the slow writing loop into a hot one for one- to three-byte characters and the rest, which on top of `putInt` wrote the Korean list in 3.95 µs against 3.97 µs, within the noise.
Rejected: `String.getBytes` for a string's bytes, since into a new array it allocates per string and measured slower, and into the buffer it cannot tell a character past Latin-1 from the byte it is cut down to.
Rejected: writing an enum as `put(key, constant.name())`, which measured the same as a name and then a value.
Rejected: giving the short-string loop a body apart from the long-string branch, which wrote the list in 4.77 µs against 4.82 µs; the 2% the long path had cost the list no longer shows (4.68 µs without it, 4.72 µs with it).
Rejected: a string's bytes from `getBytes(UTF_8)`, checked a word at a time and copied, which wrote the plain list in 4.37 µs against 4.33 µs.
Rejected: carrying only the first eight digits of a long integer into the scanning loop, which read the 18-digit ids in 6.1 µs against two words' 5.9 µs.
Rejected: copying a string's Latin-1 bytes with `MemorySegment.setString` and checking them a word at a time, final since Java 22 and in reach once Java 25 became the floor ([decision 79](079-java-release.md)).
Under 64 characters it wrote the list in 5.43 µs against 4.91 µs and the 27-byte object in 36 ns against 28 ns, the call's own cost outweighing the copy it saves.
From 64 on it wrote the long descriptions in 7.05 µs to 7.13 µs against 6.70 µs to 6.85 µs, where the `US_ASCII` encoder already narrows through an intrinsic.
Rejected: a switch on a hash of the key's head, a multiplication and a shift into a table twice the heads' size, which the compiler makes a jump table where it makes a search of the heads themselves.
It read the reversed records in the same 7.35 µs, and the indented and the `json.dumps` ones 3% to 4% slower.
Rejected: passing an indent's spaces eight at a time once the first whitespace byte is past, which read the indented records 7% slower and the `json.dumps` ones 17% slower, since a run of whitespace in a document is a newline and a few spaces, or one space.
Rejected: `@JsonbVisibility`, `@JsonbNumberFormat`, and the JSON-P serializers, each a compile error that says so, since the first takes a reflective strategy and the others a runtime the generated code does not have.
