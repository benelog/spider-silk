---
description: 'A before-filter that resolves the caller and stores it with req.attributes().set, a handler that reads it with req.attributes().get under a type, and a TestRequest.attribute test, with no raw().setAttribute.'
tags: [task]
max_turns: 30
timeout_seconds: 600
allowed_tools: [Read, Glob, Grep, Skill]
append_system_prompt: 'The user''s project is not available in this workspace. Where the request refers to existing code, assume it exists as described and reply with the complete code and build-file lines to add or change, rather than asking for the files.'
---

in my spider silk app every route under /api needs the caller: a filter should look up the X-Api-Key header with ApiKeys.owner(key), which returns an Account record or null, and answer 401 when it is null. then GET /api/whoami returns the account's name as text, without looking the key up a second time. also show a unit test for the whoami handler that does not start a server.
