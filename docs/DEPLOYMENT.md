# Deploy PollPulse to Railway

This guide deploys PollPulse to Railway using GitHub Actions. The app runs in
one container built from the repository's root `Dockerfile`.

## 1. Create the Railway services

1. Create a Railway project.
2. Add a PostgreSQL database service to the project.
3. Add an empty service for the PollPulse app.
4. Do not connect the app service to the GitHub repository. GitHub Actions will
   deploy it using the Railway CLI.

## 2. Configure app service variables

Open the app service's **Variables** tab and add:

| Variable | Value |
| --- | --- |
| `DB_URL` | `jdbc:postgresql://${{Postgres.PGHOST}}:${{Postgres.PGPORT}}/${{Postgres.PGDATABASE}}` |
| `DB_USERNAME` | `${{Postgres.PGUSER}}` |
| `DB_PASSWORD` | `${{Postgres.PGPASSWORD}}` |
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `MONITOR_USER` | `monitor` |
| `MONITOR_PASSWORD` | Choose a strong, unique monitoring password |
| `SEED_DEMO_USERS` | `true` for the first deployment only |
| `SEED_PASSWORD` | Choose a strong password for the initial demo accounts |
| `JAVA_TOOL_OPTIONS` | `-XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k` |

In these examples, `Postgres` is the database service name. Replace it with
the exact database service name shown in your project. Check the exact
variable names in the database service's **Variables** tab; use its `PGHOST`,
`PGPORT`, `PGDATABASE`, `PGUSER`, and `PGPASSWORD` values. Build `DB_URL` in
JDBC format using the private network host as shown above. Do not use a
`postgres://` URL.

Do not set `PORT`; Railway provides it. After the demo accounts have been
created on the first successful deployment, change `SEED_DEMO_USERS` to
`false` and remove or securely rotate `SEED_PASSWORD`.

## 3. Add a public domain

In the app service, open **Settings**, then **Networking**, and generate a
public domain. It should look like
`https://<your-service>.up.railway.app`. Keep this URL for `APP_URL` below.

## 4. Create a Railway project token

Open the Railway project's **Settings → Tokens** and create a project token
for the **production** environment. Keep the token private. The GitHub
workflow passes it to the Railway CLI through the `RAILWAY_TOKEN` environment
variable; do not put it in a command or commit it to the repository.

## 5. Find the Railway IDs

- Find the **project ID** in the project settings or the project URL.
- Find the app **service ID** in the app service settings or its service
  details. Make sure it is the empty app service, not the PostgreSQL service.

## 6. Add GitHub Actions secrets

In the GitHub repository, open **Settings → Secrets and variables → Actions**
and add these repository secrets:

| Secret | Value |
| --- | --- |
| `RAILWAY_TOKEN` | The production project token |
| `RAILWAY_PROJECT_ID` | The Railway project ID |
| `RAILWAY_SERVICE_ID` | The PollPulse app service ID |
| `APP_URL` | The generated public domain, including `https://` |

These are the only GitHub Actions secrets needed for deployment. On pushes to
`main`, the workflow verifies the project, deploys to the production
environment, and checks that `/actuator/health` returns HTTP 200. You can also
start it from the repository's **Actions** tab with **Run workflow**.

Prometheus and Grafana are configured for local use with Docker Compose only;
they do not run on Railway.

## 7. Test a deployment manually

Before the first release, you can test the deployment from your laptop. From
the repository root:

```sh
npm install -g @railway/cli@5.2.0
railway login
railway link
railway up
```

During `railway link`, select the project, production environment, and app
service. When the deployment finishes, open the public domain and confirm the
login page loads.

## Notes and troubleshooting

- The free plan has a small monthly credit and 0.5 GB RAM. Watch the project's
  **Usage** page.
- Idle services can sleep. The first request after a pause may be slow because
  Spring Boot has to start.
- Login sessions and the login lockout counter live in memory, so they reset
  when the service restarts.
- The scheduled election job does not run while the service sleeps.
- If the app does not become healthy, check that `DB_URL` is a JDBC URL with
  the private database host and the correct database name. Check all database
  variable references against the database service's **Variables** tab.
- Railway's health check uses `/actuator/health` and allows 300 seconds. A slow cold
  start can take several minutes; inspect the health-check and deploy logs if
  it times out.
- The deployment workflow pins Railway CLI version `5.2.0` in
  `.github/workflows/deploy.yml`. If CLI behavior causes deployment problems,
  check the build and deploy logs and update the pinned version deliberately.
- For build output and runtime failures, open the app service's deployment in
  Railway and read its **Build Logs** and **Deploy Logs**.
