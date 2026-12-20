# 64 · Validators for a file a build stamped

## 64. A modification time before 2000 is a build's stamp, and the tag comes from the content

Jib stamps every file of an image with 1970-01-01T00:00:01Z, so a time-and-length `ETag` stayed the same across releases for a same-length edit.

- **The cutoff is 2000.**
  - Jib and Nix stamp 1970-01-01T00:00:01Z, Cloud Native Buildpacks 1980-01-01T00:00:01Z, and a zip entry holds nothing earlier than 1980.
  - No file an application serves was last written before 2000.
- **Such a file is tagged by a CRC-32 of its content and its length.**
  - It is worked out once per path, time, and length, because a file in an image does not change within a deployment.
  - A jar entry's CRC is in the jar's central directory, so a stamped jar is not read for it.
- **A stamp is not sent as `Last-Modified`, and `If-Modified-Since` is not compared against it.**
- A file with a real time keeps the time-and-length tag, so a directory of uploads is never read for a checksum.

Rejected: a content tag for every file, which reads every large upload once for nothing.
Rejected: `USE_CURRENT_TIMESTAMP` in the Gradle plugin, which gives every build's layers a new digest.
