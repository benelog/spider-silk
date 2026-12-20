# 54 · Nullness in the signatures

## 54. Every published package is `@NullMarked`, and NullAway checks it at compile time

Every published package carries JSpecify's `@NullMarked`, so nullability is in signatures rather than Javadoc, and NullAway fails the build when they disagree with the code.

- `org.jspecify:jspecify` is an `api` dependency of every published module, and holds annotations only, so no reflection.
- NullAway runs through the existing Error Prone setup, JSpecify mode, error severity, on published main sources.
  Tests pass null on purpose, and `example-flashcard` is an application, so neither is checked.
- **The annotations record earlier contracts.**
  - `BeforeFilter.handle` returns `@Nullable WebResponse`, while `Handler`, `AfterFilter`, and `ResponseFilter` return non-null, per [decision 53](053-consistent-api-contracts-before-1-0.md).
  - `@Nullable` returns: `WebRequest`'s `OrNull` reads, `header`, `contentType`, `queryString`, `cookie`, `sessionAttr`, `flashed`, `errorMessage`, plus `WebResponse.header`, `Json.optObject`, `Json.optArray`, `RequestCompletion.failure`, `UploadedFile.contentType`, `WebSocketFactory.create`.
  - `@Nullable` values: `setSessionAttr` and `flash` (null removes the key), `Json.put` and `Json.add` (null writes JSON `null`).
  - A template model is `Map<String, @Nullable Object>`, because [decision 50](050-what-immutable-response-is-immutable-about.md) keeps null values.
  - Server settings `host` and `multipart` accept null, and `jetty()`, `tomcat()`, `undertow()` return `@Nullable` before `start()`.
- **A default is never null.**
  `param(name, default)`, parser forms with a default, and `Json.optString(key, default)` take and return non-null, since `paramOrNull`, `queryParamOrNull`, and `formParamOrNull` already cover the optional case.
- **The Servlet API was checked by hand**, since it is unannotated and NullAway treats it as non-null.
  - `getHeader`, `getContentType`, `getQueryString`, and `Part.getContentType` answer null.
  - `Part.getSubmittedFileName` can too, but `UploadedFile` exists only for named parts, so `fileName()` is non-null.
  - `threadPool`, `executor`, `baseDir`, and `SseStream.id` now reject null, like `contextPath` and `stopTimeout`.
