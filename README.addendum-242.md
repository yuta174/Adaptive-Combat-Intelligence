# ACI .242 | Scoped Slayer Bursts Lab

Private Minecraft 1.21.1 dedicated-server test build for Java 21 and NeoForge 21.1.250 with the exact 11-companion manifest. This is not a Vance release.

Enable enabled=true, verifiedSkillDefaults=true, legacyNativeAdapters=false, experimentalNightmaresMagic=true and experimentalScopedSlayerBursts=true in tensura_aci.properties. The last flag defaults off. The tested adult unowned Goblin already held the spell via native storage; natural acquisition and full graphical client behavior are not established.

| Skill | Observed native outcome | Single native debit / cooldown |
| --- | --- | --- |
| Space Devil Annihilation | 820 HP, spatial blockade (80 ticks); 18 ticks after debit, observed incoming velocity 0.148 blocks/tick during native pull | 80,000 MP / 60s |
| Gravity God Event Horizon | 780 HP, heavy gravity (160 ticks); 40 ticks after debit, observed incoming velocity 0.118 blocks/tick during native pull | 80,000 MP / 60s |
| Gravity God Moonfall | 950 HP, heavy gravity (120 ticks); 60 ticks after debit, observed incoming velocity 0.088 blocks/tick during native pull | 90,000 MP / 90s |
| Wood Dragon World Tree | 790 HP, vine rooted (30 ticks); 20 ticks after debit, no native pull; baseline AI movement only | 80,000 MP / 60s |
| Wood Dragon Verdant Serpent | 900 HP, vine rooted (60 ticks); 45 ticks after debit, no native pull; baseline AI movement only | 85,000 MP / 90s |

The native wind-up, delayed ground point, pull (where provided), impact, split native damage pair, status and cost were preserved. ACI verifies the intended ground point is the original unowned adult vanilla Zombie's location when the spell releases, and only acts on that foe when it is in the original native collection. It never pushes or pulls bystanders, assigns a skill, or builds a terrain field. The independent unmarked native control retains stock multi-target pull and impact. After a genuine launch, a new wall, ownership change, the foe leaving the burst or a momentary lost target permanently retires that one ACI record without refunding its already-paid magicules; no later damage or status leaks. The separate fictional persistent hazard and gild/encasement branches were withheld. No live Vance or GitHub changes.

146 isolated scenarios over four clean dedicated runs: exact opt-in, absent flag, renamed hashed companion, and .241 line carryover. Coverage: 365 of 1,719 mapped (359 conditional, 6 reference executable), 267 discovery-only, 1,087 unsupported; 705 catalogue races unchanged. ZIP includes full ACI source, evidence, inventory and only ACI's JAR.
