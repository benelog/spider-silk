---
type: 'llm'
---

PASS if the POST handler reads the body with the codec generated for the Notification interface (NotificationJson.CODEC, directly or through a constant holding it), so that the discriminator key chooses Email or Sms. FAIL if it reads the body with EmailJson.CODEC or SmsJson.CODEC, inspects the discriminator by hand to choose between them, or uses a hand-written JsonReader.
