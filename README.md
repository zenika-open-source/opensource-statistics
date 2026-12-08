# Opensource Statistics 📊

![GitHub Release](https://img.shields.io/github/v/release/zenika-open-source/opensource-statistics)
![Quarkus](https://img.shields.io/badge/Quarkus-3.39.4-4695EB?logo=quarkus)
![Java](https://img.shields.io/badge/Java-25-ED8B00?logo=openjdk&logoColor=white)
![Quarkus Quinoa](https://img.shields.io/badge/Quarkus%20Quinoa-2.9.2-4695EB?logo=quarkus)
![Vue.js](https://img.shields.io/badge/Vue.js-3.5-4FC08D?logo=vuedotjs&logoColor=white)
![TypeScript](https://img.shields.io/badge/TypeScript-6.0-3178C6?logo=typescript&logoColor=white)
[![Plumber Score](https://score.getplumber.io/github.com/zenika-open-source/opensource-statistics.svg)](https://score.getplumber.io/github.com/zenika-open-source/opensource-statistics)

The objective of this project is to highlight an organization's members for their open source contributions.

To do this, data is scanned from both **GitHub** and **GitLab** and saved in a database (GCP Firestore).
Data is used to find and list projects maintained or forked by organization members, as well as their open source contributions.

The tracked organization is configurable in the application settings.

## 🗄️ Tech Stack

Using:
- [Quarkus](https://quarkus.io/) for the REST API and scheduled data synchronization
- [Quarkus Quinoa](https://docs.quarkiverse.io/quarkus-quinoa/dev/) to build and serve the frontend SPA alongside the backend on a single port (`8081`)
- [Vue 3](https://vuejs.org/), [TypeScript](https://www.typescriptlang.org/), [Vite](https://vite.dev/), [Pinia](https://pinia.vuejs.org/), and [Chart.js](https://www.chartjs.org/) for the web UI
- [Firestore](https://docs.quarkiverse.io/quarkus-google-cloud-services/) to store members, projects, and contributions
- [GitHub Actions](https://github.com/features/actions) for CI/CD

## 🌐 API

All REST endpoints are exposed under `/v1` on port `8081` (OpenAPI/Swagger UI is also available via Quarkus):
- `/v1/dashboard/config` (`GET`): Dashboard configuration (organization name, display name, sync button visibility, last execution date)
- `/v1/members/all` (`GET`), `/v1/members/{memberId}` (`GET`, `PUT`): Read and update organization members stored in Firestore
- `/v1/contributions/` (`GET`), `/v1/contributions/all` (`GET`), `/v1/contributions/year/{year}` (`GET`), `/v1/contributions/member/{memberId}` (`GET`): Read contributions from Firestore
- `/v1/projects/all` (`GET`), `/v1/projects/{memberId}` (`GET`), `/v1/projects/organization` (`GET`): Read member and organization projects from Firestore
- `/v1/workflow/*` (`POST`): Trigger data synchronization workflows (`members/save`, `forked-projects/save`, `personal-projects/save`, `organization-projects/save`, `stats/save/{year}`, `stats/save/{githubMember}/{year}`, `sync`)
- `/v1/github/*` (`GET`): Query GitHub organization, user, project, and contribution data
- `/v1/gitlab/*` (`GET`): Query GitLab user and project data

## 🎨 UI

The web interface is built with Vue 3 + TypeScript (`src/main/webui`) and served by Quarkus Quinoa:
- Access the dashboard at `http://localhost:8081`
- Features views for **Contributions**, **Members** (including member editing), **Member Projects**, **Organization Projects**, and **Statistics** (with Chart.js visualizations)
- Supports **Light** and **Dark** themes (toggled from the header and persisted in `localStorage`)

Quinoa is configured in `src/main/resources/application.properties`:
- `quarkus.quinoa.package-manager=npm`
- `quarkus.quinoa.package-manager-install=true`
- `quarkus.quinoa.package-manager-install.node-version=25.9.0`
- `quarkus.quinoa.enable-spa-routing=true`
- `quarkus.quinoa.spa-routing.ignored-path-prefixes=/v1,/q`

![zenika-open-source-dashboard](./docs/images/zenika-open-source-dashboard.png)

## 🕒 Scheduled Synchronization

The application automatically synchronizes data from GitHub and GitLab using scheduled tasks configured in Quarkus:

- **Data Synchronization Schedule (`DataSyncSchedule.java`)**:
  - **Configuration**: `datasync.cron` property in `application.properties` (defaults to every Monday at 1:00 PM `Europe/Paris`: `0 0 13 ? * MON`).
  - **Development Mode**: Configured to run every 10 minutes (`0 0/10 * * * ?`).

## 📝 Local Setup

- You need a GitHub token you can generate on [this page](https://github.com/settings/tokens).
- You need a GitLab token you can generate on [this page](https://gitlab.com/-/profile/personal_access_tokens).
- Create a `.env` file based on the `.env-example` file and set the `github.token` and `gitlab.token` variables.
- Create a `.gcloud-conf.json` file in the root of the project containing your Google Cloud service account key. This is required for the application to authenticate with GCP services.
- **Set the `GOOGLE_APPLICATION_CREDENTIALS` environment variable** to point to your key file. This is crucial for authentication in your local environment.
  ```bash
  export GOOGLE_APPLICATION_CREDENTIALS=$(pwd)/.gcloud-conf.json
  ```
- Run the application with `quarkus dev` if you have the Quarkus CLI installed, or `./mvnw quarkus:dev`. Quinoa automatically starts the Vite dev server and serves both the UI and API at `http://localhost:8081`.
- For standalone frontend development, you can also run `npm install && npm run dev` in `src/main/webui` (Vite proxies `/v1` requests to `http://localhost:8081`).
- You can use the Quarkus dev service for Firestore by enabling `quarkus.google.cloud.firestore.devservice.enabled` in `application.properties`.

## ☕ Build

```bash
./mvnw package
```

Quinoa automatically installs Node/npm (configured at version `25.9.0`) and builds the Vue 3 + TypeScript bundle during the Maven package phase.

## 🐳 Docker

Start by building the image:

```bash
docker build -t zoss-dashboard .
```

Then run the container mapping host port `8080` to Quarkus HTTP port `8081` (which serves both the UI and the `/v1` API) and mounting the credentials:

```bash
docker run -it --rm \
  -p 8080:8081 \
  -v "$(pwd)/.gcloud-conf.json:/etc/gcp/creds.json:ro" \
  --env-file .env \
  -e GOOGLE_APPLICATION_CREDENTIALS=/etc/gcp/creds.json \
  zoss-dashboard
```

The dashboard is then available at `http://localhost:8080`.

## ⛅ Deploy on Cloud Run

This project can be deployed on [Cloud Run](https://cloud.google.com/run) with this command:

```bash
  gcloud run deploy zenika-opensource-statistics \
   --source . \
   --region $GOOGLE_CLOUD_LOCATION \
   --project $GOOGLE_CLOUD_PROJECT_ID \
   --allow-unauthenticated \
   --memory 1Gi \
   --max-instances 1
```

## ✨ Contribute

Anyone can contribute to this project. For the moment, please add your question or propose something in [a new issue](https://github.com/zenika-open-source/opensource-statistics/issues).

![with love by zenika](https://img.shields.io/badge/With%20%E2%9D%A4%EF%B8%8F%20by-Zenika-b51432.svg?link=https://oss.zenika.com)
