# 13–16 · Introspection, routing index, streaming, threads

## 16. Virtual threads

Virtual threads are documented, not wrapped.

Rejected: a `virtualThreads()` method.
It would hide two lines of the server's API behind a name.
The choice is the application's: it pays off only when handlers block, and a blocking native call takes the benefit back.
Since Java 25 became the floor ([decision 79](079-java-release.md)), `synchronized` around the blocking call no longer does.
