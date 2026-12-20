# 17–20 · Structural

## 17. Split `spider-silk-test`

The harness is its own module, so core's jar carries no test code, and core's tests consume it like anyone else.
The arrow runs core's *test* source set → the harness → core's *main* source set, so it is not circular.
