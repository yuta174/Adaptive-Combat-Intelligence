# Adaptive Combat Intelligence

## Current development checkpoint: 0.1.289 integrated lab

The latest source snapshot is **ACI 0.1.289-integrated-lab**, targeting Minecraft 1.21.1, Java 21, NeoForge 21.1.250 and Tensura Reincarnated 2.0.1.5.

- **Skill implementation coverage:** 1,334 / 1,719 scoped routes (77.6%).
- **Race coverage:** 705 / 705 conditional race classes, including six existing-holder-only profiles.
- **Native evolution:** verified interoperability with Tensura's force-evolution command and Ascension 3.0.1's subordinate Evolve/Check interface.
- **Build checks recorded by the v289 lab:** Java compilation and identity checks passed; the packaged JAR reached client texture-atlas startup and dedicated-server world-ready in the isolated lab.
- **Limits:** human UI click-through, broad gameplay, skill-by-skill behavior and multiplayer protocol qualification remain unverified. Full addon pack required. Base-only compatibility remains unresolved. No live Vance changes were made.

Read [BUILD-REPORT-v289.md](BUILD-REPORT-v289.md) and [SOURCE-SNAPSHOT-v289.md](SOURCE-SNAPSHOT-v289.md) before using the snapshot. These are implementation and lab-verification figures, not a stable-release or universal-compatibility claim. Replace the previous ACI JAR; never install two ACI versions together.

### Artifact integrity

- JAR SHA-256 reported by the v289 build: `06ba4ed0308a96a113b5bfdc84bb4c2dd4820c738c30cfc301dce3b9edd6b365`
- Supplied source ZIP SHA-256, independently recomputed: `830c71a6233527cf1b7dec66a31d1517924c7dbc27ca39db1d943cc64b3804ab`

**Repository sync status:** the v289 source archive has now been supplied and its checksum verified. The source archive itself and compiled JAR are not yet attached as GitHub release assets, and this repository's source tree has not yet been replaced by the archive. Do not interpret this documentation update as a source-code or binary release.

## Project purpose

Adaptive Combat Intelligence (ACI) lets eligible Tensura mobs autonomously use supported skills they already possess. Native Tensura logic remains responsible for effects, requirements, cooldowns and costs. ACI's longer-term roadmap is:

1. Mobs use their existing skills reliably.
2. Mobs select skills intelligently for their situation.
3. Mobs learn, adapt and counter opponents.

## Build environment

The v289 build file requires a Java 21 JDK and an installed NeoForge production server matching 21.1.250, plus the pinned addon/server JAR dependencies. It does not include a Gradle wrapper. See the source snapshot's `build.gradle` and handoff documentation for the exact build inputs.

## Historical checkpoints

- [Native progression notes](NATIVE-PROGRESSION.md) describe earlier development work and are retained as historical engineering context.
- [Changelog](CHANGELOG.md) records prior snapshots and the 0.1.289 checkpoint.
- [MIT License](LICENSE).
