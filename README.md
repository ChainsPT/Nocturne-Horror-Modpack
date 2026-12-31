# NOCTURNE — Psychological Horror Modpack & Core Mod

**Nocturne** is a standalone psychological horror overhaul for **Minecraft 26.4.1 (Fabric)** inspired by *Silent Hill* and *Amnesia: The Dark Descent*. Built around a custom Java mod (**Nocturne Core v3.3**), original procedural sound design, dark world corruption, 19 explorable ruins and megastructures, a full playable survival campaign, and real-time shader integration.

---

## Core Features

### Psychological Bestiary (6 Anomalies, 1 Mini-Boss & 1 Final Boss)
* **The Watcher:** Freezes when stared at directly; burns back under direct flashlight beams or flares, and forgets crouched players hiding in complete darkness.
* **The Hollow:** Blind, sound-driven predator that hunts sprinting, jumping, and loud Pocket Radio static.
* **The Mimic:** Disguises itself as a motionless pale *"Lost Survivor"* in the fog; reveals its true form with a distorted shriek if you approach too closely or turn your back.
* **The Shade:** Shadow-bound stalker that snuffs out nearby torches to plunge hallways into darkness; freezes and dissolves under direct flashlight or flare light.
* **The Crawler:** Pale subterranean predator haunting caves, mines, crypts, and catacombs; driven back by lit flares.
* **The Bell-Ringer *(Mini-Boss)*:** Towering corroded iron executioner announced by distant funeral bell tolls and 48m Pocket Radio interference; can trigger EMP flickers and drops rare survival relics when banished.
* **The Architect of the Fog *(3-Phase Final Boss)*:** Summoned at the climax of the Broadcast Campaign; unleashes EMP shockwaves and minions across 3 escalating phases. Banish it with combined **Red/Magnesium Flares + Flashlight beam** or combat to break the valley's curse and claim the **Dawn Amulet**.
* **All-Mob Horror Overhaul:** Vanilla passive animals enter eerie collective staring in darkness, bolt during flashlight blackouts, and occasionally manifest as smoke-dissolving fog phantoms; vanilla hostiles stalk silently in darkness and surge during blackouts.

### Dark World Generation & 19 Procedural Structures
* **Progressive Ashen World Blight (`WorldGenHorrorManager`):** Smoothly withers Overworld forests into skeletal cobwebbed trees, replaces bright flora with ash, mud, gravel, and dead bushes, overrides grass/foliage colormaps, and scatters 5 haunting micro-landmarks (*Broken Fog Streetlamps*, *Shallow Forest Graves*, *Abandoned Wells*, *Collapsed Barricades*, and *Dead Gnarled Trees*).
* **11 Exploration Ruins:** *Ruined Fog Lighthouse*, *Abandoned Brennenburg Chapel*, *Forgotten Watchpost Bunker*, *Brookhaven Abandoned Sanatorium*, *Brennenburg Decayed Manor*, *Ashen Fog Cemetery & Crypt*, *Forsaken Woodsman's Cabin*, *Sunken Toluca Fog Dock*, *Collapsed Mine & Shaft*, *Abandoned Quarantine Checkpoint*, and *Withered Monolith Ritual Clearing*.
* **8 Megastructures:** *Silent Hollow Ghost Town (31×31)*, *Brennenburg Underground Catacombs*, *Ruined Gothic Clocktower (24m)*, *Crashed Evacuation Convoy*, *Signal Hill Transmission Tower (32m)*, *Wish House Burned Orphanage*, *Toluca Abandoned Train Station (with 2 explorable railcars)*, and *Subterranean Project Nocturne Research Lab*.

### Playable Survival Campaign, Sanity & Tactical Gear
* **Campaign Loop:** Find **Vault Keys** → unlock sealed **Iron Vaults** inside megastructures → collect **4 Transmission Relay Fuses** → install them into the **Signal Hill Transmission Tower Console** → survive the Final Otherworld Siege and banish **The Architect of the Fog**.
* **Fullscreen Parchment Field Journal & 21 Lore Field Notes:** Reading any Field Note opens a parchment page GUI and permanently archives its full text into your multi-page **Nocturne Field Journal**.
* **Tactical Survival & Trauma:** Bleeding & wound system (**Field Bandages**, **Tactical Medkits**, **Calming Elixir**), **Sanctuary Diesel Generators** (20m safe zones for 5 minutes), **Anomaly Compass**, **Tactical Flashlight**, **Pocket Radio**, **Emergency Red Flares**, and **Tier 2 Gear** (**EMP-Shielded Military Flashlight MK-II**, **Magnesium White Flares**, and **Acoustic Sound Lures**).
* **Dynamic World Events:** *Otherworld Air-Raid Siren* (with custom 10.5s industrial siren audio and live shader rust shift), *Blood Fog*, and *Insomnia Nightmare Ambushes*.
* **Tactical HUD, Dedicated Creative Tab & 15 Advancements:** Live actionbar telemetry (`/hud on|off`), a dedicated **Nocturne** Creative Mode tab containing all 39 custom items, and a 15-node Advancement tree (`L`).

---

## Installation (Minecraft 26.4.1 — Fabric)

1. Install **Fabric Loader** for **Minecraft 26.4.1** (Java 25).
2. Download and place these required mods into `.minecraft/mods/`:
   * **Nocturne Core** (`nocturnecore-3.3.0.jar` from the Releases tab)
   * **Fabric API** (`0.170.1+26.4.1`)
   * **Sodium** (`0.9.4+mc26.4`)
   * **Iris Shaders** (`1.12.5+mc26.4.1`)
3. Place your chosen shaderpack inside `.minecraft/shaderpacks/` and enable it under **Options → Video Settings → Shader Packs**.

---

## Key Commands Reference

| Command | Description |
| :--- | :--- |
| `/flashlight kit` / `tier2` / `notes` / `fail` / `bleed` | Grant Tier 1 kit, Tier 2 kit, all 21 Field Notes, test EMP failure, or test bleeding |
| `/structure spawn <name>` / `list` | Spawn any of the 19 ruins/megastructures ahead (`ghosttown`, `catacombs`, `clocktower`, `convoy`, `tower`, `orphanage`, `station`, `lab`, `sanatorium`, `manor`, `cemetery`, `dock`, `mine`, `checkpoint`, `ritual`, `lighthouse`, `chapel`, `bunker`, `cabin`) |
| `/worldgen corrupt` / `landmark <type>` / `on` / `off` | Corrupt 3×3 chunks immediately or place a micro-landmark (`lamp`, `grave`, `well`, `barricade`, `deadtree`) |
| `/event siren` / `bloodfog` / `nightmare` / `stop` | Trigger or stop dynamic world horror events |
| `/campaign status` / `keys` / `fuses` / `reset` | Inspect campaign progress or grant Vault Keys / 4 Relay Fuses |
| `/boss spawn` / `status` / `clear` | Summon or manage the Final Boss (*The Architect of the Fog*) |
| `/watcher` / `/hollow` / `/mimic` / `/shade` / `/crawler` / `/bellringer` | Spawn, inspect, or clear individual psychological anomalies |
| `/sanctuary place` / `activate` / `status` | Place or power a Diesel Sanctuary Generator |
| `/hud on` / `off` & `/nocturne panic <0..1>` / `audio <0..1>` / `reset` | Toggle Tactical HUD or adjust TensionEngine panic/audio |

---

## Credits & Legal Attribution

* **Nocturne Core Mod, Procedural Structures, AI Bestiary, Custom Textures & Original Synthesized Audio:** Created by **Antonino Santos**.
* **Shader Compatibility & Attribution:**
  * Built for seamless integration with **Complementary Shaders** by **EminGT** — [https://www.complementary.dev/](https://www.complementary.dev/) (any modified shader pack based on Complementary is governed strictly by the unaltered *Complementary License Agreement 1.8*).
  * Compatible shader bridge also tested with **Bliss Shaders** by **X0nk** — [https://github.com/X0nk/Bliss-Shader](https://github.com/X0nk/Bliss-Shader) — based on **Chocapic13' Shaders** ([CurseForge](https://www.curseforge.com/minecraft/customization/chocapic13-shaders)).
  * **Nocturne Abyss** standalone shader files are 100% original GLSL 330 code written for this project.
