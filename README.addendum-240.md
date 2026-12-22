# ACI .240 | Scoped Slayer Slams Lab

Private server-side build for Java 21, Minecraft 1.21.1 and NeoForge 21.1.250. It uses the exact 11-companion evidence manifest, not the historical Vance release candidate.

Set enabled=true, verifiedSkillDefaults=true, legacyNativeAdapters=false, experimentalNightmaresMagic=true and experimentalScopedSlayerSlams=true in tensura_aci.properties. The last flag defaults off; the prior independent Slayer Slam and Rush flags are not required.

## Verified native behavior

The stock caster-centered SlamArt runs on an unowned adult Goblin with the exact permanent, already-learned skill and mutual unowned adult vanilla Zombie foe. Native candidates are filtered only when the original foe is present; ACI neither grants a skill nor manufactures a target. One 1,300-magicule debit, no aura, one native split-damage pair and an observed five-second cooldown. The caster does not teleport. Other living entities inside the same native query receive no damage, status, knockback or healing. Below two blocks the route abstains and ordinary stock melee continues. The separate unmarked native control still affects both entities normally.

| Skill | Observed native effect on the fixture | Coverage |
| --- | --- | --- |
| Gravity Dragon Fist | 105 HP, heavy gravity (59 ticks), 0.57 blocks/t pull | new mapping |
| Gravity God Press | 105 HP, heavy gravity (59 ticks), 0.76 blocks/t pull | new mapping |
| Arcane Dragon Fist | 150 HP, fear (39 ticks), 0.99 blocks/t push | requalified, not counted again |
| Blood Devil Reap | 119.424 HP, bleeding (59 ticks), 1.19 blocks/t push, caster healed 10.00 HP | requalified, not counted again |

A wall, expired foe, ownership, Sentient, unavailable skill, occupied slot, low budget, native cooldown or mismatched stack can reject the ACI route. If the damage callback adds a wall, the already-committed native damage and cooldown stay, but later status and pull are blocked. Native fictional Fission and Sky God Dance were not added: those branches require distinct qualification. The old Slayer Slam implementation and its option remain available unchanged when this new route is not enabled. .239 Rushes passed the isolated carryover run.

Four clean dedicated tests cover 140 scenarios: three 31-case Slam passes (exact opt-in, flag absent, renamed companion), and 47 carryover Rush cases. Fixtures stage known skill knowledge through native storage; these are not proof of natural acquisition or graphical/full Vance qualification. Live Vance and GitHub unchanged.

Coverage: 358/1,719 mapped (6 reference executable, 352 conditional), 267 discovery-only, 1,094 unsupported; 705 catalogue races unchanged. This archive contains only ACI's own JAR, source, inventories and evidence.
