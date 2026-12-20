# 25 · The Gradle plugin

## 25. `spider-silk-gradle-plugin`: packaging conventions, in an included build

The packaging block every application would copy became the convention plugin `net.benelog.spidersilk`, an included build the example applies as a published app would.

- **Contents**: jte precompilation with its native-resources extension, Jib with a JRE base and restated `targetCompatibility`, the `-Pnative` switch with the task dependency Jib's extension forgets, and `resolveDependencies` for Dockerfile layer caching.
- **No-reflection holds**, because it governs the runtime and the framework already does its magic at build time (precompiled templates, generated reflect-config).
- **Only shared packaging goes in.**
  The example's `domainReflectConfig` stays out as the price of that app's reflective row mapper.
- **Overrides are plain `jib { }` / `graalvmNative { }`**, since the plugin's settings land before the script's blocks.
  The manual gives each convention's expanded form.
- **Cost**: jte, Jib, and GraalVM build tool upgrades arrive as plugin releases, and the DSL joins the API frozen at 1.0.
- The Maven counterpart, first deferred, shipped as [decision 26](026-maven-counterpart.md).
