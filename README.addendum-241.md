# ACI .241 | Scoped Slayer Lines Lab

Private Minecraft 1.21.1 dedicated-server build for Java 21 and NeoForge 21.1.250 with the exact 11-companion manifest. It is not a Vance release and does not alter the historical Vance candidate.

Set enabled=true, verifiedSkillDefaults=true, legacyNativeAdapters=false, experimentalNightmaresMagic=true and experimentalScopedSlayerLines=true in tensura_aci.properties. The last flag defaults off; the legacy Slayer Volley route remains available separately. The mobs in the test already held their skills via native storage. This does not verify natural acquisition, all addons, or graphical Vance play.

| Skill | Observed native outcome | Single native debit / cooldown | Mapping |
| --- | --- | --- | --- |
| Gravity Dragon Wing | 100 HP, heavy gravity (40 ticks); 3 tick(s) after debit, vertical launch peak 0.42 | 1,400 MP / 5s | new mapping |
| Gravity God Fault Line | 240 HP, heavy gravity (60 ticks); 2 tick(s) after debit, vertical launch peak 0.00 | 16,000 MP / 14s | new mapping |
| Sand Devil Spears | 100 HP, movement interference (40 ticks); 3 tick(s) after debit, vertical launch peak 0.42 | 1,400 MP / 5s | requalified, not counted again |
| Space Devil Rift | 100 HP, spatial blockade (40 ticks); 3 tick(s) after debit, vertical launch peak 0.42 | 1,400 MP / 5s | requalified, not counted again |
| Wood Dragon Root Spear | 100 HP, vine rooted (40 ticks); 3 tick(s) after debit, vertical launch peak 0.42 | 1,400 MP / 5s | requalified, not counted again |
| Crystal Devil Fault | 240 HP, fragility (60 ticks); 2 tick(s) after debit, vertical launch peak 0.52 | 16,000 MP / 14s | requalified, not counted again |
| Arcane Dragon Wing | 150 HP, fear (40 ticks); 3 tick(s) after debit, vertical launch peak 0.42 | 1,600 MP / 6s | requalified, not counted again |

The provider owns the advancing line, split damage, movement, status and timing. ACI verifies exact native start and endpoint, tracks only its own queue record, and accepts only the original mutual unowned adult vanilla Zombie foe of the unowned adult Goblin if it is in the current native result. The native knock-up branch stays off for Gravity God Fault Line. No aura charge, no bystander and no terrain edits. A new wall, one-tick loss of foe or newly owned target after a genuine launch retires only that ACI line, leaving the already-earned native release mastery, cost and cooldown. A wall before debit or an unsupported skill causes no native charge. If a damage callback places a wall, the already hit foe retains the damage but not the follow-up effect or launch. The independent unmarked native control still hits both targets.

145 isolated scenarios across four clean boots: three 38-case line runs (opt in, flag absent, and renamed hashed companion) and 31 prior Slam regression cases. Coverage: 360 of 1,719 mapped (354 conditional, 6 reference executable), 267 discovery-only, 1,092 unsupported, 705 catalogued races unchanged. No live Vance or GitHub changes. ZIP includes full ACI source, evidence, inventory and only ACI's JAR.
