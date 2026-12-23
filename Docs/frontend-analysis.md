# Jark Frontend Analysis

## Scope and source-material note

The paths named in the request are not present verbatim. The equivalent source material in this repository is:

- `Docs/Jark — Chat UI.html` — interactive visual prototype.
- `Docs/Design doc.md` — product and visual specification.
- `src/design/jark.avatar.json` — avatar-definition data.
- `TODO.md` — implementation phases and VXC-240 through VXC-243 scope.

This document is the Phase 1 analysis only. No application code was changed.

## 1. Technology stack

### Frontend

| Area | Current implementation |
| --- | --- |
| Framework | React `19.2.8` / React DOM `19.2.8` |
| Language | The running application is JavaScript/JSX. Empty TypeScript (`.ts`/`.tsx`) scaffolding exists and TypeScript is configured with strict mode. |
| Build tool | Vite `8.2.0`, `@vitejs/plugin-react` `6.0.4` |
| Package manager | npm, with committed `Frontend/package-lock.json` |
| Styling | Plain global CSS in `src/index.css` and component-page CSS in `src/App.css`; CSS nesting is already used. No CSS framework or CSS-module convention is configured. |
| State management | Local React state only in the starter `App.jsx`; no store, query client, reducer implementation, or persistence is currently active. |
| Routing | No router dependency or routing implementation. The only entry point is `src/main.jsx` → `src/App.jsx`. |
| Testing | No test runner is installed/configured. Empty test placeholders imply intended unit coverage, but `vitest`, Testing Library, and test scripts are absent. |
| Lint/format | ESLint `10.8.0` with recommended JavaScript, React Hooks, and React Refresh rules. It checks only `*.js` and `*.jsx`, not TypeScript. No formatter configuration is present. |

Frontend scripts are `npm run dev`, `npm run build`, `npm run lint`, and `npm run preview`. `tsconfig.json` is strict, includes JSX, supports JSON modules and `@/*`, but the Vite config does not mirror the alias. Therefore TypeScript cannot safely be made the active application source until lint/type-check tooling and alias resolution are completed.

### Backend relevant to the frontend

The backend is a Java 21, Spring Boot `3.3.2`, Maven modular monolith. It uses Spring MVC, Spring Security/JWT, JPA/Hibernate, Flyway, PostgreSQL, Docker, Spring AI, Qdrant, JavaParser, JGraphT, and MCP. Its test approach is JUnit 5 / Spring Boot Test / Mockito / Testcontainers; quality tooling includes Checkstyle and SpotBugs.

## 2. Structure and naming conventions

### Repository structure

```text
Frontend/
  public/                 static SVG assets
  src/
    app/                  intended application shell (currently empty)
    assets/               starter/Vite assets
    demo/                 intended demo fixtures/scenarios (currently empty)
    design/               intended shared design-system components (currently empty)
    events/               intended event reducer tests (currently empty)
    features/<area>/      intended page/feature modules (currently empty)
    lib/                  intended helpers/tests (currently empty)
    test/                 intended frontend test setup (currently empty)
    workflow/             intended workflow state machine tests (currently empty)
    App.jsx               active Vite starter component
    App.css, index.css    active starter styles
    main.jsx              active entry point
Backend/
  src/main/java/com/example/Jark/
    controller/           REST controllers
    dto/                  wire DTOs
    entity/               JPA persistence entities
    service/              application services
    agent/, evidence/, security/, repository/, config/, mcp/
  src/main/resources/     Spring configuration, Flyway migrations
  src/test/               JUnit tests and fixture repositories
Docs/                     product, design, technical documentation
```

### Observed frontend conventions

- Directories use lower-case feature names (`features/overview`, `features/investigate`) and components use PascalCase filenames (`Overview.tsx`, `JarkAvatar.tsx`).
- The intended shell is represented by empty `app/App.tsx`, `AppLayout.tsx`, `Header.tsx`, `Sidebar.tsx`, and `WorkflowRail.tsx` placeholders.
- Reusable primitives have corresponding empty PascalCase files in `design/` (`Button`, `Card`, `Badge`, `EmptyState`, etc.).
- Existing active code uses single quotes, no semicolons, two-space indentation, named React imports, and default export for `App`.
- There are no established hooks, service, or frontend type directories yet. The first implementation should introduce them deliberately and minimally rather than imply they already exist.

## 3. Existing UI and reusable foundations

There is no production Jark UI yet. The active interface is the unmodified Vite/React starter: a counter, Vite/React branding, and starter assets. It must be replaced rather than extended.

The empty `design/`, `app/`, `features/`, `demo/`, and workflow/test directories are useful as the planned project structure, but no component can yet be reused as implementation. Likewise, the current `index.css` tokens are starter tokens (purple accent, system font, light-first), conflicting with the Jark design spec (obsidian/neon-green, Inter/JetBrains Mono). No theme provider, semantic token layer, or real layout shell exists.

Assets that should not drive the new brand include the Vite/React images and purple starter favicon. The root avatar JSON is the authoritative avatar data source; the prototype's duplicated compact expression table is not.

## 4. Backend/API audit

### Implemented REST API surface

All responses use the `ApiResponse<T>` envelope (`success`, optional `message`, `data`, optional `errors`, `timestamp`, `correlationId`). Protected endpoints require `Authorization: Bearer <JWT>`.

| Capability | Existing endpoint(s) | Frontend applicability |
| --- | --- | --- |
| Authentication | `POST /api/v1/auth/register`, `POST /api/v1/auth/login` | Usable for Login/Register. `AuthResponse` returns access token, token type, user ID, username. |
| Repository registration | `POST /api/v1/repositories` | Usable for URL + branch connection. The request has `url` (must end in `.git`) and default `branch: main`; the server derives user ID from JWT. |
| Repository list/detail/delete | `GET /api/v1/repositories`, `GET /api/v1/repositories/{id}`, `DELETE /api/v1/repositories/{id}` | Usable once authentication/session handling is added. |
| Repository progress/status | `GET /api/v1/repositories/{id}/status` | Usable for polling status (`PENDING`, `CLONING`, `VALIDATING`, `READY`, `FAILED`) and basic detected technologies. |
| Approval | `POST /api/v1/approvals/approve`, `POST /api/v1/approvals/reject`, plus plan/user/investigation approval reads and mark-used | Real endpoint exists, but the frontend has no accessible REST endpoint to retrieve a plan or create a plan from a finding. Approval UI cannot be a complete real workflow yet. |

The repository status DTO provides repository name, status, Java/Spring detection, detected technologies, error message, and last-updated time. It does **not** expose module/file/class/LOC/dependency metrics, architecture graph, RAG readiness, detailed ingestion stages, or status streaming.

### Backend capabilities without exposed UI APIs

The backend has persistence entities and services for investigations, traces, findings/evidence, plans, remediations, executions, verification, rollback, reporting, AST/dependency/RAG queries, and agent work. However, no Spring controllers expose these services as frontend REST APIs. They are not callable by the browser today.

There is no `SseEmitter`, reactive `Flux`, `ServerSentEvent`, WebSocket controller, CORS configuration, or frontend `EventSource` usage in the repository. `TODO.md` calls for React with SSE in VXC-241 and VXC-243, but SSE is currently a backend gap.

### Configuration and environment variables

Backend runtime configuration includes `SPRING_PROFILES_ACTIVE`, `JARK_JWT_SECRET`, `JARK_JWT_EXPIRATION_SECONDS`, `JARK_WORKSPACE_DIR`, `JARK_QDRANT_ENABLED`, `JARK_QDRANT_HOST`, `JARK_QDRANT_GRPC_PORT`, `JARK_QDRANT_COLLECTION`, database variables (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD` in prod), and `JARK_MCP_ENABLED`. Docker Compose additionally reads PostgreSQL variables. There is no frontend `.env` convention, API base URL variable, Vite proxy, or CORS policy.

### What exists versus design requirements

| Requirement area | Status |
| --- | --- |
| Login / registration | Backend ready; UI empty. |
| Git URL repository connection and readiness polling | Backend ready in a basic form; UI empty. |
| Upload repository / GitHub OAuth | Not implemented. |
| Analysis stage progress, repository metrics, architecture, intelligence readiness | Partially supported internally; no frontend-ready data contract. |
| Chat/Q&A, investigations, trace, evidence, findings | Persisted/domain services exist; no browser API or stream. |
| Plans and approval | Approval endpoints exist; no plan retrieval/generation endpoint for UI. |
| Execution, diff, verification, repair, rollback, report/history/settings | Services/entities exist in places; no frontend endpoints/streams. |
| Real-time agent status | Not implemented. |

## 5. Prototype-to-project mapping

The prototype's `landing`, `scan`, `over`, `inv`, and `find` views should be reimplemented as React feature components, retaining their interaction intent rather than copying prototype DOM/CSS/JavaScript.

| Prototype screen | Phase 2 target files | Data strategy |
| --- | --- | --- |
| Landing / hero | `src/features/landing/Landing.tsx`, `src/design/JarkAvatar.tsx`, shared styles/tokens | Real route/CTA behavior. Avatar begins sleeping, wakes, then idles. |
| Repository connection | `src/features/connect/Connect.tsx`, repository service/types, auth/session boundary | Use real repository registration API for authenticated Git URLs. Upload/GitHub CTA must state unavailable until backend support exists. |
| Analysis progress (`scan`) | `src/features/analysis/Analysis.tsx`, repository service, workflow state | Poll real repository status. Show only states/data the API can attest to; do not simulate live analysis as real. |
| Overview (`over`) | `src/features/overview/Overview.tsx`, `src/design/{Card,Badge,Stepper,PathChip,ExpandableSection}.tsx` | Use real repository identity/status/technologies. Metrics, architecture, and findings use a typed demo source only where API data is absent, visibly marked `DEMO DATA`. |
| Investigate (`inv`) | `src/features/investigate/Investigate.tsx`, `src/workflow/`, typed service interface | Honest unavailable/demo chat until the investigation API/SSE contract is built; input focus drives listening and requests drive thinking. |
| Findings (`find`) | `src/features/findings/Findings.tsx`, `src/lib/` filter logic, demo fixture/service | Typed demo findings with persistent `DEMO DATA` treatment until a findings endpoint exists; filters and removable module chip work locally. |
| Plans / approval | `src/features/plans/Plans.tsx`, `src/features/approval/Approval.tsx` | Explicit unavailable state for plan data; wire approve/reject only after an actual selected plan is available through an API. |
| Execution / verification | `src/features/execution/Execution.tsx`, `src/features/verification/Verification.tsx`, `src/features/diff/*` | Proper in-progress/unavailable states; no fake execution or verification. |
| Reports / history / settings | existing corresponding feature files, shared `EmptyState` / `UnavailablePanel` | Honest empty or in-progress views, with only real API links when available. |
| App shell / navigation | `src/app/{App,AppLayout,Header,Sidebar,WorkflowRail,NotFound}.tsx` | Hash or dependency-free route state initially, unless React Router is added deliberately. |

The avatar component must import the root avatar JSON through a copied/relocated asset or an appropriate Vite-supported import path. It must map named animations to expression names from the JSON at runtime; geometry, blink intervals, body dimensions, colors, and animation sequences must not be duplicated as hard-coded expression values.

## 6. Gaps, risks, and conflicts

1. **Source-path mismatch:** the requested `docs/frontend-spec/*` files do not exist. The repository equivalents above were used. Phase 2 should preserve the original sources and may create a frontend-local copy/asset only when the build needs it.
2. **Starter app versus intended TypeScript architecture:** `.tsx` placeholders and strict TypeScript config coexist with a JavaScript-only entry point and JavaScript-only ESLint coverage. Migrating must be a deliberate foundation commit, including type checking and test tooling, not a silent mixture of two apps.
3. **No router:** nine product navigation targets require a routing decision. A tiny dependency-free route layer is possible, but URL-addressable pages, browser back/forward, and NotFound behavior are stronger with React Router; adding it is justified only if accepted as the first dependency.
4. **No test runner:** empty `*.test.ts(x)` files cannot run. Vitest and React Testing Library (plus jsdom) are necessary to meet the required component/flow tests in a Vite project.
5. **API contract gap:** most high-value screens have database/services but no controllers, DTOs, SSE, or CORS support. The UI cannot honestly claim that simulated trace, finding, plan, execution, or verification content is live.
6. **Approval API is incomplete from the browser's perspective:** it requires `planId` and `userId`, but no plan query endpoint is exposed. A real approval workflow must wait for a plan endpoint and authenticated session context.
7. **CORS/dev integration:** Vite runs separately from Spring Boot; there is no proxy/CORS configuration. Choose a `VITE_API_BASE_URL` plus backend CORS policy or an explicit Vite proxy before real API integration.
8. **Theme conflict:** existing purple, light-first starter tokens do not meet the spec. Replace them with semantic light/dark tokens, defaulting to dark, rather than overwrite color literals throughout components.
9. **Fonts:** the design specifies Inter and JetBrains Mono, while the request additionally calls for a display heading font. No font assets/import policy exists. Prefer a system-safe display/sans/mono stack initially or obtain a project-approved font source; avoid remote font loading without product approval/privacy consideration.
10. **Avatar import and motion:** JSON has 28 detailed expressions and 25 named animations. Animation needs runtime validation/fallbacks, one `requestAnimationFrame` loop, timers/listeners cleaned up on unmount, and `prefers-reduced-motion` behavior. The data has a placeholder `name: Unknown`, so component branding must use the product name rather than mutate data.
11. **Accessibility:** the prototype relies on visual motion and some disabled controls. Production must expose text status, proper disabled behavior, labels, focus management, live regions, keyboard navigation, resilient reduced-motion behavior, and AA contrast in both themes.
12. **Responsive scope:** the design explicitly limits mobile to monitoring workflows; it should not imitate a desktop IDE. Secondary panels need collapse/reflow rules.
13. **No committed frontend CI/format policy:** lint currently does not inspect TypeScript and build does not run `tsc --noEmit`; add appropriate scripts/configuration in the first foundation commit.
14. **Do not stage a fake demo as production:** `DEMO DATA` needs to stay visible in every demo-backed metrics, architecture, finding, chat, or trace surface. Generated changes must never use a verified status without API-backed verification evidence.

## 7. Proposed Phase 2 implementation plan

Each numbered item is a small, independently reviewable commit. After each: run the relevant frontend lint, type check, tests, and production build; fix failures before continuing. No unrelated backend changes are included.

1. **`chore(frontend): establish the typed app foundation`**
   - Replace the Vite starter entry with the intended `src/app` shell and retain only needed assets.
   - Make TypeScript the active source convention, add type-aware lint coverage and an explicit `typecheck` script.
   - Add the smallest justified test stack (Vitest, jsdom, React Testing Library) and make the existing empty test locations meaningful.
   - Decide routing: use React Router for URL-addressable product screens, or document/use a minimal dependency-free router if a dependency cannot be justified.
   - Add `VITE_API_BASE_URL` documentation and a typed HTTP client with auth/error handling, without hard-coded hostnames or secrets.

2. **`feat(frontend): add Jark theme, shell, and reusable primitives`**
   - Replace starter CSS with semantic dark-first/light-theme tokens, typography stacks, responsive layout, accessible focus rules, and 44px controls.
   - Implement the existing `design/` primitives (Button, Card, Badge, EmptyState, Skeleton, Tabs, Toast, Tooltip, ConfirmDialog, UnavailablePanel, etc.) and `app` shell components.
   - Implement all primary navigation targets, with status-based availability and honest empty/in-progress content.

3. **`feat(frontend): build the data-driven Jark avatar`**
   - Import `src/design/jark.avatar.json` as data and implement `JarkAvatar` with a typed state API.
   - Support sleeping → waking → idle, input listening, request thinking, curious/happy/working states, cursor-follow eyes, breathing/head drift, and smooth interpolation.
   - Respect reduced motion and clean all animation frames, timeouts, and pointer listeners. Add unit tests for state/animation selection and reduced-motion behavior.

4. **`feat(frontend): deliver landing and authenticated repository connection`**
   - Build the landing/hero and Connect flow around real login/register and repository registration APIs.
   - Add accessible auth/session handling and real loading/error outcomes.
   - Make unsupported GitHub OAuth/upload actions clearly unavailable rather than simulate them.

5. **`feat(frontend): show repository analysis and overview`**
   - Poll the real repository-status endpoint and display only its truthful progression/results.
   - Build overview cards, intelligence status, architecture flow, evidence-tree/status-ladder treatment using a typed repository dashboard interface.
   - Provide conspicuous `DEMO DATA` labels for metrics/architecture/findings that the API cannot yet supply.

6. **`feat(frontend): add investigate and findings workflows`**
   - Implement the accessible investigate composer, starter prompts, chat/status surfaces, avatar state integration, finding cards, severity filters, removable module chip, and no-results recovery.
   - Keep agent responses/traces behind typed service interfaces; render unavailable or demo content honestly until backend endpoints/SSE exist.
   - Add tests for filter logic and the primary landing → connect → analysis → overview flow.

7. **`feat(frontend): complete workflow navigation states`**
   - Build Plans, Approval, Execution, Diff, Verification, Reports, History, and Settings as useful, responsive states.
   - Wire only real approval reads/actions where a real selected plan and authenticated user exist; otherwise use an actionable unavailable state.
   - Never display a generated/DEMO result as verified.

8. **`test(frontend): harden quality and accessibility`**
   - Add tests for avatar state logic, filters, main flow, demo honesty labels, keyboard behavior, and reduced motion.
   - Run lint, type check, unit tests, and production build. Record any remaining backend-contract work separately rather than masking it in the UI.

## Backend work required for fully real Phase 2 screens

To replace demo/unavailable states, the backend needs versioned frontend DTOs/controllers for repository dashboard metrics/architecture/intelligence states; investigations/messages/traces; findings/evidence; plans; execution/diffs; verification/repair/rollback; reports/history/settings. It also needs authenticated SSE endpoints (or another documented stream transport), reconnection semantics, authorization checks, and CORS/proxy support. Those changes are outside the current frontend-only Phase 2 authorization unless separately approved.
