# ACI v289 GitHub release handoff

This document prepares the v289 release text and asset checklist. The maintainer must attach the actual files through GitHub Releases. Do not mark the release published until the uploaded assets have been checked.

## Suggested release metadata

- **Release title:** ACI 0.1.289-integrated-lab
- **Tag:** v0.1.289-integrated-lab
- **Target:** main
- **Release type:** prerelease
- **Mark as latest:** No. This is an experimental lab build, not a stable release.

## File to upload

Required source asset:

| Asset | Size | SHA-256 |
|---|---:|---|
| ACI-v289-Compiled-Source.zip | 3,798,026 bytes | 830c71a6233527cf1b7dec66a31d1517924c7dbc27ca39db1d943cc64b3804ab |

The source archive contains the source/ directory with the Gradle project and source files. It does not contain a Gradle wrapper or the compiled JAR.

Optional separate binary asset, **only if the exact JAR is available and its hash matches**:

| Asset | Expected SHA-256 |
|---|---|
| tensura_aci-0.1.289-integrated-lab.jar | 06ba4ed0308a96a113b5bfdc84bb4c2dd4820c738c30cfc301dce3b9edd6b365 |

Do not rename the source ZIP to a JAR or claim the JAR is attached when it is not.

## Release description text

Copy the following into the GitHub release description:

---

### ACI 0.1.289-integrated-lab

**Experimental prerelease. Not stable or production-certified.**

This checkpoint adds native Tensura force-evolution interoperability for qualified ACI NPC race routes and an optional Ascension 3.0.1 subordinate progression interface.

**Highlights**
- Tensura's existing force-evolution command recognizes qualified ACI NPC origins and registered next forms.
- Administrator force-evolution can bypass an ordinary numerical EP-only gate while preserving special skills, mastery, awakening, ownership, boss history, item/event requirements, and unique world claims.
- Natural progression remains subject to native requirements.
- Ascension 3.0.1's Ctrl+L → Subordinates detail view can show the native Evolve/Check action for eligible ACI routes, gated by owner, Ascendancy talent, and live prerequisites.

**Coverage**
- 1,334 / 1,719 scoped skill routes (77.6%).
- 705 / 705 conditional race classes, including six existing-holder-only profiles.

**Verification**
- Java 21 / Minecraft 1.21.1 / NeoForge 21.1.250 / Tensura Reincarnated 2.0.1.5 compile and identity checks passed.
- Full-addon client reached texture-atlas startup; isolated dedicated server reached world-ready.
- Native evolution and Ascension Evolve fixtures passed the cases documented in the build report.

**Limitations**
Human UI click-through, broad gameplay, skill-by-skill qualification, and multiplayer protocol qualification remain open. Full pinned addon pack required; base-only compatibility is unresolved. Use a backed-up disposable test world. Replace v288; never install both versions together.

See the repository's BUILD-REPORT-v289.md and RELEASE-NOTES-v289.md for full verification detail.

---

## Before publishing

1. Upload ACI-v289-Compiled-Source.zip as a source asset.
2. Upload a compiled JAR only if you have the actual binary and its SHA-256 matches the expected value above.
3. Recompute the checksum of each downloaded GitHub asset and compare it with this document.
4. Keep the release marked as a prerelease and do not mark it as the latest stable version.
5. Confirm the release page shows the expected asset names and sizes.

## Build reminder

The source archive targets Java 21 and NeoForge 21.1.250 by default. It requires an installed NeoForge production server, matching server libraries/mods, the pinned addon dependencies, and ManasCore 4.0.0.2. From the extracted source/ directory:

    gradle aciJar -PneoForgeServer=/path/to/neoforge-server -PneoForgeVersion=21.1.250 -PcompileAddons=/path/to/deps

Expected output: build/libs/tensura_aci-0.1.289-integrated-lab.jar.

This repository documentation update does not upload release assets or replace the tracked Java source tree with the contents of the archive.
