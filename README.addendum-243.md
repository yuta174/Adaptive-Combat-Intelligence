# ACI .243 | Scoped Slayer Zones Lab

Private Minecraft 1.21.1 dedicated-server build for Java 21, NeoForge 21.1.250 and the exact 11-companion manifest. This is not a live Vance release.

Set enabled=true, verifiedSkillDefaults=true, legacyNativeAdapters=false, experimentalNightmaresMagic=true and experimentalScopedSlayerZones=true in tensura_aci.properties. The new flag defaults off. Original mutual unowned adult vanilla Zombie foe only, and the unowned adult Goblin must already know the skill. Permanent skill knowledge was staged; no natural acquisition or full graphical Vance claim.

| Skill | Observed native outcome | Single native debit / cooldown |
| --- | --- | --- |
| Sand Devil Quicksand | 4 native pulses, 240 HP total, movement interference (40 ticks); 20 ticks between pulses | 15,000 MP / 16s |
| Sand Devil Great Storm | 8 native pulses, 770 HP total, movement interference (60 ticks); 10 ticks between pulses | 78,000 MP / 60s |
| Gravity Dragon Collapse | 7 native pulses, 780 HP total, heavy gravity (80 ticks); 10 ticks between pulses | 80,000 MP / 60s |
| Dark God Eclipse | 4 native pulses, 288 HP total, true blindness (60 ticks); 20 ticks between pulses | 16,000 MP / 18s |
| Space Devil Pocket | 4 native pulses, 240 HP total, spatial blockade (60 ticks); 20 ticks between pulses | 16,000 MP / 18s |
| Gravity God Well | 10 native pulses, 200 HP total, heavy gravity (60 ticks); 20 ticks between pulses | 15,000 MP / 20s |
| Gravity God Accretion | 12 native pulses, 700 HP total, heavy gravity (80 ticks); 10 ticks between pulses | 70,000 MP / 60s |

The provider retains the original aim, fixed center, pull, scheduled cadence, damage, status and mastery. ACI tracks its own exact runtime zone record and filters only its stock pull and damage collections to the original foe. No bystander damage or pull, terrain edits or new hazards; no aura charges. The unmarked native control still pulls and hits multiple entities, with three measured 20-tick-spaced pulses when the manual test invokes release after the age-zero phase. ACI keeps the configured native pulse budget and cadence; a pulse pair is not two casts. A new wall, a foe that leaves the radius, even a brief target loss, or an ownership change cancels the entire remaining ACI-owned duration, leaving the original native debit, cooldown and any already-committed pulse. A wall created during a native hit vetoes that pulse's later status and all future pulses. Distinct stock hazard, Gild, healing and freeze paths were not generalized.

171 isolated scenarios across four clean boots: three 45-case ZoneArt checks (exact opt-in, absent flag, renamed hashed companion) and 36 prior BurstArt carryover cases. Coverage: 372 of 1,719 mapped (366 conditional, 6 reference executable), 267 discovery-only, 1,080 unsupported, 705 catalogue races unchanged. No live Vance or GitHub changes.
