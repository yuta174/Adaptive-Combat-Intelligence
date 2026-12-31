# Adaptive Combat Intelligence

## Current development checkpoint: 0.1.289 integrated lab

The latest documented build is **ACI 0.1.289**, targeting Minecraft 1.21.1, Java 21, NeoForge 21.1.250 and Tensura Reincarnated 2.0.1.5.

- **Skill implementation coverage:** 1,334 / 1,719 scoped routes (77.6%).
- **Race coverage:** 705 / 705 conditional race classes, including six existing-holder-only profiles.
- **Native evolution:** verified interoperability with Tensura's force-evolution command and Ascension 3.0.1's subordinate Evolve/Check interface.
- **Build checks:** Java compilation and identity checks passed; the packaged JAR reached client texture-atlas startup and dedicated-server world-ready in the isolated lab.
- **Limits:** human UI click-through, broad gameplay, skill-by-skill behavior and multiplayer protocol qualification remain unverified. Full addon pack required. Base-only compatibility remains unresolved. No live Vance changes were made.

Read the complete [0.1.289 build report](BUILD-REPORT-v289.md) before installing. These are implementation and lab-verification figures, not a stable-release or universal-compatibility claim. Replace the previous ACI JAR; never install two ACI versions together.

### Artifact integrity

- JAR SHA-256: `06ba4ed0308a96a113b5bfdc84bb4c2dd4820c738c30cfc301dce3b9edd6b365`
- Source ZIP SHA-256: `830c71a6233527cf1b7dec66a31d1517924c7dbc27ca39db1d943cc64b3804ab`

**Repository sync note:** this commit adds the v0.1.289 verification report and updates project documentation. The matching v0.1.289 source ZIP and JAR were not available as files to this GitHub session, so the source tree and release assets have not been replaced by this documentation-only sync. The checksums above identify the separately built artifacts; they do not mean those files are attached here.

## Project purpose

Adaptive Combat Intelligence (ACI) lets eligible Tensura mobs autonomously use supported skills they already possess. Native Tensura logic remains responsible for effects, requirements, cooldowns and costs. ACI's longer-term roadmap is:

1. Mobs use their existing skills reliably.
2. Mobs select skills intelligently for their situation.
3. Mobs learn, adapt and counter opponents.

## Build environment

The latest documented lab targets Java 21, Minecraft 1.21.1 and NeoForge 21.1.250 with matching Tensura/addon dependencies. Rebuild instructions and exact dependency requirements must be taken from the source snapshot's own build files and handoff documentation. Do not assume the older 0.1.102 instructions below describe the v0.1.289 source.

## Historical checkpoints

- [Native progression notes](NATIVE-PROGRESSION.md) describe earlier development work and are retained as historical engineering context.
- [Changelog](CHANGELOG.md) records prior snapshots and the 0.1.289 checkpoint.
- [MIT License](LICENSE).
