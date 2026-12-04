---
description: 'A sealed Notification interface annotated @JsonBound beside @JsonbTypeInfo with an @JsonbSubtype per record, each record annotated @JsonBound, the body read with NotificationJson.CODEC, and the generic Page<T> codec built with PageJson.of(NotificationJson.CODEC), since a generic type has no CODEC constant.'
tags: [task]
max_turns: 30
timeout_seconds: 600
allowed_tools: [Read, Glob, Grep, Skill]
append_system_prompt: 'The user''s project is not available in this workspace. Where the request refers to existing code, assume it exists as described and reply with the complete code and build-file lines to add or change, rather than asking for the files.'
---

Our spider-silk app binds its JSON with @JsonBound and the generated codecs (DeckJson.CODEC and so on), and we already have `@JsonBound public record Page<T>(List<T> items, @Nullable String next)`. Now I need notifications: a sealed interface Notification with two records, Email(String to, String subject) and Sms(String phone, String text), and the JSON has to say which kind each one is. Add GET /api/notifications returning the Page<Notification> from NotificationService.page(cursor), where ?cursor= is optional, and POST /api/notifications that reads one notification, passes it to NotificationService.send(n), and answers 202. No Jackson.
