# MultiKey Client (Minecraft 1.21.11 - Fabric)

Client-side Fabric mod for Minecraft 1.21.11 that binds single keys or modifier combos to multiple legitimate vanilla and modded client `KeyBinding` actions, organized into switchable local profiles with a dark GUI.

## Option A: Build Locally (JDK 21 + Gradle 9.2.1)

1. Extract this ZIP archive.
2. Install **JDK 21** (e.g., Eclipse Temurin) and **Gradle 9.2.1+**.
3. Open a terminal inside the extracted `multikey-client` folder and run:
   ```bash
   gradle wrapper --gradle-version 9.2.1
   ./gradlew build
   ```
   On Windows:
   ```bat
   gradle wrapper --gradle-version 9.2.1
   gradlew.bat build
   ```
4. Grab the compiled, Fabric-remapped mod JAR from:
   `build/libs/multikey-client-1.0.0.jar`

## Option B: Build in the Cloud with GitHub Actions (No Local Java Needed)

1. Create a new GitHub repository and upload the extracted contents of this ZIP (including `.github/workflows/build.yml`).
2. Open the repository's **Actions** tab and click **Build MultiKey Client JAR** (or trigger it with **Run workflow**).
3. Wait ~1-2 minutes for the build to finish, then download **`multikey-client-1.21.11-jar`** from the **Artifacts** section.

## Installation

1. Install **Fabric Loader (>=0.18.4)** for Minecraft **1.21.11**.
2. Place `multikey-client-1.0.0.jar` and **Fabric API (`0.141.7+1.21.11`)** into `.minecraft/mods/`.
3. In-game, press **`K`** or run **`/multikey`** to open the configuration screen.
