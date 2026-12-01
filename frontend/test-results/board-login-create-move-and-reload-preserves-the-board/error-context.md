# Instructions

- Following Playwright test failed.
- Explain why, be concise, respect Playwright best practices.
- Provide a snippet of code with the fix, if possible.

# Test info

- Name: board.spec.ts >> login, create, move, and reload preserves the board
- Location: e2e\board.spec.ts:2:1

# Error details

```
AggregateError: apiRequestContext.post: connect ECONNREFUSED ::1:8080
connect ECONNREFUSED 127.0.0.1:8080
Call log:
  - → POST http://localhost:8080/api/auth/register
    - user-agent: Playwright/1.65.1 (x64; windows 10.0) node/26.12
    - accept: */*
    - accept-encoding: gzip,deflate,br
    - content-type: application/json
    - content-length: 106

```