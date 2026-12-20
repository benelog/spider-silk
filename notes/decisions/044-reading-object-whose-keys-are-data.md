# 44 · Reading an object whose keys are data

## 44. `JsonObject` iterates as members, rather than handing out a `Map`

`JsonObject` is `Iterable<Map.Entry<String, JsonValue>>` with `size()` and `keys()`, mirroring `JsonArray`.
With only `has` and `get`, an object whose keys are data could not be read.

- **`optObject` and `optArray` answer `null`**, where the primitive `opt*` forms take a default.
  A container has no literal default, and an empty one would claim the member was present.
- **`isString()`, `isNumber()`, and `isBoolean()` join `isNull()`**, so a value is not told apart by catching `JsonException`.
  `instanceof` covers objects and arrays.
- The parser needed no change, since `LinkedHashMap` already kept document order.

Rejected: `members()` returning a `Map`.
`Map.copyOf` loses order, the backing map exposes state, and a copy typed `Map` promises neither order nor immutability.
