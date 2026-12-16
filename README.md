# PvP Overlay

A lightweight, client-side Minecraft Fabric mod for analysing PvP and customising the way combat feedback is displayed. Designed for players who want to understand their attacks, positioning and jump reset timing without changing vanilla combat mechanics.

**Minecraft 1.21.11 · Fabric · Java 21 · Version 1.2.9**

## Features

| Module | What it shows |
| --- | --- |
| **Hit** | Distance from your eyes to the targeted hitbox at the time of an attack. |
| **Taken** | Estimated distance from an attacker to the closest point of your hitbox when damage is received. |
| **Jump Reset** | Timing of a jump relative to an incoming entity hit, measured in client ticks. |
| **Hit Analysis** | The attack type calculated by the client, with optional attack charge percentage. |
| **Miss Analysis** | How far an attack missed a visible entity, either in reach or aim direction. |

### Hit and Taken

Inspect outgoing attack distance and estimated incoming hit distance. Both displays have independent text settings, including custom prefixes, separators, units, decimal precision, colours, optional highlighting of the last decimal digit and text shadows.

Incoming distance is an estimate based on client-side entity positions, not a reconstruction of the server's reach check. Lag, movement, packet delays and projectile damage can produce values greater than vanilla melee reach. Such values are **not evidence of cheating**.

### Jump Reset

Get immediate feedback on jump timing:

- **Perfect** — jump and the selected hurt-time event occur in the same client tick.
- **Early** — jump was registered before the reference event.
- **Late** — jump was registered after the reference event.

The module matches jump-key presses to the transition to `hurtTime == 9` following entity-caused damage. Environmental damage such as falling does not qualify on its own.

Configure the matching window (0–10 ticks, default 6), display duration (1–20 ticks, default 10), sprint requirement, timing labels, prefixes, separators, units, signs, shadows and independent colours.

This is a timing estimate, not proof of a successful knockback reduction. At the usual 20 ticks per second, one tick corresponds to approximately 50 ms.

### Hit Analysis

Classifies attacks using the attack decisions already calculated by the vanilla client rather than duplicating the combat rules.

- Sprint Hit
- Critical Hit
- Sweeping Hit
- Strong Hit
- Weak Hit
- Miss
- Unclassified (when the available information is insufficient to identify an attack)
- Spear Jab (vanilla piercing attack with a visible candidate on the local spear ray)
- Spear Jab Miss (local; no visible candidate on that ray)
- Spear Charge (successful start of kinetic weapon use)
- Spear Charge Contact (vanilla kinetic hit feedback for the local player)

Optionally display the attack charge percentage with 0–4 decimal places. The charge percentage represents attack cooldown progress, not the percentage of damage dealt.

Attack labels, prefixes, charge colours, units, separators, shadows and display duration can be customised; charge-only display is supported. The spear uses its own attack path. Jab cooldown is sampled from the local player before the attack consumes it; kinetic charges do not display a melee cooldown percentage. The vanilla piercing query respects the item's range and collider visibility. A local jab result does not prove that damage was dealt. Charge contact is existing vanilla feedback, which can include non-damage effects such as knockback; it does not identify a target or count individual hits. The Hit distance module uses the nearest visible candidate on the vanilla jab ray. During an active charge, a received spear damage event from the local player identifies the victim for a current-distance estimate. If the victim is no longer on the current ray, the closest visible point of its hitbox is used. Because the damage event arrives later, this is not the exact historical contact distance. Feedback that arrives after releasing the charge may not yield a distance.

### Miss Analysis

Analyses a genuine attack attempt against eligible, visible hitboxes near your view ray.

| Result | Example | Meaning |
| --- | --- | --- |
| Distance Miss | `Distance Miss: +0.300 blocks` | The view ray intersects a hitbox beyond the current client attack range. |
| Aim Miss | `Aim Miss: 0.083 blocks` | The view ray narrowly misses a hitbox with an eligible point within reach. |
| Angular Aim Miss | `Aim Miss: 2.37°` | The minimum geometric angle between the view direction and the selected hitbox. |
| Combined display | `Aim Miss: 0.083 blocks (2.37°)` | Both measurements of the same Aim Miss. |
| Miss | `Miss` | No eligible numeric miss measurement was found. |

The combined **display** shows the two Aim Miss measurements; it does not classify an attack that is both out of range and off target as a separate type.

The analysis uses the current client attack range, the original entity bounding boxes and conservative visibility checks. It can also evaluate a swing at a block next to an eligible hitbox. Ordinary block mining without a qualified target is ignored. Spear jabs support Distance Miss, Aim Miss and optional generic misses using the spear-specific effective range and hitbox margin. Distance Miss uses a separate, extended local ray query without installing the extended range on the weapon. Charge attacks do not have a discrete miss and do not produce miss results.

Settings include:

- Optional player-only filtering and generic miss display.
- Extra distance search range of 1–3 blocks.
- Aim tolerance of 0.1–1.0 blocks (default 0.5).
- Block, degree or combined Aim Miss display.
- Independent numeric precision, suffixes, colours and custom separators.
- Configurable display duration.

Hit Analysis and Miss Analysis are disabled by default and can be enabled in the configuration menu.

## Customisation

Make the overlay fit your own HUD instead of adapting your HUD to the overlay.

### Layout editor

- Move individual modules or entire groups.
- Drag modules/groups together to group them.
- Use the right-click menu to change group settings, reorder modules or remove them from a group.
- Undo layout actions using the **Undo** button.
- Configure group scaling, padding, line spacing, text alignment, background, border and corner radius. Preview the group in its settings.
- Optionally hide a group while the player list (Tab) is held.
- Preserve group settings when a module is temporarily disabled.

### Appearance

- Independent display settings for every module.
- Custom text, abbreviations, separators, suffixes and units.
- Live previews in module and group configuration screens.
- RGB colour picker with direct hexadecimal input and opacity controls for group appearance.
- Optional stable text-width reservations to minimise layout shifts when values change.
- Per-module text opacity and configurable idle placeholders or hiding.
- Optional expiration of Hit and Taken values; persistent by default.
- Independent text and module reset actions with confirmation.
- Scrollable settings menus and confirmation prompts for resets.

### Force Main Hand

An optional visual setting for rendering other players as left-handed or right-handed, regardless of their selected main hand. Disabled by default.

This affects the local rendering of other players, not their actual inventory, settings or server-side behaviour.

## Installation

### Requirements

- Minecraft Java Edition **1.21.11**
- Fabric Loader **0.18.4 or newer**
- Fabric API compatible with Minecraft 1.21.11 (development dependency: **0.141.3+1.21.11**)
- Java **21**

### Installing the mod

1. Install Fabric for Minecraft 1.21.11.
2. Place the compatible Fabric API JAR and PvP Overlay JAR in the instance's `mods` directory. You can obtain the overlay JAR by building this repository as described below.
3. Launch Minecraft using the Fabric profile.

The mod runs on the client; it does not require the server to install PvP Overlay.

## Usage

1. Press **O** in-game to open the PvP Overlay configuration menu.
2. Enable the desired modules.
3. Use the gear buttons to open their individual settings.
4. Choose **Edit Layout** to position, group or customise overlay elements.

The configuration key can be changed through Minecraft's Controls menu.

Settings are stored in the instance's `config/pvp-overlay.json` file and are restored on subsequent launches.

Supported interface languages:

- English (US)
- English (UK)
- Deutsch (German)

## Client-side design and limitations

PvP Overlay is intended to provide passive combat feedback. It does not automate attacks or jumps, correct the player's aim, extend attack range, modify network packets or change server-side combat decisions.

Miss measurements are calculated in response to attack attempts, not by continuously scanning nearby targets every frame. Numeric miss results require the existing target eligibility and visibility checks; fully obstructed targets are excluded. The angular value describes the geometry of the selected eligible hitbox, not necessarily the exact visible or reachable point used for the block-distance measurement.

All measurements and classifications are based on data available to the client. They may differ from server-side results, particularly under latency, movement, server-specific combat rules or custom weapons. A client-calculated hit type is not confirmation that the server accepted the attack or applied damage.

**Server compatibility:** Whether the mod is permitted on a multiplayer server depends on that server's rules. Client-side operation alone does not guarantee anti-cheat compatibility or permission to use every feature. Check the rules of the servers you play on.

## Development

The project uses Fabric Loom, Gradle and official Mojang mappings, targeting Java 21.

From the repository root, build the mod using the included Gradle wrapper:

**Windows (PowerShell):**

```powershell
.\gradlew.bat clean build
```

**Linux / macOS:**

```bash
./gradlew clean build
```

The compiled JAR is generated in `build/libs/`. Use the regular mod JAR rather than the sources JAR when installing the mod.

To launch the development client:

**Windows (PowerShell):**

```powershell
.\gradlew.bat runClient
```

**Linux / macOS:**

```bash
./gradlew runClient
```

Client-specific Java code resides in `../../../../../../../Downloads/PvP-Overlay-1.2.9-Spear-Reach/src/client/java`. Translations are in `src/main/resources/assets/pvp-overlay/lang/`.

## License

This project is released under [CC0 1.0 Universal](LICENSE), as declared in its mod metadata.

Minecraft is a game by Mojang Studios. PvP Overlay is an independent project and is not affiliated with Mojang or Microsoft.
