# 13–16 · Introspection, routing index, streaming, threads

## 14. Router indexing

Routes are bucketed by method and first literal segment, and a lookup merges candidates **by registration index**.
The tie-break is unchanged from the full scan: `/study/today` registered before `/study/{mode}` still wins.
