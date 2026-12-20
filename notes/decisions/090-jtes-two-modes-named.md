# 90 · jte's two modes, named

## 90. `JteTemplates.directory(path)` and `JteTemplates.precompiled()`, beside the constructors

jte's development and production modes are named by static factories, as [decision 71](071-second-pass-over-first-reader-guesses.md) named `StaticFiles.classpath(root)` and `StaticFiles.directory(path)`, so an application picks a mode without importing a jte type.
The constructors stay.

- **What the factories replace.**
  `new JteTemplates(new DirectoryCodeResolver(path))` and `new JteTemplates(TemplateEngine.createPrecompiled(ContentType.Html))` took three jte imports, and the second restated the `ContentType.Html` that `JteTemplates` fixes for its other constructors.
- **`precompiled()` takes jte's default package**, `gg.jte.generated.precompiled`.
  - `spiderSilk { jte() }`, the Maven parent, and the benchmark all leave `generate()` at that package.
  - A build that names another package hands `new JteTemplates(engine)` an engine of its own.
- **A missing class says what writes it.**
  - jte reports only "Failed to load deck.jte", with the class name hidden in the cause.
  - The renderer from `precompiled()` rethrows the same exception type, naming the class and the build step that writes it.
  - Nothing can fail earlier, since the template names are known only at render time, and a package lookup as a resource fails in a native image.
- **`directory(path)` reads the root at render time**, as `StaticFiles.directory` does.
  jte's own not-found message already names the absolute path it tried, which is what a wrong working directory needs.

Rejected: a `JteTemplates.classpath(root)` factory beside `new JteTemplates(root)`.
The constructor is the shape `FreeMarkerTemplates`, `HandlebarsTemplates`, and `ThymeleafTemplates` share, the classpath mode is already the `App` default, and a second spelling of it would split the documentation.
