# ACI 0.1.289 source snapshot

## Verified supplied archive

- Archive name: `ACI-v289-Compiled-Source.zip`
- SHA-256: `830c71a6233527cf1b7dec66a31d1517924c7dbc27ca39db1d943cc64b3804ab`
- Compressed size: 3,798,026 bytes
- Archive entries: 1,684
- Extracted source directory: `source/`
- Extracted files: 1,681
- Project version in `source/build.gradle`: `0.1.289-integrated-lab`
- NeoForge mod metadata version: `0.1.289-integrated-lab`

The SHA-256 was recomputed from the supplied archive and matches the v289 build report's source ZIP checksum.

## Build target and constraints

The supplied `source/build.gradle` targets Java 21 and NeoForge 21.1.250 by default. It requires an installed NeoForge production server directory via `-PneoForgeServer`, the matching addon/server JARs (including ManasCore 4.0.0.2), and a Java 21 runtime. The archive does not include a Gradle wrapper or compiled JAR.

## Scope recorded by the v289 source notes

- 1,334 of 1,719 scoped skill routes (77.6%).
- 705 of 705 conditional race classes, including six existing-holder-only profiles.
- Native force-evolution interoperability and Ascension 3.0.1 subordinate Evolve/Check integration.
- Experimental lab status. Human UI click-through, broad gameplay, skill-by-skill behavior and multiplayer protocol qualification remain unverified.
- Full pinned addon pack required; base-only compatibility unresolved.
- No live Vance server changes.

## GitHub publication status

This manifest records the verified archive identity. It does **not** claim that the ZIP or compiled JAR is attached to a GitHub release, or that all 1,681 extracted files have been committed to the repository. The available GitHub connection supports text-file and Git-object operations but did not expose a binary release-asset upload operation. Do not substitute this manifest for the source archive.

See [BUILD-REPORT-v289.md](BUILD-REPORT-v289.md) and [README.addendum-289.md in the source snapshot](https://github.com/yuta174/Adaptive-Combat-Intelligence) for project-specific details.
