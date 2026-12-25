# Code quality with SonarQube and JaCoCo

The backend is analysed with the Sonar Java analyzer and JaCoCo coverage. Both
run through Maven, so no build changes are required.

## What is analysed

- Bugs
- Code smells
- Security hotspots
- Vulnerabilities
- Duplicated code (CPD)
- Test coverage from JaCoCo

Configuration lives in `backend/pom.xml` under `<properties>` (SonarScanner for
Maven does not read `sonar-project.properties`):

| Setting | Purpose |
|---------|---------|
| `sonar.projectKey` / `sonar.projectName` | SonarQube project identity |
| `sonar.exclusions` | generated/irrelevant files (`target`, generated code, `package-info`) |
| `sonar.coverage.exclusions` | configuration, DTOs, entities, application class |
| `sonar.cpd.exclusions` | data and exception classes excluded from duplication checks |
| `sonar.coverage.jacoco.xmlReportPaths` | JaCoCo XML report |
| `sonar.junit.reportPaths` | Surefire test reports |

## 1. Start a local SonarQube

Docker Desktop or another Docker runtime is required:

```powershell
docker run -d --name sonarqube -p 9000:9000 sonarqube:lts-community
```

Wait until http://localhost:9000 is available, then sign in with the default
`admin` / `admin` credentials and change the password when prompted.

Alternative: use an existing SonarQube server and point `SONAR_HOST_URL` at it.
A native (non-Docker) install of SonarQube Server 2026.1 LTA needs JDK 21 or 25.
It uses the embedded H2 database by default, which is fine for local
evaluation (not production). Production installs need PostgreSQL, Oracle, or
Microsoft SQL Server; Docker or SonarCloud is simpler.

### Option B: SonarCloud (no Docker)

Use this when Docker is unavailable. SonarCloud is free for public repos.

1. Sign in at https://sonarcloud.io with GitHub.
2. **+ > Analyze new project**, import this repository, and use the free plan.
3. Copy the **organization key** and the **project key** SonarCloud shows.
4. **My Account > Security > Generate Tokens** and copy the token.
5. In the project, open **Administration > Analysis Method** and turn off
   **Automatic Analysis** if it is enabled (SonarQube Cloud rejects Maven
   scanner uploads while automatic analysis is on).
6. Run from `backend/`, passing the organization and unique project key
   (this overrides the key in `pom.xml`):

```powershell
$env:SONAR_HOST_URL = "https://sonarcloud.io"
$env:SONAR_TOKEN    = "<generated-token>"

.\mvnw.cmd clean verify
.\mvnw.cmd sonar:sonar `
  "-Dsonar.organization=<organization-key>" `
  "-Dsonar.projectKey=<sonarcloud-project-key>"
```

If the repository is private, use Option A (local server) or a paid SonarCloud
plan. Do not paste the token into `pom.xml`.

## 2. Create the project and a token

1. In SonarQube: **Projects > Create Project > Manually**.
2. Project key: `contact-management-backend` (must match
   `sonar.projectKey`).
3. **My Account > Security > Generate Tokens**, then copy the token.

Never commit the token. Export it in the current shell only:

```powershell
$env:SONAR_HOST_URL = "http://localhost:9000"
$env:SONAR_TOKEN    = "<generated-token>"
```

The Sonar scanner reads `SONAR_HOST_URL` and `SONAR_TOKEN` from the environment.

## 3. Build, test, coverage and analysis

From `backend/`:

```powershell
# Tests + JaCoCo XML/HTML in target/site/jacoco
.\mvnw.cmd clean verify

# Upload analysis to SonarQube
.\mvnw.cmd sonar:sonar
```

Or in a single invocation:

```powershell
.\mvnw.cmd clean verify sonar:sonar
```

The coverage report is written to:

- `target/site/jacoco/jacoco.xml` (consumed by Sonar)
- `target/site/jacoco/index.html` (human-readable)

## 4. Inspect results

Open the project in SonarQube and review **Overview**, **Issues**, **Security
Hotspots**, **Measures > Coverage** and **Measures > Duplications**.

Quality gate failures do not block the local command by default
(`sonar.qualitygate.wait=false` in `pom.xml`). Set it to `true` in `pom.xml`
(or pass `-Dsonar.qualitygate.wait=true`) when CI should fail on a failed gate.

## 5. Stop or remove the local server

```powershell
docker stop sonarqube
docker rm sonarqube
```

## Notes

- Tokens are only supplied through `SONAR_TOKEN`; do not add them to
  `pom.xml`, `.env`, or source control.
- Coverage excludes data-only/config classes so the metric reflects behaviour.
- JaCoCo's agent is attached through `prepare-agent`; no test changes needed.
