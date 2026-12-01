# Frontend

Use Node 22 or later. Start the backend and configure its `CORS_ORIGINS` to include `http://localhost:3000`, then:

```sh
cd frontend
npm install
cp .env.example .env
npm run dev
```

Open http://localhost:3000. Registering or signing in opens the protected dashboard. `/ui-demo` shows the reusable UI components; their props are documented alongside the exports in `src/components/ui/index.tsx`.

The backend returns the refresh token in JSON and does not offer an HttpOnly cookie. The access token is held in memory, and the refresh token is stored in sessionStorage to restore a session after reload. Closing the tab clears it. JavaScript running on the page can read the token, including injected scripts. The backend revokes the refresh token on logout. A 401 on an authenticated request triggers one shared refresh attempt and one retry; unsuccessful refresh clears the session.

`src/api/schema.d.ts` is a temporary, hand-written subset matching the backend auth DTOs. To generate the full contract, start the backend on port 8080 and run `npm run generate:api`; it invokes `openapi-typescript` on `/v3/api-docs`. Check the generated diff into source control. The API URL is a Vite build-time value: set `VITE_API_URL` before `npm run build` or pass `--build-arg VITE_API_URL=https://api.example.com` to `docker build`. Configure the backend CORS origin for the frontend's actual origin.

Run `npm test` for Vitest and MSW tests. Run `npx playwright install chromium` and then `npm run test:e2e` with `docker compose up --build` running to exercise the board end to end.

## Reminders and calendar in the frontend

Open an application card to add, complete, or delete reminders. The Upcoming page groups open reminders by local time; the navigation badge counts overdue open reminders and refreshes every minute. Both pending reminders and reminders whose notifications were sent remain open until marked done or deleted.

Use **Paste email** on the board to review and edit a parsing suggestion before applying it. In **Settings**, choose the default follow-up interval and generate a private calendar subscription URL. The URL is displayed only when created; generating a new one invalidates the previous feed token. Copy it into your calendar app and treat it as a secret.
