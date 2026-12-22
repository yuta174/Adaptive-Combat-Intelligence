# ACI .229 | Slayer Slam

Private server-only lab for Java 21, Minecraft 1.21.1, NeoForge 21.1.250. Back up the isolated server, stop it, replace the single ACI JAR in mods/ with the one in server/, and restart after merging the following keys in config/tensura_aci.properties. No ACI client install. Companion hashes are in evidence/companions.sha256.

```properties
enabled=true
verifiedSkillDefaults=true
legacyNativeAdapters=false
experimentalNightmaresMagic=true
experimentalSlayerSlam=true
```

The new switch defaults to false. Set experimentalSlayerSlam=false to opt out. The existing Nightmare switch can expose other eligible routes. Neither experimentalDragonContact nor experimentalSlayerVolley is required.

## Added routes

Blood Devil Reap and Arcane Dragon Fist, native mode 0. Both use the existing contact adapter with a distinct SlamArt check. The handler verifies learned skill identity, provider readiness, positive damage, radius above 1 and at most 6, native cost and cooldown. The target must be at least 0.75 blocks inside the configured radius, within 0.5 blocks vertically, grounded and visible. The enclosing caster and target box expanded by 12 blocks must contain no third living entity. Normal native activation and release own the area attack, payment and effects. Gravity and Nuclear slams remain excluded because of lingering hazard behavior.

Existing field rules apply to eligible adult Goblins, Orcs, evolved Lizardmen and unowned Barghests, Giant Bears and Horned Bears in mutual hostile combat against confirmed unowned adult vanilla Zombies or Skeletons. No skill grants, player targeting, stock takeover, evolution or Amatsu profile changes.

## Evidence and limits

See evidence/slam-229/ for the matched .250 dedicated runs. Both positive Goblin cases against Zombies produced one start, one release, a single 1,300 MP debit, cooldown 5 and target damage. Previous evidence concerns earlier builds. No human clients, full pack, other caster species or natural acquisition tested.

From .228 to .229, 1,154 to 1,152 unsupported and 292 to 294 conditional. Six inherited reference routes and 267 discovery-only IDs remain unchanged. 300 of 1,719 mapped across profiles. See inventory/execution.tsv delta_229 for the two additions.

Compiled directly using JDK 21 and the patched .250 server classpath. To rebuild with Gradle in source/, run aciJar -PneoForgeServer=<patched-server-directory> -PcompileAddons=<dependency-directory>. No third-party binaries included.
