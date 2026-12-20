# 89 · A form that fails validation

## 89. A refused form answers its page again under 422, and the rule stays in the service

The manual and the example show the flow a server-rendered form needs, with nothing added to core.

- **The rule is the service's.**
  `DeckService` refuses a blank or over-long deck name with an exception type of the example's own, so the form, the rename form, and the JSON API are held to one rule.
- **The handler that can show the form catches it.**
  It answers the same template with the message and the values as typed, under 422 Unprocessable Content, and a success redirects.
  An `exception(...)` handler answers the same exception with 422 for every other route.
- **A field the handler checks is read with a default.**
  `formParam(name)` answers 400 as `text/plain` for an absent field, which a browser never sends for a text input, and passes a blank one, so it is not the check.

Rejected: a `Validator`, a result type, or a binding of form fields in core, for [decision 8](008-jsoncodec-seam.md)'s reason.
Rejected: redirecting a refused form with its values in flash, which puts what the visitor typed into the session for one request.
