# ACI 0.1.247 | Paired Gravity Lab

Private server-only build for Minecraft 1.21.1, Java 21, NeoForge 21.1.250. Replace the earlier ACI JAR with the single JAR in server/ on a stopped, isolated server. Match all 11 names and hashes in evidence/companions.sha256. Add these entries to config/tensura_aci.properties and restart.

```properties
enabled=true
verifiedSkillDefaults=true
legacyNativeAdapters=false
experimentalNightmaresMagic=true
experimentalScopedSlayerGravityCones=true
experimentalPairedGravityModes=true
```

Omit the last line or set it to false to retain plain cones. No separate Arms switch required. The new switch defaults off. ACI uses an accepted cone chant to request its matching native mode and closes its own toggle on the caster when the chant ends. No autonomous learning or skill grants were added.

| Already learned mode | Already learned attack | Uninterrupted target damage |
|---|---|---|
| Gravity Dragon Force | Gravity Dragon Roar | 232 → 324.8 HP |
| Gravity God Divine Aura | Gravity God Bellow | 232 → 324.8 HP |

The caster must be an unowned adult Tensura Goblin with permanent skills, an unmastered cone, no stock reservation and a mutual unowned adult vanilla Zombie opponent. Grounded combat, clear native aim, 5–12 blocks for pairing and no player within 32 blocks. Native interaction, cooldown, toggle veto and resource checks apply. Budget includes activation, conservative upkeep, attack and 10% maximum magicules in reserve. No matching mode, insufficient extra budget, toggle veto or mode cooldown leaves an eligible plain cast available.

Observed per complete paired cast at eight blocks: one toggle on and off, 30,000 for the mode plus 14,000 for the cone, zero aura, four pulses at five-tick intervals, 60 ticks Heavy Gravity and 10-second cone cooldown. Native upkeep may depend on timing. Late obstruction or target loss after mode activation retained its 30,000 debit but prevented the cone debit and hits. No refunds. A wall introduced at first damage allowed one pulse without Heavy Gravity. No observed collateral from ACI in the side probes.

Dedicated fixture only. No connected clients, full pack, natural acquisition, long-duration upkeep or evolution runs. See evidence/paired-gravity-247. Inventory of 1,719 now includes 374 conditional (+2), 6 reference executable, 267 discovery-only and 1,072 unsupported (−2). These categories span different profiles. Prior receipts describe their original builds.
