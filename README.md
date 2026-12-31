# Adaptive Combat Intelligence

## Current checkpoint: 0.1.289-integrated-lab

**Status: experimental prerelease, not a stable release.**

Adaptive Combat Intelligence (ACI) enables eligible Tensura NPCs to use supported skills they already possess. ACI is designed to route decisions through the mods' existing native systems wherever possible, preserving native skill requirements, payments, effects, cooldowns, and evolution rules rather than creating duplicate versions of them.

The current source snapshot is **0.1.289-integrated-lab** for **Minecraft 1.21.1**, **Java 21**, **NeoForge 21.1.250**, and **Tensura Reincarnated 2.0.1.5**.

- **Skill-route coverage:** 1,334 / 1,719 scoped routes (77.6%).
- **Race coverage:** 705 / 705 conditional race classes, including six existing-holder-only profiles.
- **v289 focus:** native Tensura force-evolution interoperability and Ascension 3.0.1 subordinate progression UI integration.
- **Verification:** Java compilation and mod-identity checks passed; the packaged JAR reached client texture-atlas startup and dedicated-server world-ready in the isolated lab.
- **Qualification limits:** human UI click-through, broad gameplay, skill-by-skill behavior, and multiplayer protocol qualification are not complete. The full pinned addon pack is required; base-only compatibility remains unresolved.

Read the [v289 build report](BUILD-REPORT-v289.md), [release notes](RELEASE-NOTES-v289.md), [source snapshot manifest](SOURCE-SNAPSHOT-v289.md), and [publication record](RELEASE-HANDOFF-v289.md) before testing or distributing this build.

## What changed in v289

### Native Tensura evolution

Tensura's existing force-evolution command can now recognize qualified ACI NPC race routes and registered next forms. The integration is scoped to qualified ACI NPCs; normal player and unrelated-entity command behavior remains native.

An administrator can bypass an ordinary numerical EP-only gate through the native force-evolution command. This does **not** bypass special skills, mastery, awakening, ownership, boss history, item/event requirements, or unique world claims. Physical-form transitions require native rewards to be enabled. Natural progression is not forced by this administrator-only capability.

### Ascension 3.0.1 subordinate integration

The optional Ascension bridge adds ACI race/progression information to the existing subordinate roster and supports the native Evolve/Check interface in **Ctrl+L → Subordinates**. The normal Evolve action requires the correct owner, the Ascendancy talent, and current native prerequisites. It does not use the administrator force-evolution path.

### Coverage

The 1,334 / 1,719 route count and 705 / 705 conditional race-class count are implementation/catalog coverage figures. They are **not** a claim that every skill or race has passed live gameplay testing.

## Compatibility and dependencies

The v289 build metadata declares:

| Component | Version / requirement |
|---|---|
| Minecraft | 1.21.1 |
| Java runtime for build | Java 21 |
| NeoForge | 21.1.250 (the build script default) |
| Tensura Reincarnated | 2.0.1.5 (required) |
| ManasCore | 4.0.0.2 (required by the build's dependency extraction) |
| Ascension | 3.0.1 (optional integration tested in the v289 lab) |
| tensura_nef | Optional dependency declared by the mod metadata |

The v289 report requires the **full pinned addon pack** for its tested environment. Do not assume that ACI works with a base-only Tensura installation: base-only compatibility remains unresolved. Use the exact dependency versions for the build being tested.

## Installation and safety

The published **ACI-v289-Compiled-Source.zip** is a **source archive**, not a Minecraft mod JAR. Do not place the ZIP in a mods folder.

When the matching compiled JAR is available:

1. Stop the game/server and back up the world and configuration.
2. Test first in a disposable copy with the complete pinned addon set.
3. Install only one ACI version. Replace the previous ACI JAR; never load v288 and v289 together.
4. Start the test environment and inspect the logs before using a valuable world.

The v289 lab did not modify the live Vance server. This checkpoint is not multiplayer- or production-certified.

## Build from source

The source archive contains a **source/** directory with build.gradle, settings.gradle, Java sources, resources, and audit tools. It does **not** include a Gradle wrapper or a compiled JAR.

Requirements:

- Java 21 JDK.
- A locally installed NeoForge production server matching 21.1.250.
- The matching server libraries, modules, mod JARs, and pinned addon dependencies.
- ManasCore 4.0.0.2 available in the compile-addon directory or the server's mods/ directory.
- A system Gradle installation.

From the extracted source/ directory, run:

    gradle aciJar -PneoForgeServer=/path/to/neoforge-server -PneoForgeVersion=21.1.250 -PcompileAddons=/path/to/deps

The expected output is:

    build/libs/tensura_aci-0.1.289-integrated-lab.jar

The build script checks Java 21 and validates that the mod metadata version matches the Gradle project version. A successful compile is not a substitute for gameplay, compatibility, or multiplayer testing.

## Development roadmap

1. **Version 1.0:** mobs use the skills they already possess reliably.
2. **Version 2.0:** mobs select skills intelligently for their situation.
3. **Version 3.0:** mobs learn, adapt, and counter opponents.

## Project documents

- [v289 build and verification report](BUILD-REPORT-v289.md)
- [v289 release notes](RELEASE-NOTES-v289.md)
- [v289 source archive manifest](SOURCE-SNAPSHOT-v289.md)
- [v289 publication record](RELEASE-HANDOFF-v289.md)
- [Native progression engineering notes](NATIVE-PROGRESSION.md)
- [Changelog](CHANGELOG.md)
- [MIT License](LICENSE)

## Artifact and publication status

The source archive is published as an asset on the [v0.1.289-integrated-lab GitHub prerelease](https://github.com/yuta174/Adaptive-Combat-Intelligence/releases/tag/v0.1.289-integrated-lab).

- **File:** ACI-v289-Compiled-Source.zip
- **Size:** 3,798,026 bytes
- **SHA-256:** 830c71a6233527cf1b7dec66a31d1517924c7dbc27ca39db1d943cc64b3804ab
- **Asset status:** uploaded and checksum verified.

The build report records the expected JAR SHA-256 as **06ba4ed0308a96a113b5bfdc84bb4c2dd4820c738c30cfc301dce3b9edd6b365**. The published source ZIP does not contain that JAR, and no compiled JAR is currently listed as a release asset.

The release is an experimental prerelease, not a stable or production-certified version. The repository's tracked Java source tree has not been replaced by all files from the source archive as part of this documentation update. See the [v289 publication record](RELEASE-HANDOFF-v289.md) for the verified publication details.
