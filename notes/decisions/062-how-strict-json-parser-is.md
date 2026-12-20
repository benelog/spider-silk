# 62 · How strict the JSON parser is

## 62. The parser accepts RFC 8259 and nothing more, and whole-number checks read the token's digits

- **The grammar is the parser's, not the JDK's.**
  Number syntax, raw control characters in strings, JSON whitespace, and hex digits are checked by the parser, because `Double.parseDouble`, `Character.isWhitespace`, and `Character.digit` accept more than JSON does.
- **A decimal token keeps its text beside the double.**
  `asLong` converts the text exactly with `BigDecimal.longValueExact`, and `asDouble` stays the approximate reading.
- **An integer past the range of a long is kept the same way.**
  It is still a number, so `asDouble` reads it and only `asLong` refuses it.
- **A parsed number is written back as its text.**
  The parser already held the text to the grammar, and the double lost the digits `asLong` reads, so a tree passed through unchanged sends what it received.
- **A type mismatch names the kind it found, not the value.**
  `bodyJson(reader)` sends the message as the 400's body, so quoting an object or an array echoed the client's data back.
  A short scalar is still quoted, a long string is named by its kind, and a long number by its first 32 characters.

Rejected: a lenient mode, because a body another JSON implementation rejects should not reach a handler.
Rejected: storing every decimal as a `BigDecimal`, which makes every parse and every `asDouble` pay for what only `asLong` needs.
