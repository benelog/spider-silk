# 79 · The Java release

## 79. Spider Silk requires Java 25, the long-term release after 21

Every module compiles with `release = 25`, the Jib base of the Gradle plugin and the Maven parent is `eclipse-temurin:25-jre`, and CI builds on 25.
25 is the first long-term release with both of what 21 lacked.

- **What 21 lacked.**
  - A `synchronized` block pinned a virtual thread to its carrier, so [decision 16](016-virtual-threads.md) had to warn against one around a blocking call.
    Java 24 stopped that (JEP 491), and a handler on virtual threads needs no `ReentrantLock` in its place.
  - The foreign memory API was a preview, and `MemorySegment.setString` is the one public way to copy a Latin-1 string's bytes with no widening to `char`.
    Measured on 25, it does not pay, so silk-json does not use it ([decision 76](076-one-json-engine-two-ways-to-state.md)'s Rejected line).
    The floor still matters to it: a multi-release jar is no longer the cost of trying the next public path.
- **Why not 22, 23, or 24.**
  - None is a long-term release, and their updates have ended, so an application on one runs with no security fixes.
  - A floor below 25 would hold the code to it and gain nobody a supported JDK.
- **The Gradle plugin stays at 21.**
  - It runs in Gradle's JVM, not the application's, and a build whose daemon runs on an older JDK than its toolchain still applies it.

Rejected: a multi-release jar with a `META-INF/versions/22` copy of the string writer, which keeps 21 at the cost of two string paths to test and measure, for a path that measured slower.
Rejected: 22, the first release with the foreign memory API final, whose updates ended in 2024.
