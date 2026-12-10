---
type: 'llm'
---

PASS if the code the reply gives registers no exception handler for Exception, RuntimeException, or Throwable, and leaves the uncaught 500 to the status page. Mentioning such a handler only to say it is not needed still passes. FAIL if the code registers one.
