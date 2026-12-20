# 35 · The argument order of a body

## 35. The content type first, on every body that takes one

`bytes` takes the content type first, as `stream` does, so every body that takes a content type takes it first.
The two are the same answer, held or streamed, and opposite orders made a reader of one guess the other wrong.

- `stream` could not move, because its lambda reads as a block only as the last argument.
- No deprecated overload was kept: `bytes(byte[], String)` beside `bytes(String, byte[])` is the ambiguity being removed.
- Every call site breaks as a compile error whose fix the error shows.
- It is taken before 1.0 for the reason [decision 34](034-contract-checked-against-code.md) gives, that the cost only grows.
