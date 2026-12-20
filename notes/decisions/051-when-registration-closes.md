# 51 · When registration closes

## 51. Registration closes when `AppServlet` is initialized, and a setting is copied when it is registered

`AppServlet.init` snapshots the routes and settings, and registration stays closed until `destroy`.
[Decision 34](034-contract-checked-against-code.md) closed it at `start()`, which `new JettyServer(app).start()` and external containers bypassed.

- **The servlet lifecycle is what all deployments share.**
  `App` counts live servlets, so two servers keep registration closed until both are gone.
  One lock covers the check and the snapshot, and only startup takes it.
- **The snapshot is a copy**, a package-private `Deployment`, so a restart builds a new table instead of changing one a draining request reads.
- **Every server module loads the servlet on startup**, since containers default to the first request.
  An external deployment uses `<load-on-startup>`.
- `stop()` works as [decision 34](034-contract-checked-against-code.md) promised, registration stays closed during the drain, and a failed start reopens it through `destroy`.
- **A setting is copied when registered.**
  `gzip`, `cors`, `securityHeaders`, and `staticFiles` copy their values, so a kept `Gzip` can no longer retune `minBytes` on a running server.
  A `TemplateRenderer` is not copied, since an interface has no general copy.

Rejected:

- A builder that freezes into an immutable `App`, a second API for a guarantee the snapshot already gives.
- A snapshot in the `AppServlet` constructor, which would close registration forever if a server failed before `init`.
