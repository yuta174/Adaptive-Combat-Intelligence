# ACI 0.1.289 source snapshot

## Verified and published archive

- Archive name: ACI-v289-Compiled-Source.zip
- SHA-256: 830c71a6233527cf1b7dec66a31d1517924c7dbc27ca39db1d943cc64b3804ab
- Compressed size: 3,798,026 bytes
- ZIP entries: 1,684
- Extracted files: 1,681
- Java source files: 1,573
- Archive source directory: source/
- Gradle project version: 0.1.289-integrated-lab
- NeoForge mod metadata version: 0.1.289-integrated-lab

The archive SHA-256 was recomputed from the supplied file and matches the checksum reported by GitHub for the uploaded release asset.

## Build target and dependencies

The supplied source/build.gradle targets Java 21 and NeoForge 21.1.250 by default. The mod metadata requires Minecraft 1.21.1, NeoForge 21.1.250-compatible runtime, ManasCore 4.0.0.2, and Tensura Reincarnated 2.0.1.5. The mod metadata also declares tensura_nef as optional. The Ascension 3.0.1 subordinate integration was exercised in the v289 lab.

The build requires:

- Java 21 JDK.
- An installed NeoForge production server directory supplied with -PneoForgeServer.
- The matching NeoForge libraries, modules, and server mod JARs.
- Compile-addon JARs supplied with -PcompileAddons (default directory: deps).
- ManasCore 4.0.0.2 in the compile-addon directory or server mods/ directory.
- A system Gradle installation.

The archive does not include a Gradle wrapper or a compiled JAR. The expected output name is tensura_aci-0.1.289-integrated-lab.jar.

## v289 scope

- 1,334 of 1,719 scoped skill routes (77.6%); 385 are not in the mapped route set.
- 705 of 705 conditional race classes, including six existing-holder-only profiles.
- Native Tensura force-evolution interoperability for qualified ACI NPC race routes.
- Ascension 3.0.1 subordinate roster and Evolve/Check integration.
- The v288 startup fixes and prior coverage are retained.

## Verification boundary

The build report records Java compilation and identity checks, full-addon client texture-atlas startup, dedicated-server world-ready startup, and isolated native evolution fixtures. The client SubordinateScreen fixture verified display/visibility rules for the native Evolve/Check control.

The following are not claimed as complete: human UI click-through, broad natural gameplay, skill-by-skill behavior qualification, multiplayer protocol qualification, or base-only Tensura compatibility. The full pinned addon set is required for the tested environment. No live Vance server or world was changed.

## GitHub publication status

The source archive is attached to the [published v0.1.289-integrated-lab prerelease](https://github.com/yuta174/Adaptive-Combat-Intelligence/releases/tag/v0.1.289-integrated-lab). GitHub reports the uploaded asset as ACI-v289-Compiled-Source.zip, 3,798,026 bytes, with the matching SHA-256 shown above.

The release does not include a compiled JAR. The source tree tracked in the repository has not been replaced by all 1,681 extracted archive files as part of this documentation update.

See [BUILD-REPORT-v289.md](BUILD-REPORT-v289.md), [RELEASE-NOTES-v289.md](RELEASE-NOTES-v289.md), and [RELEASE-HANDOFF-v289.md](RELEASE-HANDOFF-v289.md) for the build evidence, user-facing notes, and publication record.
