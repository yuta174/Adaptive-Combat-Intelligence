# ACI v289 publication record

The v0.1.289-integrated-lab experimental prerelease is published on GitHub. The release and its uploaded source archive were checked against the expected artifact identity.

## Published release

- **Release title:** ACI 0.1.289-integrated-lab
- **Tag:** v0.1.289-integrated-lab
- **Target branch:** main
- **Release type:** prerelease
- **Stable/latest status:** not a stable release
- **Release page:** https://github.com/yuta174/Adaptive-Combat-Intelligence/releases/tag/v0.1.289-integrated-lab

## Published asset

| Asset | Size | SHA-256 | Status |
|---|---:|---|---|
| ACI-v289-Compiled-Source.zip | 3,798,026 bytes | 830c71a6233527cf1b7dec66a31d1517924c7dbc27ca39db1d943cc64b3804ab | Uploaded and checksum verified |

The source archive contains the source/ directory with the Gradle project and source files. It does not contain a Gradle wrapper or the compiled JAR.

No compiled JAR is attached to this prerelease. The expected JAR checksum recorded by the v289 build report is **06ba4ed0308a96a113b5bfdc84bb4c2dd4820c738c30cfc301dce3b9edd6b365**. That expected checksum is not evidence that a JAR is currently published.

## Public release description

The GitHub release description summarizes the v289 experimental scope, coverage, verification, and limitations. The detailed technical evidence is maintained in [BUILD-REPORT-v289.md](BUILD-REPORT-v289.md) and [RELEASE-NOTES-v289.md](RELEASE-NOTES-v289.md).

## Build requirements

The source archive targets Java 21 and NeoForge 21.1.250 by default. It requires an installed NeoForge production server, matching server libraries and mods, the pinned addon dependencies, and ManasCore 4.0.0.2.

From the extracted source/ directory:

    gradle aciJar -PneoForgeServer=/path/to/neoforge-server -PneoForgeVersion=21.1.250 -PcompileAddons=/path/to/deps

Expected output:

    build/libs/tensura_aci-0.1.289-integrated-lab.jar

A successful build does not establish gameplay, compatibility, or multiplayer qualification.

## Publication and testing boundaries

- The source ZIP is published; it is not a Minecraft mod JAR and must not be placed in a mods folder.
- The repository's tracked Java source tree has not been replaced by all files in the archive as part of the documentation update.
- The v289 lab did not modify the live Vance server or world.
- Human UI click-through, broad gameplay, skill-by-skill behavior, and multiplayer protocol qualification remain incomplete.
- The full pinned addon pack is required for the tested environment; base-only compatibility remains unresolved.
- Treat v289 as experimental and test only in a backed-up disposable environment first.
