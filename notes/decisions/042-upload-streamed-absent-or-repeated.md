# 42 · An upload the handler need not hold, and one it need not have

## 42. `inputStream()` and `writeTo(Path)`, an absent upload as null, and `files(name)`

`inputStream()` and `writeTo(path)` hand an upload over without holding it in memory, as `bytes()` and `asText()` do.

- **`writeTo` is `Part.write`**, so a container that buffered the upload to disk moves the file.
  - The content can therefore be written only once.
  - The path is made absolute first, because `Part.write` resolves a relative name against the container's multipart location.
    Each server module's acceptance test checks this.
- **`fileOrNull(name)` answers null for an absent upload**, since there is no default file to pass.
  It joins `cookie`, `queryParam`, `formParam`, and `flashed`, and `file(name)` answers 400.
- **A part counts only with a submitted file name.**
  A browser sends an untouched file input as an empty part, and text fields are parts too.
  `file(name)` therefore answers 400 where it used to hand back an empty file, the mismatch [decision 34](034-contract-checked-against-code.md) describes.
- **`files(name)` is empty when nothing was sent**, like `params(name)`, and `file(name)` stays the first file.
- `TestRequest` keeps parts as a list, and its stub `write` makes `writeTo` testable without a server, as [decision 20](020-testrequest-and-no-mock-library.md) asks.

Rejected: `Optional<UploadedFile>`, which would be the only `Optional` in the API.
