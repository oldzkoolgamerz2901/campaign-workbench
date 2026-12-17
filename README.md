# Campaign Workbench

A laptop workspace for a DM to discover campaign Markdown, write cards, prepare and play sessions, and share selected cards with paired tablets. The Angular frontend uses a Kotlin/Spring backend and PostgreSQL. Independent campaign directories own external Markdown.

## Reading map

Start with the row for your task. For development or repository changes, read [AGENTS.md](AGENTS.md) for the required approval checkpoint.

| Task | Read |
| --- | --- |
| First checkout or runtime versions | [Prerequisites and first setup](#prerequisites-and-first-setup) · [Runtime versions](docs/runtime-baseline.md) |
| Start or stop the existing development app | [Development](#development) |
| Run a test or diagnose startup | [Developer checks](#developer-checks) |
| Diagnose tablet connectivity or player assets | [Sharing gateway troubleshooting](#sharing-gateway-troubleshooting) |
| Reset the development database with owner authorization | [Optional development database reset](#optional-development-database-reset) |
| Use a workspace | [Library](docs/user-guide.md#library) · [Write](docs/user-guide.md#write) · [Prepare](docs/user-guide.md#prepare) · [Play](docs/user-guide.md#play) · [Share](docs/user-guide.md#share) · [Transfer and recovery](docs/user-guide.md#transfer-and-recovery) |
| Check approved behavior or scope for a change | [Product specification](docs/product-specification.md) · [Implementation plan](docs/implementation-plan.md) |
| Check evidence or remaining limits | [Formal verification](docs/verification.md) |
| Revisit an earlier decision or scope future work | [History](docs/history/README.md) · [Future work](docs/future-work.md) |

## Prerequisites and first setup

Use the exact versions in [the runtime baseline](docs/runtime-baseline.md) and [version catalog](docs/versions.toml). Start Docker Desktop. Java 25, Node 26.12.0 and npm 11.20.0 must be available; runtime installation is not automated.

Create `.env` from `.env.example` with a unique local database password. The initial setup generated a private, ignored `.env` on this machine. Keep it out of Git. Do not use the example password.

```sh
cd frontend
npm ci
npx playwright install chromium
cd ..
./scripts/check-setup.sh
```

The setup check generates the ignored Angular client from live Spring OpenAPI, checks versions, builds and tests both applications, and runs Chromium against isolated PostgreSQL and backend services. See [Full integration checks](#full-integration-checks) for ports and cleanup. Regenerate the client on a fresh checkout and after API changes.

## Development

With Docker Desktop running and the first setup completed, start everything with:

```sh
cd backend
./gradlew dev
```

In IntelliJ, open the repository root and link `backend/build.gradle.kts` as a Gradle project. Select the shared **Campaign Workbench** run configuration and click Run, or run **application → dev** in the Gradle panel. Ensure IntelliJ's environment can find `docker`, `node`, and `npm` on `PATH`.

The task loads `.env`, starts/waits for PostgreSQL, starts Spring, generates the API client from its live OpenAPI contract, builds the compiled player application, then starts Angular for the DM. Open **http://127.0.0.1:4200** when the console prints `[dev] Ready`. Logs have service prefixes. Ports 8080 and 4200 must be available; existing unrelated processes are never terminated to free them.

Press Ctrl-C or IntelliJ's Stop button to stop the owned backend/frontend processes. Startup failures also clean up owned processes. PostgreSQL remains running and its data is preserved; stop it separately from the repository root with `docker compose stop database`.

Run-configuration/environment variables override `.env`. The launcher accepts `KEY=value`, optional `export`, quoted values, and comments; it treats values as data and does not execute shell commands or expand variables. Missing configuration/dependencies produce startup errors. Initial dependency installation remains `npm ci` in `frontend/`. Backend-only development remains available through `scripts/backend-dev.sh` with PostgreSQL already running; ordinary `bootRun` is unchanged.

## Developer checks

Choose checks that exercise the task. The [implementation plan](docs/implementation-plan.md) records developer evidence for completed increments.

- **Backend.** From `backend/`, run `./gradlew test bootJar`. Select a specific suite with `test --tests <class>`.
- **Frontend.** After generating the client, run `npm run check:versions`, `npm test` and `npm run build` from `frontend/`. Run `npm run build:player` for the separate tablet application.
- **Startup lifecycle.** From `backend/`, run `./gradlew checkDevStartup` for startup, cancellation, failure cleanup or database retention. It uses the isolated `campaign-workbench-startup-check` Compose project on database port 55433 and application ports 8080/4200, then stops the isolated database.
- **Chromium and API integration.** Use the [full integration check](#full-integration-checks). The frontend `test:e2e` command expects an isolated backend on port 18080.

### Full integration checks

From the repository root, run `./scripts/check-setup.sh`. Ports 4200, 55432 and 18080 must be free. If a separate development frontend uses 4200, run `WORKBENCH_CHECK_FRONTEND_PORT=4201 ./scripts/check-setup.sh`. The script starts its own backend and PostgreSQL and stops its services afterward. It keeps its isolated database volume. Backend integration tests also create temporary PostgreSQL containers through Testcontainers.

<a id="local-gateway-foundation-g1"></a>

## Sharing gateway troubleshooting

The DM API and PostgreSQL stay private. The player listener starts disabled. In Share, select the campaign, enable sharing and choose the correct LAN address. See [pairing and player workflows](docs/user-guide.md#share).

To inspect gateway status from the laptop, use `curl -fsS http://127.0.0.1:8080/api/gateway`. On the tablet's trusted Wi-Fi, open `http://<laptop-LAN-IP>:8081/player-api/readiness` and look for `{"status":"ready"}`. Local binding and tablet reachability are separate checks. LAN HTTP is unencrypted.

- The player listener defaults to `0.0.0.0:8081`. Its settings are `workbench.gateway.address` and `workbench.gateway.port`.
- Switching campaigns closes admission and drains active requests before selection changes. The default `workbench.gateway.drain-timeout-ms` is 5000. If the drain fails, wait for the remaining requests and retry. A changed LAN address or port may require re-pairing.
- For backend-only development, generate the client and run `npm run build:player` from `frontend/`. If the backend working directory is outside the root, set `workbench.gateway.player-assets` to the absolute path of `frontend/dist/player/browser`. Spring needs the completed player asset manifest for pairing readiness.

## Optional development database reset

A reset destroys records in the targeted development database. Tests use isolated databases. Obtain explicit owner authorization for that operation, stop the development launcher, and inspect the target before executing these commands from this repository:

```sh
docker volume inspect campaign-workbench_postgres-data
docker compose -p campaign-workbench down
docker volume rm campaign-workbench_postgres-data
docker compose -p campaign-workbench up -d --wait database
```

The volume name follows the explicit Compose project `campaign-workbench` and declared `postgres-data` volume. Verify its Compose labels match that project/volume; stop if they differ or the volume is used by another project. Do not use `docker volume prune`, wildcard deletion or another project's volume. This removes application database records (including Writing recovery); campaign directories, downloaded files and other volumes are outside reset scope. Flyway recreates the schema on the next backend start.

<details>
<summary>Earlier section links (preserved for existing references)</summary>
- <a id="campaign-source-library"></a> [Campaign source library](docs/history/readme-2026-10-24.md#campaign-source-library)
- <a id="manual-writing-and-card-previews"></a> [Manual writing and card previews](docs/history/readme-2026-10-24.md#manual-writing-and-card-previews)
- <a id="writing-recovery"></a> [Writing recovery](docs/history/readme-2026-10-24.md#writing-recovery)
- <a id="session-preparation-and-reading"></a> [Session preparation and reading](docs/history/readme-2026-10-24.md#session-preparation-and-reading)
- <a id="design-and-evidence"></a> [Design and evidence](docs/history/readme-2026-10-24.md#design-and-evidence)
- <a id="player-identity-and-pairing-backend-g2"></a> [Player identity and pairing backend (G2)](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/README.md#player-identity-and-pairing-backend-g2)
- <a id="share-tab-and-tablet-onboarding-g31"></a> [Share tab and tablet onboarding (G3.1)](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/README.md#share-tab-and-tablet-onboarding-g31)
- <a id="frozen-card-distribution-and-tablet-reading-g32"></a> [Frozen card distribution and tablet reading (G3.2)](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/README.md#frozen-card-distribution-and-tablet-reading-g32)
- <a id="inventory-lifecycle-and-recovery-g33"></a> [Inventory lifecycle and recovery (G3.3)](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/README.md#inventory-lifecycle-and-recovery-g33)
- <a id="collection-organization-g34"></a> [Collection organization (G3.4)](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/README.md#collection-organization-g34)
- <a id="direct-manipulation-g35"></a> [Direct manipulation (G3.5)](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/README.md#direct-manipulation-g35)

[Earlier release notes and pairing API examples](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/README.md).

</details>
