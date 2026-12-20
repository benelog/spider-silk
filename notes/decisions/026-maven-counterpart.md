# 26 · The Maven counterpart

## 26. `spider-silk-maven-parent`: a parent POM, not a Maven plugin

[Decision 25](025-gradle-plugin.md)'s conventions ship for Maven as a parent POM, because a Mojo runs goals and cannot configure other plugins.

- `pluginManagement` entries stay inert until the child declares the plugin, so the declaration is the opt-in, like `spiderSilk { jte() }`.
- **The `-Pnative` tag** cannot be a profile appending to the child's value.
  The parent defaults `spider-silk.image.tag` to `latest`, the `native` profile flips it, and the child puts the placeholder in its image name.
- **The POM is hand-written, published verbatim by a Gradle module**, which fails if their coordinates drift.
  Gradle's POM DSL cannot model `pluginManagement` or profiles, and generated XML would obscure a file meant to be read.
- **Versions follow upstream**: Jib's Maven plugin stops at 3.5.2 on Central while the Gradle plugin is at 3.5.4.
