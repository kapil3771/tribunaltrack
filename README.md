# TribunalTrack

TribunalTrack is a desktop case-management prototype for India's Motor Accident Claims Tribunals (MACT). It follows claims from registration through forms, hearings, compensation, and post-award tracking.

## Download

Download the Windows x64 `.exe` or the macOS `.dmg` for Apple Silicon or Intel. Each installer bundles the Java runtime and connects to the hosted API. Sign in with an account issued by the deployment administrator. [Desktop releases](https://github.com/kapil3771/tribunaltrack/releases)

Build local installers or publish a tagged release using the [desktop build guide](docs/desktop-builds.md).

## What it does

- Register claims and manage stakeholders, vehicles, and insurance policies.
- Track case deadlines, forms, notices, and hearings.
- Record compensation, awards, and disbursements.
- Manage case documents and trace activity through an audit log.

## How it runs

```mermaid
flowchart LR
    Desktop[JavaFX desktop app] -->|HTTPS| API[Spring Boot API on Render]
    API --> DB[PostgreSQL on Neon]
```

Flyway manages database migrations. The Render configuration is in `render.yaml`. [Hosted API health](https://tribunaltrack-api.onrender.com/actuator/health)

## Run the desktop app from source

With JDK 17 installed, run the Gradle wrapper from `frontend/`.

```sh
./gradlew run
```

On Windows, run `gradlew.bat run`. Open **Server settings…** on the sign-in screen and enter `https://tribunaltrack-api.onrender.com` to connect to the hosted API. [Desktop workflow guide](docs/desktop-workflow.md)

## Team

| Team member | Contribution |
| --- | --- |
| [Kapil Pravin Marathe (@kapil3771)](https://github.com/kapil3771) | Spring Boot backend |
| [@rohitaoswal](https://github.com/rohitaoswal) | JavaFX desktop frontend |
| [@Mahima1485](https://github.com/Mahima1485) | Desktop builds |
