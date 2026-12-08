# Opensource Statistics Web UI

Frontend application for **Opensource Statistics**, built with **Vue 3**, **TypeScript**, **Vite**, **Pinia**, and **Chart.js**, and integrated with the Quarkus backend via **Quarkus Quinoa**.

## Structure

- `src/views/`: Dashboard views (`ContributionsView.vue`, `MembersView.vue`, `ProjectsView.vue`, `OrgProjectsView.vue`, `StatsView.vue`)
- `src/components/`: Reusable UI components (`AppHeader.vue`, `ChartDoughnut.vue`, `ChartStackedBar.vue`, `MemberEditModal.vue`, `ProjectTable.vue`)
- `src/composables/useTheme.ts`: Light/dark theme state persisted in `localStorage`
- `src/services/api.ts`: Typed REST client for `/v1/*` endpoints
- `src/types/api.ts`: TypeScript API models

## Development

When running the full application with `./mvnw quarkus:dev` from the repository root, Quarkus Quinoa automatically manages the Vite dev server and serves both the UI and the API at `http://localhost:8081`.

To run the frontend standalone (with the Quarkus backend running on port `8081`):

```bash
npm install
npm run dev
```

`vite.config.ts` proxies `/v1` requests to `http://localhost:8081`.

## Build & Preview

```bash
npm run build
npm run preview
```

Production builds are also triggered automatically by Quinoa during `./mvnw package`.
