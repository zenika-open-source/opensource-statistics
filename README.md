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
- `quarkus.quinoa.ignored-path-prefixes=/v1,/q`
- `quarkus.quinoa.dev-server.direct-forwarding=true`
- `quarkus.quinoa.dev-server.websocket=false`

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
- Authenticate to Google Cloud using **Workload Identity / Application Default Credentials (ADC)** instead of a static service account JSON key:
  - For local development, log in with the Google Cloud CLI:
    ```bash
    gcloud auth application-default login
    ```
    Quarkus Google Cloud Services (`quarkus-google-cloud-firestore`) automatically uses ADC when no static key is configured.
  - For CI/CD (e.g., GitHub Actions), use **Workload Identity Federation** to obtain short-lived credentials without storing service account JSON keys.
  - Alternatively, you can use the Quarkus dev service for Firestore locally without connecting to GCP by setting `%dev.quarkus.google.cloud.firestore.devservice.enabled=true` in `src/main/resources/application.properties`.
- Run the application with `quarkus dev` if you have the Quarkus CLI installed, or `./mvnw quarkus:dev`. Quinoa automatically starts the Vite dev server and serves both the UI and API at `http://localhost:8081`.
- For standalone frontend development, you can also run `npm install && npm run dev` in `src/main/webui` (Vite proxies `/v1` requests to `http://localhost:8081`).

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

Then run the container on port `8081` (which serves both the UI and the `/v1` API), mounting your local Application Default Credentials (ADC) file so the container authenticates to Firestore without a static service account JSON key:

```bash
docker run -it --rm \
  -p 8081:8081 \
  --env-file .env \
  -v ~/.config/gcloud/application_default_credentials.json:/tmp/keys/adc.json:ro \
  -e GOOGLE_APPLICATION_CREDENTIALS=/tmp/keys/adc.json \
  zoss-dashboard
```

Alternatively, you can mount a Workload Identity Federation (WIF) credential configuration file in the same way. When running on Cloud Run or GKE, the container authenticates automatically via **Workload Identity** / ADC without mounting any credential file.

The dashboard is then available at `http://localhost:8081`.

## ⛅ Deploy on Cloud Run

This project can be deployed on [Cloud Run](https://cloud.google.com/run) using an attached service identity (**Workload Identity** / ADC, no static JSON key or secret mount required). Ensure the target service account has the required Firestore permissions (e.g., `roles/datastore.user`), then deploy with:

```bash
gcloud run deploy zenika-opensource-statistics \
  --source . \
  --region $GOOGLE_CLOUD_LOCATION \
  --project $GOOGLE_CLOUD_PROJECT_ID \
  --service-account=<SERVICE_ACCOUNT_EMAIL> \
  --allow-unauthenticated \
  --memory 1Gi \
  --max-instances 1
```

## ☸️ Deploy on GKE & CI/CD (Workload Identity)

- **GKE**: Configure [Workload Identity Federation for GKE](https://cloud.google.com/kubernetes-engine/docs/how-to/workload-identity) by annotating your Kubernetes `ServiceAccount` with `iam.gke.io/gcp-service-account: <SERVICE_ACCOUNT_EMAIL>` (and granting `roles/iam.workloadIdentityUser`), so pods authenticate to Firestore via ADC without mounting any JSON key.
- **GitHub Actions (CI/CD)**: Authenticate using [`google-github-actions/auth`](https://github.com/google-github-actions/auth) with `workload_identity_provider` and `id-token: write` permissions to obtain short-lived credentials without storing service account JSON keys:

  ```yaml
  permissions:
    contents: read
    id-token: write

  steps:
    - uses: google-github-actions/auth@v2
      with:
        workload_identity_provider: projects/<PROJECT_NUMBER>/locations/global/workloadIdentityPools/<POOL_ID>/providers/<PROVIDER_ID>
        service_account: <SERVICE_ACCOUNT_EMAIL>
  ```

## ✨ Contribute

Anyone can contribute to this project. For the moment, please add your question or propose something in [a new issue](https://github.com/zenika-open-source/opensource-statistics/issues).

![with love by zenika](https://img.shields.io/badge/With%20%E2%9D%A4%EF%B8%8F%20by-Zenika-b51432.svg?link=https://oss.zenika.com)
