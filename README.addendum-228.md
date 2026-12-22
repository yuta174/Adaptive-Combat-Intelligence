# ACI .228 | Slayer Volley

Private server-only lab. Java 21, Minecraft 1.21.1, NeoForge 21.1.250. The matching 11 companions are listed in evidence/companions.sha256. Back up and stop the isolated server, replace only the ACI JAR in mods/ with the one in server/, merge the keys below into config/tensura_aci.properties and restart. No ACI client install. Set experimentalSlayerVolley=false to opt out. It defaults to false. The existing Nightmare flag may enable other eligible routes.

```properties
enabled=true
verifiedSkillDefaults=true
legacyNativeAdapters=false
experimentalNightmaresMagic=true
experimentalSlayerVolley=true
```

## Added skills

Five native traveling lines cover Sand Devil Spears, Space Devil Rift, Wood Dragon Root Spear, Crystal Devil Fault and Arcane Dragon Wing. Six native cones cover Blood, Sand, Gold and Space Devil Rage plus Wood and Arcane Dragon Roar.

The server matches the learned mode-zero skill, spell identity and exact native LineArt or ConeArt configuration. It uses the existing slot and release path. Only ACI-initiated volleys receive a temporary identity tag on the exact native striker in ACI memory. The pinned provider mixin filters native victim lists to the original foe. It never adds a victim or applies damage. Native pulse timing, cost, collision, cooldown and side effects stay with the addon. The gate rechecks hostility, ownership, reservation and skill possession during impact. Losing a target after payment does not refund the cast or undo prior damage or status effects.

Adult Goblins, Orcs, evolved Lizardmen and unowned Barghests, Giant Bears and Horned Bears must meet the existing field policy. Only grounded, unowned vanilla adult Zombies and Skeletons in reciprocal combat qualify. Range exceeds four and is at most twelve blocks, within the native reach, with line of sight and no more than 0.75 blocks elevation difference. A two-block margin around the enclosing box must be clear at commitment. Gravity and Star variants with potentially lingering area effects remain out of scope.

## Evidence

From .227 to .228, 11 previously unsupported skills moved to conditional. Of 1,719 catalogued IDs, 6 are inherited executable references, 292 conditional, 267 discovery-only and 1,154 unsupported. Total mapped rose from 287 to 298. See inventory/execution.tsv delta_228 and evidence/volley-228/. Prior receipts apply only to the builds named. No evolution, Amatsu selector or stock reservation changes.

Compiled directly with JDK 21 against the patched .250 server. To build from source use Gradle in source/ with aciJar -PneoForgeServer=<patched-server-directory> -PcompileAddons=<dependency-directory>. Dependencies are external. No full-pack, human client, multiplayer or live qualification.
