# 55 · Where a release goes

## 55. Releases go to Maven Central from a tag, as one signed bundle

All artifacts go to Maven Central, replacing GitHub Packages, which demanded a personal access token and credentials block even for a public repository.
Central needs no Maven repository declaration and one `mavenCentral()` line in Gradle.

- **A `v*` tag starts a release**, not a push to `main`, because a Central version is permanent.
  - The version lives in `gradle.properties`.
    `verifyVersionReferences` fails the build if the README, the manual's `project-version`, the Maven parent, or the agent skill disagree.
  - `CHANGELOG.md` is written first, and its section is copied into the GitHub Release.
- **One signed bundle.**
  All publications, including the Gradle plugin and the Maven parent, are signed into one `build/` directory and zipped into a single Central Portal deployment.
  It is `USER_MANAGED`: the portal validates, a person presses Publish.
  Uploading is two `curl` calls, so the build adds only the `signing` plugin.
- The Gradle plugin's users add `mavenCentral()` to `pluginManagement.repositories`, and the Gradle Plugin Portal is left to its own issue.

Rejected:

- `com.vanniktech.maven.publish`, `com.gradleup.nmcp`, and JReleaser, each a plugin replacing two `curl` calls, a trade declined elsewhere.
- The OSSRH-compatible staging endpoint, which uploads modules separately, while the bundle is one file inspectable locally.
- Central snapshots, until someone asks for an unreleased version.
