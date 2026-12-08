# Opensource Statistics Web UI

Frontend application for **Opensource Statistics**, built with **Vue 3**, **TypeScript**, **Vite**, **Pinia**, and **Chart.js**, and integrated with the Quarkus backend via **Quarkus Quinoa**.

## Structure

- `src/views/`: Dashboard views (`ContributionsView.vue`, `MembersView.vue`, `ProjectsView.vue`, `OrgProjectsView.vue`, `StatsView.vue`)
- `src/components/`: Reusable UI components (`AppHeader.vue`, `ChartDoughnut.vue`, `ChartStackedBar.vue`, `MemberEditModal.vue`, `ProjectTable.vue`)
- `src/composables/useTheme.ts`: Light/dark theme state persisted in `localStorage`
- `src/services/api.ts`: Typed REST client for `/v1/*` endpoints
- `src/types/api.ts`: TypeScript API models

## Development

When running the full application with `./mvnw quarkus:dev` from the repository root, Quarkus Quinoa automatically manages the Vite dev server, forwards UI requests to Vite, and lets Quarkus handle `/v1` and `/q` directly on `http://localhost:8081`.

To run the frontend standalone for UI-only checks (without backend `/v1` API calls):

```bash
npm install
npm run dev
```

## Build & Preview

```bash
npm run build
npm run preview
```

Production builds are also triggered automatically by Quinoa during `./mvnw package`.
