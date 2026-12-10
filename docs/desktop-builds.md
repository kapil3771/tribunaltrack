# Build the desktop installers

The JavaFX desktop app uses JDK 17 and the Gradle wrapper in `frontend/`. The installers bundle the Java runtime and set `https://tribunaltrack-api.onrender.com` as the default server.

## Build locally

Use the target operating system and a JDK that matches the target CPU. The Windows installer requires WiX Toolset 3.x with `candle.exe` and `light.exe` on `PATH`.

On Windows x64, run this from `frontend/` in PowerShell.

```powershell
.\gradlew.bat test jpackage -PjpackageType=exe
```

On macOS, run this from `frontend/` using an Apple Silicon or Intel JDK for the corresponding installer.

```sh
./gradlew test jpackage -PjpackageType=dmg
```

Find the installer under `frontend/build/jpackage/`. Its version comes from `frontend/build.gradle`. To package the client for a different deployment, add `-PapiBaseUrl=https://your-server.example`.

## Publish a tagged release

1. Set the desktop version in `frontend/build.gradle` and push a matching `desktop-vX.Y.Z` tag on the intended commit.
2. In **Actions → Desktop packages**, confirm the Windows x64, macOS Apple Silicon, and macOS Intel jobs all pass. Find the run ID after `/actions/runs/` in the run URL.
3. In **Actions → Publish desktop release**, run the workflow from `main` and enter that number in `build_run_id`. The workflow checks that the build matches the tag, verifies the installers, and attaches them to the release.
4. Confirm the release page lists the platform-specific files. [TribunalTrack releases](https://github.com/kapil3771/tribunaltrack/releases)

| Platform | Release asset suffix |
| --- | --- |
| Windows x64 | `-windows-x64.exe` |
| macOS Apple Silicon | `-macos-arm64.dmg` |
| macOS Intel | `-macos-x64.dmg` |

## Verify an installer

On macOS, use `hdiutil verify` on the disk image. On each target system, install and launch the app, confirm the sign-in screen opens, and check the deployment address under **Server settings…**. Use a provisioned test account when checking sign-in. [Desktop workflow guide](desktop-workflow.md)
