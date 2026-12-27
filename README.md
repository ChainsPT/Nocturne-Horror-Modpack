# Nocturne — Silent Hill × Amnesia Horror Mod & Shader Pack

**Nocturne** is a psychological horror experience for **Minecraft 26.4.1 (Fabric)** combining a custom gameplay mod (**Nocturne Core**) with a bespoke GLSL shader pack (**Nocturne Abyss**). Built around the oppressive atmosphere of *Silent Hill* and the sanity-driven survival tension of *Amnesia: The Dark Descent*, the mod and shader communicate in real time to drive dynamic lighting, fog density, flashlight failures, and psychological distortion.

---

## Key Features

### Nocturne Core (Fabric Mod)
* **Dynamic Tactical Flashlight & Batteries:** Toggleable beam (`Right-Click`) with ~10 minutes of battery life, low-battery electrical short-circuits, electromagnetic interference near hostiles, and an emergency **smack-to-revive** mechanic (`Right-Click` while malfunctioning). Recharge by holding an **Industrial Battery** in the opposite hand.
* **Silent Hill Pocket Radio:** Passive proximity detector that emits authentic analog static crackle from anywhere in your inventory whenever hostiles lurk within **28 blocks**—far beyond fog visibility.
* **Emergency Red Flares:** Strike (`Right-Click`) for 45 seconds of flickering crimson light, or throw (`Right-Click` again / `Shift + Right-Click`) down dark corridors and into the mist to illuminate the ground and repel creatures.
* **Amnesia-Style Sanity Engine (`TensionEngine`):** Darkness, hostile proximity, flashlight blackouts, and staring directly at anomalies erode sanity—triggering shader lens warp, heartbeat pulses, *Otherworld* metallic drones, and 3D directional hallucinations behind your back. Warm firelight and flares calm your mind.
* **Harsh Weather Mechanics:** Rain and storms extinguish exposed outdoor torches, forcing reliance on lanterns, flashlights, and flares.
* **Two Psychological Predators:**
  * **The Watcher:** Stalks silently from the fog edge, freezes when stared at, can EMP-blackout your flashlight into an ambush, and can be repelled with sustained light or avoided by crouching silently in darkness.
  * **The Hollow:** Blind predator that hunts strictly by sound (sprinting, jumping, loud Pocket Radio static) and frenzies in sudden blackouts, but recoils and burns away under bright beams and red flares.
* **Procedural Abandoned Ruins & Lore:** Automatically generates weathered **Ruined Fog Lighthouses**, **Abandoned Brennenburg Chapels**, and **Forgotten Watchpost Bunkers** stocked with survival supplies and **5 readable Field Notes**.
* **Custom Horror Audio & Dark Ambient Soundtrack:** Includes 10 custom sound effects and 5 original stereo dark-ambient music tracks that completely replace vanilla Minecraft music across menus, biomes, caves, and dimensions.
* **Automatic Survival Starter Kit:** Brand-new Survival worlds automatically equip you with a Tactical Flashlight, 2× Batteries, Pocket Radio (ON), 2× Emergency Flares, and Field Note #01.

### Nocturne Abyss v2.3 (Iris GLSL Shader Pack)
* **Real-Time Mod Bridge:** Reads `Nocturne Core` item IDs (`10001`–`10004`) and `playerMood` directly through Iris uniforms.
* **3D Dual-Cone Flashlight & Crimson Flare Lighting:** Accurate hand-side origin, wet specular reflections, subtle volumetric mist scattering, and short-circuit amber sparks.
* **Claustrophobic Layered Fog & Overcast Sky:** Seamless horizon fog with animated low-lying valley mist, silhouette lightning flashes, and configurable *Ash Drizzle* vs. *Cold Rain*.
* **Reactive Post-Processing:** ACES filmic tone mapping, texture clarity sharpening, *Amnesia* sanity edge warp, *Silent Hill* Otherworld rust shift, heartbeat vignette, and 35mm film grain.

---

## Requirements

* **Minecraft:** `26.4.1`
* **Mod Loader:** Fabric Loader `>= 0.20.1`
* **Java:** JDK / JRE `25`
* **Required Mods:**
  * [Fabric API](https://modrinth.com/mod/fabric-api) (for `26.4.1`)
  * [Sodium](https://modrinth.com/mod/sodium) (for `26.4`)
  * [Iris Shaders](https://modrinth.com/mod/iris) (for `26.4.1`)

---

## Installation (Players)

1. Install **Fabric Loader** for Minecraft `26.4.1`.
2. Download the latest release files from the **Releases** page:
   * `nocturnecore-1.0.0.jar`
   * `NocturneAbyss-v2.3.zip`
3. Place `nocturnecore-1.0.0.jar` alongside **Fabric API**, **Sodium**, and **Iris** inside `.minecraft/mods/`.
4. Place `NocturneAbyss-v2.3.zip` (or the extracted `NocturneAbyss` folder) inside `.minecraft/shaderpacks/`.
5. Launch Minecraft, open **Options → Video Settings → Shader Packs**, select **NocturneAbyss**, and click **Apply**.
6. Create a new **Survival** world to awaken in the fog with your starter kit.

---

## Commands (Testing & Debug)

| Command | Description |
| :--- | :--- |
| `/flashlight kit` | Grants the full horror survival kit (Flashlight, Batteries, Radio, Flares, Field Note #01) |
| `/flashlight give` | Grants 1× Tactical Flashlight and 4× Industrial Batteries |
| `/flashlight fail` | Forces an immediate electrical failure on your active flashlight |
| `/flashlight battery <0\|5\|15\|25\|50\|100>` | Sets the held flashlight's battery percentage |
| `/flashlight notes` | Grants all 5 lore Field Notes |
| `/nocturne panic <0.0-1.0>` | Locks sanity/panic tension for shader and audio testing |
| `/nocturne audio <0.0-1.0>` | Adjusts sanity audio volume (heartbeat, whispers, drone) |
| `/nocturne status` / `/nocturne reset` | Displays current tension or restores automatic mode |
| `/watcher spawn\|ambush\|status\|clear` | Spawns or manages **The Watcher** |
| `/hollow spawn\|frenzy\|status\|clear` | Spawns or manages **The Hollow** |
| `/structure spawn <lighthouse\|chapel\|bunker>` | Generates an abandoned ruin ahead of you (`/structure list` to list all) |

---

## Building From Source

1. Clone this repository and ensure **Eclipse Temurin JDK 25** is installed and on your `PATH`.
2. Run `build_mod.bat` (or `./gradlew build` on Linux/macOS).
3. The compiled mod JAR will be output to `build/libs/nocturnecore-1.0.0.jar`.
4. To test locally with VS Code, place the **Sodium** and **Iris** JARs in `run/mods/`, copy `shaderpack/NocturneAbyss` into `run/shaderpacks/`, and run `run_client.bat`.
5. Run `package_release.bat` to sync the shader pack and generate ready-to-upload release artifacts in `release/`.

---

## Repository Structure

```text
├── src/                        # Nocturne Core Fabric mod source, textures, recipes & custom OGG audio
├── shaderpack/NocturneAbyss/   # Nocturne Abyss GLSL horror shader pack
├── run_client.bat              # Launch Minecraft 26.4.1 dev client
├── build_mod.bat               # Compile mod JAR
├── package_release.bat         # Sync shader + build release JAR & shader ZIP into release/
├── build.gradle                # Fabric Loom Gradle configuration
└── gradle.properties           # Minecraft / Fabric / Mod version properties
```

---

## Credits & License

* **Author:** Antonino Santos
* **License:** CC0-1.0 (see [LICENSE](LICENSE))
