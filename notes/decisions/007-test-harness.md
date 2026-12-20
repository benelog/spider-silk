# 7. Test harness

`WebTest.test(app, client -> ...)` returns the JDK's raw `HttpResponse`, so the project keeps its own assertion library.
