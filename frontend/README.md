# TribunalTrack Desktop (JavaFX)

The TribunalTrack desktop client is a JavaFX app for Windows, macOS and Linux.
Users connect to a shared TribunalTrack API over HTTPS. See the [shared deployment
guide](../docs/SHARED_DEPLOYMENT.md) for server setup and stakeholder onboarding.

```
TribunalTrack Desktop → HTTPS → Spring Boot API → PostgreSQL
```

## Stack

| | |
|---|---|
| UI | JavaFX 17 (controls, graphics, fxml) |
| Language | Java 17 |
| Build | Gradle (wrapper, Gradle 9.5.1) |
| HTTP | JDK `java.net.http.HttpClient` |
| JSON | Jackson (`jackson-databind`, `jackson-datatype-jsr310`) |
| Tests | JUnit 5 |
| Packaging | JDK `jpackage` |

This project is **isolated** from the Spring Boot backend: it has its own Gradle build and
wrapper under `frontend/` and does not touch backend sources, migrations or configuration.

## Configuration

Select **Server settings…** on the sign-in screen and enter the HTTPS address provided
by your administrator. The app remembers the address for the current OS user. For
local development, the default server address is `http://localhost:8081`. Native
installers built by the packaging tasks default to the hosted API at
`https://tribunaltrack-api.onrender.com`; pass
`-PapiBaseUrl=https://your-server` when packaging to change that.

Launch configuration takes precedence over the saved address. The app checks
`TRIBUNALTRACK_API_BASE_URL` first, then `-Dtribunaltrack.api.baseUrl=...`. The
packaged default can also be changed at runtime with
`-Dtribunaltrack.api.defaultBaseUrl=...`.

## Run (development)

```bash
cd frontend
./gradlew run            # macOS / Linux
gradlew.bat run          # Windows
```

From the repository root, run `SERVER_PORT=8081 ./scripts/run-local.sh` first. It
provisions the local `admin` demo account.

## Sign in

Use the account provided by your administrator. If you received a one-time code,
select **Activate account…** first. The local development launcher provisions a demo
administrator.

## Authenticated contract

| Purpose | Endpoint | Body / notes |
|---|---|---|
| Login | `POST /api/v1/auth/login` | `{ "username", "password" }` → `TokenResponse` |
| Refresh | `POST /api/v1/auth/refresh` | `{ "refreshToken" }` → `TokenResponse` |
| Logout | `POST /api/v1/auth/logout` | `{ "refreshToken" }` (Bearer) → `204` |

`TokenResponse` fields: `accessToken`, `tokenType`, `accessExpiresAt`, `refreshToken`,
`refreshExpiresAt`. The client reads the access-token claims (`sub`, `uid`, `role`,
`perms`) for display and routing; the backend remains the authority for verification.

Errors follow RFC 7807 (`application/problem+json`) and are surfaced in the UI.

## Build & test

```bash
cd frontend
./gradlew build          # compile + unit tests + distribution
./gradlew test           # unit tests only
```

## Package a self-contained application with jpackage

`jpackage` (bundled with JDK 17+) produces a native application that includes the required
Java runtime and the JavaFX jars. Run **Desktop packages** in GitHub Actions to build a
Windows `.exe` installer, macOS `.dmg` installers (Apple Silicon and Intel) and a Linux
application archive.

`jpackage` cannot cross-compile, so build each installer on its target OS.

### macOS — .dmg installer

```bash
cd frontend
./gradlew jpackage -PjpackageType=dmg
```

Result: `frontend/build/jpackage/TribunalTrack-1.0.0.dmg`. Open the DMG and drag
**TribunalTrack** to Applications. The task uses `packaging/TribunalTrack.icns`.

The generated app is ad-hoc signed, not notarized. If macOS quarantines a downloaded
copy, open it once with right-click **Open**, or run:

```bash
xattr -dr com.apple.quarantine /Applications/TribunalTrack.app
```

Production distribution should use a Developer ID certificate and notarization.

### Windows — double-clickable application

Run on Windows with JDK 17 (or later) on `PATH`:

```bat
cd frontend
gradlew.bat jpackage
```

Result: `frontend\build\jpackage\TribunalTrack\TribunalTrack.exe` — a self-contained
application image. Share the entire `TribunalTrack` folder as a ZIP. After extraction,
double-click `TribunalTrack.exe`.

### Windows — installer

An installer `.exe` additionally requires [WiX Toolset 3.x](https://github.com/wixtoolset/wix3/releases)
(`candle.exe` / `light.exe` on `PATH`). Then:

```bat
gradlew.bat jpackage -PjpackageType=exe
```

Result: `frontend\build\jpackage\TribunalTrack-1.0.0.exe`.

### macOS / Linux application image

Run on the target OS with a JDK matching the CPU architecture.

```bash
./gradlew jpackage
```

On macOS, `./gradlew jpackage` produces `build/jpackage/TribunalTrack.app`.

```bash
ditto -c -k --sequesterRsrc --keepParent build/jpackage/TribunalTrack.app TribunalTrack-macos.zip
```

On Linux, run `build/jpackage/TribunalTrack/bin/TribunalTrack` from a graphical desktop.
The packaged runtime uses the host's graphical libraries, including GTK 3.

```bash
tar -czf TribunalTrack-linux.tar.gz -C build/jpackage TribunalTrack
```

## Project layout

```
frontend/
  build.gradle                 Gradle build + jpackage task
  src/main/java/com/tribunaltrack/desktop/
    Launcher.java              process entry point (classpath-safe)
    TribunalTrackApp.java      JavaFX Application + top-level navigation
    config/AppConfig.java      base URL + API prefix
    api/                       ApiClient, ApiException, ProblemDetail
    api/auth/                  AuthApi + auth DTOs
    auth/                      AuthService, Session, Jwt, AuthenticatedUser
    ui/                        LoginController, ShellController, ControllerFactory, Navigator
  src/main/resources/com/tribunaltrack/desktop/
    ui/login.fxml, ui/shell.fxml
    css/app.css
  src/test/java/...            unit tests (JWT parsing, RFC 7807 parsing)
```
