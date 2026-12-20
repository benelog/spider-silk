# 73 · The template model is a value, not a map

## 73. A template takes an immutable `Model`, and a `Map` comes out only at the engine's edge

`WebResponse.template(name, model)` takes a `Model`, and no API takes a model as a `Map` any longer.
A handler that built or passed a map had two ways to write one model, and a `HashMap` it kept writing to could still change before the copy was taken.

- **`Model` is an immutable value.**
  - `Model.of(...)` builds it, with [decision 71](071-second-pass-over-first-reader-guesses.md)'s rules for null values and keys.
  - `model.with(key, value)` answers a new model, for an entry added under a condition.
  - Equality is by entries, so a test compares a `Template` body with `equals`.
- **`TemplateRenderer` takes the `Model` too.**
  - `model.asMap()` is the one place a `Map` comes out, at the edge where a renderer hands it to an engine.
  - It is public, because the FreeMarker, Handlebars, and Thymeleaf renderers live in other packages.
- **jte-models needs nothing from core.**
  - `JteModel.render()` answers the page as a string, so `WebResponse.html(templates.deck(deck).render())` sends it.
  - The page then renders inside the handler, before the after-route filters, and `App.templates(...)` is not involved.

Rejected: keeping `template(name, Map)` beside `template(name, Model)`, which leaves the two ways to write a model.
Rejected: a `template(JteModel)` in core, which would tie core's API to a jte extension for what `html(...)` already does.
