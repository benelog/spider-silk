# 8–12 · JSON, static files, the request API, logging, shutdown

## 9. Static file caching

`StaticFiles.directory(path)` serves a directory on disk, because uploads and mounted volumes are not on the classpath.

- **`staticFiles(StaticFiles...)` takes several roots.**
  A deployment that wants a directory usually has jar assets too.
  The first root in order that holds the file answers, and `staticFiles()` with no arguments turns serving off.
- **The traversal guard is core's, not the container's.**
  Jetty and Tomcat reject `..` with a 400 before the servlet, and Undertow does not.
  `StaticFiles` serves only a regular file whose real path, links followed, lies under the root's real path, and all three modules' acceptance tests assert it.
  Anything else is a 404 that does not say why.
  A symlink out of the uploads directory is therefore refused with no configuration flag.
- **The root is read per request.**
  A volume mounted after start-up needs no restart, and an unmounted one 404s instead of failing to boot, as an empty classpath root already did.

Left out: pre-compressed `.gz`/`.br` variants, until someone deploys behind something that does not already provide them.
