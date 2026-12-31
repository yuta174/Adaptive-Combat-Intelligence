# Changelog

## 0.1.289-integrated-lab — native evolution interoperability

**Status: experimental prerelease. Source archive uploaded and checksum verified; no compiled JAR is attached.**

### Native evolution

- Tensura's existing force-evolution command recognizes qualified ACI NPC origins and registered next forms. Normal player and unrelated-entity behavior remains native.
- The administrator force path can bypass an ordinary numerical EP-only gate. It does not bypass special skills, mastery, awakening, ownership, boss history, item/event requirements, or unique world claims.
- The native rewards option is honored on ordinary profile-only routes; physical-form transitions require rewards enabled.
- Natural progression continues to follow normal requirements. This change does not force automatic progression.

### Ascension 3.0.1

- The optional bridge enriches owner-authorized subordinate roster entries with the actual ManasCore race and the last assessed native requirements.
- The Ctrl+L → Subordinates detail view can show the registered race/progression and native Evolve/Check action for a live ACI route.
- The normal Evolve action checks current ownership, Ascendancy talent, provider pins, and live prerequisites. It does not call the administrator force path.

### Verification and boundaries

- Java 21 / NeoForge 21.1.250 / Minecraft 1.21.1 / Tensura Reincarnated 2.0.1.5 compilation and identity checks passed.
- The exact packaged JAR passed full-addon client texture-atlas startup; the dedicated server reached world-ready in an isolated lab and shut down cleanly.
- Native force-evolution fixtures confirmed Giant Ant → mysticism:hardshell_ant_insectar and Goblin → tensura:hobgoblin with physical form.
- The Ascension fixture denied an incorrect owner and a missing talent. A low-EP ant did not evolve; at 5M base magicules it evolved to Hardshell Ant Insectar and retained ownership.
- The client SubordinateScreen fixture confirmed Evolve/Check visibility for a live ACI route; stock no-route and dead rows remained hidden.
- Human click-through, broad gameplay, skill-by-skill behavior, and multiplayer protocol qualification remain outstanding.
- Full pinned addon pack required. Base-only compatibility remains unresolved. No live Vance changes.

### Coverage

- 1,334 / 1,719 scoped skill routes (77.6%); 385 remain outside the mapped set.
- 705 / 705 conditional race classes, including six existing-holder-only profiles.
- These are implementation counts, not gameplay certification.

### Artifact identity and publication

- Published source asset: ACI-v289-Compiled-Source.zip
- Source ZIP SHA-256: 830c71a6233527cf1b7dec66a31d1517924c7dbc27ca39db1d943cc64b3804ab
- Expected compiled JAR SHA-256 from the build report: 06ba4ed0308a96a113b5bfdc84bb4c2dd4820c738c30cfc301dce3b9edd6b365
- The source ZIP does not contain the compiled JAR. No compiled JAR is attached to the prerelease.
- [View the published v289 prerelease and source asset](https://github.com/yuta174/Adaptive-Combat-Intelligence/releases/tag/v0.1.289-integrated-lab).

See [BUILD-REPORT-v289.md](BUILD-REPORT-v289.md), [RELEASE-NOTES-v289.md](RELEASE-NOTES-v289.md), and [RELEASE-HANDOFF-v289.md](RELEASE-HANDOFF-v289.md). Do not install two ACI versions together.

## 0.1.282-integrated-lab — experimental

- Natural, earned NPC race evolution enabled by default, with staggered server-side checks and native prerequisites.
- 462 of 705 registered race class identities had conditional profiles; 1,208 / 1,719 scoped skill execution routes (70.3%).
- Offline compilation and archive checks passed. No server boot, gameplay, multiplayer, or live Vance tests.
- Source and binary assets were published on the prerelease tag. This is not a stable release.

## 0.1.129 development snapshot

- Added guarded native casting paths, extended learned-skill selection, and optional provider bindings.
- Added registry inventories and actor-specific branch inspection.
- Added optional NPC race binding and normal evolution with native prerequisites and provider reservations.
- Preserved the NEF bridge. See [NATIVE-PROGRESSION.md](NATIVE-PROGRESSION.md) for historical scope.

## 0.1.102-wind-250-lab

- Adds learned, unmastered Wind Blade and Wind Cutter for ordinary unowned Zombies fighting eligible mobs on the pinned NeoForge 21.1.250 base profile.
- Uses native projectile casting and payment, including the Wind spirit requirement for Wind Blade. Preserves target revalidation and Nightmare's existing reservation guard.
- Two connected clients without ACI remained connected during the isolated Wind qualification. The same production JAR passed the Recovery and Full Recovery dedicated regression.
- Prior .101 coverage adds native Recovery and Full Recovery. This snapshot retains the previously tested native combat paths under their existing scope.

## Earlier public development history

- Opt-in learned spell casting for owned Nightmares, Kijin, and Ogres, with per-skill separation from NightmareUtils autocast.
- 0.1.34-dev: opt-in zero-mastery spell exploration for ordinary mobs, with native cast checks and a bounded trial budget.
- 0.1.33-dev: ordinary direct spells and projectiles share a native casting profile; adds spiritual Lightning Lance to the experimental projectile catalog.

Earlier engineering history and validation notes are retained in [NATIVE-PROGRESSION.md](NATIVE-PROGRESSION.md).
