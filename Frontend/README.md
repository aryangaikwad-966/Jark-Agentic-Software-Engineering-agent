# Jark Frontend

React + TypeScript + Vite single-page app for the Jark agentic engineering workflow:
connect a repository, watch analysis, run investigations with live SSE traces, review
findings/plans/approvals, execute approved remediations in the IDE-like workspace, and
generate lifecycle reports.

## Scripts

- `npm run dev` — Vite dev server (default http://localhost:5173)
- `npm run build` — production build to `dist/`
- `npm run lint` — ESLint (js/ts/tsx)
- `npm run typecheck` — `tsc --noEmit`
- `npm test` — Vitest unit tests (`src/**/*.test.*`)
- `npm run test:e2e` — Playwright E2E flows A–G (`e2e/`, mocked backend API)
- `npm run test:e2e:ui` — Playwright UI mode

## Configuration

- `VITE_API_BASE_URL` — backend base URL (default `http://localhost:8080`)
- Auth token is stored in `localStorage` as `jark.accessToken` after login; it is sent only
  in the `Authorization` header, including for SSE streams (fetch-based reader).

## Structure

- `src/app` — shell, routing (hash-based), layout
- `src/features` — landing, connect, analysis, overview, investigate, findings, plans,
  execution, reports
- `src/lib` — API client (`api.ts`), types, status helpers
- `src/design` — JarkAvatar and UI primitives
- `e2e/` — Playwright specs + in-memory backend mock (`mockApi.ts`)
