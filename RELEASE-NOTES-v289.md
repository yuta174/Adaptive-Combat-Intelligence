# ACI 0.1.289-integrated-lab

**Experimental prerelease.** This is an integration and verification checkpoint, not a stable or production-certified release.

## Overview

ACI 0.1.289 adds native evolution interoperability for qualified ACI NPC race routes and an optional Ascension 3.0.1 subordinate progression interface.

### Tensura native force-evolution

- Tensura's existing force-evolution command recognizes qualified ACI NPC origins and registered next forms.
- The integration uses real registered next races, prefers the native default, and refuses ambiguous branches instead of choosing an arbitrary form.
- An administrator can bypass an ordinary numerical EP-only gate. Special skills, mastery, awakening, ownership, boss history, item/event requirements, and unique world claims remain enforced.
- Native rewards settings are respected. Physical-form transitions require rewards enabled.
- Natural progression remains governed by native requirements; this is not a forced-evolution system.

### Ascension 3.0.1 subordinate integration

- Owner-authorized subordinate roster rows can show the actual ManasCore race and last assessed native requirements.
- The Ctrl+L → Subordinates detail view can show the native Evolve/Check control for an eligible live ACI route.
- The normal Evolve action checks current ownership, Ascendancy talent, provider pins, and live requirements. It does not invoke the administrator force path.

## Verification recorded for v289

- Java 21 / Minecraft 1.21.1 / NeoForge 21.1.250 / Tensura Reincarnated 2.0.1.5 compilation and identity checks passed.
- The exact packaged JAR passed full-addon client texture-atlas startup.
- The dedicated server reached world-ready in an isolated lab and shut down cleanly.
- Native force-evolution fixtures confirmed Giant Ant → mysticism:hardshell_ant_insectar and Goblin → tensura:hobgoblin with physical form.
- The Ascension native Evolve fixture denied an incorrect owner and missing talent. A low-EP ant stayed unchanged; at 5M base magicules it evolved to Hardshell Ant Insectar and retained ownership.
- Owner-scoped packet projection left the source saved row unchanged.
- The client SubordinateScreen fixture confirmed Evolve/Check visibility for a live ACI route; stock no-route and dead rows were hidden.

## Coverage

- 1,334 / 1,719 scoped skill routes (77.6%); 385 are not in the mapped route set.
- 705 / 705 conditional race classes, including six existing-holder-only profiles.

These are implementation counts. They do not certify every skill, race, or combat scenario.

## Compatibility

- Minecraft 1.21.1
- Java 21
- NeoForge 21.1.250
- Tensura Reincarnated 2.0.1.5
- ManasCore 4.0.0.2
- Ascension 3.0.1 integration fixture

The tested lab used the full pinned addon pack. Base-only Tensura compatibility remains unresolved.

## Known limitations

Human UI click-through, broad natural gameplay, skill-by-skill qualification, and multiplayer protocol qualification remain outstanding. This build is experimental and should first be tested in a backed-up disposable environment. No live Vance server or world was changed.

The published source ZIP does not contain a compiled JAR. Replace v288 rather than installing both versions together.

## Artifact checksums and publication

- Published source archive ACI-v289-Compiled-Source.zip: 830c71a6233527cf1b7dec66a31d1517924c7dbc27ca39db1d943cc64b3804ab
- Expected compiled JAR tensura_aci-0.1.289-integrated-lab.jar: 06ba4ed0308a96a113b5bfdc84bb4c2dd4820c738c30cfc301dce3b9edd6b365

The JAR checksum is transcribed from the v289 build report; the JAR is not attached to the prerelease. The source ZIP is available from the [published GitHub release](https://github.com/yuta174/Adaptive-Combat-Intelligence/releases/tag/v0.1.289-integrated-lab).

See [BUILD-REPORT-v289.md](BUILD-REPORT-v289.md) for the test evidence and [RELEASE-HANDOFF-v289.md](RELEASE-HANDOFF-v289.md) for the publication record.
