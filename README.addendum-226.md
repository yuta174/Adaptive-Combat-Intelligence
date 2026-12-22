# ACI .226 | Slayer Arms and paired modes

Private server-side build for NeoForge 21.1.250, Minecraft 1.21.1 and Java 21. Stop the isolated server, back up, replace its single ACI JAR with the file in server/, and restart. No ACI client install. Use the dependencies listed in evidence/companions.sha256. This is the narrow 11-companion fixture, not full-pack, multiplayer or live-server qualification.

## Configuration

Merge desired keys into config/tensura_aci.properties while stopped. Set the experimental switches to false to opt out. Existing defaults remain unchanged. The shared Nightmare switch also enables other eligible Nightmare routes.

```properties
enabled=true
verifiedSkillDefaults=true
legacyNativeAdapters=false
experimentalNightmaresMagic=true
experimentalSlayerArms=true
experimentalSlayerModes=true
experimentalNativeRestraints=true
experimentalSpatialRecovery=true
```

## What changed

12 learned melee coatings and 12 matching learned school modes. See inventory/pairs-226.tsv. The shared handler checks exact class, spell identity, native ArmsArt data, permission to start, no active coating and a mutual hostile fight within six blocks. Native magic owns chant, payment, cooldown and coating. Excluded gravity, star and nuclear variants because their shared hit callbacks may create lingering hazards. Other move types are outside this policy.

A mode requires the corresponding Arms chant to have started, the provider's exact same-element pairing, adequate reserve for both spells and upkeep, and the native toggle event. No standalone activation. An absent, vetoed, cooling or too-expensive mode leaves the base chant available. ACI tracks its own activation and requests native shutdown when the chant ends. A late interruption can retain an already-paid mode cost. The provider controls any continuing upkeep. No refunds or synthetic damage.

The earlier .225 routes now have isolated evidence. Both trained self-cleanses removed three severance for 300 MP each. Chrono Lock froze the intended Zombie for a 14,000 MP debit. Bubble and Crystal Prison each registered the correct captive for 16,000 MP. See the .225 addendum for exact requirements. Its unverified label describes that earlier binary.

All routes use the existing field eligibility predicates for adult Goblins, Orcs, evolved Lizardmen and unowned Barghests, Giant Bears and Horned Bears. Valid ownership, mobility, stock controller exclusion, hostile mob targeting, visibility, actual learned skills and pinned dependencies remain required. Only unowned Goblin casters were exercised here. No progression or Amatsu profile changes.

## Coverage

.225 to .226 across 1,719 IDs: 6 inherited executable references unchanged, 248 to 272 conditional, 267 discovery-only unchanged, 1,198 to 1,174 unsupported. 254 to 278 mapped. Evidence for 29 conditional IDs on this build. No inference that other IDs were tested here. The remaining unsupported entries are unresolved or excluded, not proven impossible. inventory/unsupported-review-226.tsv groups the former backlog by implementation, native hooks, target and requirement signals. Those signals are triage data, not execution guarantees.

See evidence/README.md for fixture scope and limitations. To compile the included MIT source with local dependencies, run Gradle from source/ with aciJar -PneoForgeServer=<patched-server-directory> -PcompileAddons=<dependency-directory>. The delivered JAR was compiled directly with the JDK 21 compiler against the patched .250 server and local compile dependencies. No third-party binaries included.
