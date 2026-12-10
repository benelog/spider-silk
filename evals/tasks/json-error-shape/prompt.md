---
description: 'One status-page handler that reads req.errorStatus(), registered for every error status in a loop, with no catch-all exception handler.'
tags: [task]
max_turns: 30
timeout_seconds: 600
allowed_tools: [Read, Glob, Grep, Skill]
append_system_prompt: 'The user''s project is not available in this workspace. Where the request refers to existing code, assume it exists as described and reply with the complete code and build-file lines to add or change, rather than asking for the files.'
---

my spider silk app is a JSON API, but its errors come back as plain text. make every error answer {"status": <code>, "message": <text>} instead: unknown paths, wrong methods, missing parameters, and uncaught exceptions alike.
