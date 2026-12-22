# ACI .252 | Scoped School Zones Lab

Private dedicated-server qualification for Minecraft 1.21.1, Java 21, NeoForge 21.1.250 and the exact 11 companions in evidence/companions.sha256. Not a Vance release, live mutation or multiplayer/client qualification. Install only under the prior safe isolation procedure.

The new paths are off by default. Opt in with enabled=true, verifiedSkillDefaults=true, legacyNativeAdapters=false, experimentalNightmaresMagic=true and experimentalScopedSchoolZones=true in config/tensura_aci.properties. Use only one ACI JAR.

An already-known, permanent, unmastered skill on a wild adult Tensura Goblin is required. The test staged skill ownership; ACI grants none. The original adult unowned vanilla Zombie must be a mutual foe, in range and line of sight. Sanctuary also requires a wounded caster. Its native healing is deliberately limited to that caster, not party-wide. Night has a native targeted centre; Sanctuary centres on the caster. Both reuse the provider's original zone creation, cost, cooldown and timed pulses.

| Skill | Native cost / cooldown | Verified effect in the isolated witness |
| --- | --- | --- |
| Holy Devil Sanctuary | 15,000 magicules / 18 s | 352.0 direct HP; tensura:holy_damage=40; 2420 HP self-heal in 5 native pulses |
| Night Without Stars | 78,000 magicules / 60 s | 912.0 direct HP; tensura:true_blindness=60 |

The native target lists remain the source of eligibility. Only the original foe can be affected, and only the Sanctuary caster can receive healing. An original foe displaced inside Night was pulled while the scoped bystander stayed still; the unmarked control also moved its nearby bystander. No damage, status, movement or healing from these scoped zones was observed in bystanders. A late wall, target switch, out-of-radius foe or changed ownership stops later pulses. Earlier effects naturally persist. The unmarked manual stock paths are unchanged and were deliberately tested on the same positions. No terrain edits are performed by either new lane.

213 cases across four clean isolated boots (43 enabled, 43 default-off, 43 manifest-rename mismatch, and 84 .251 Molding regressions). 392 of 1,719 mapped (386 conditional, 6 references); 267 discovery-only; 1,060 unsupported; 705 races unchanged. .138 and the .216 combined profile are unchanged. No changes to live Vance or GitHub.
