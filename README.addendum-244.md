# ACI .244 | Scoped Slayer Coatings Lab

Private Minecraft 1.21.1 dedicated-server build for Java 21, NeoForge 21.1.250 and the exact 11-companion manifest. This is not a live Vance release.

Set enabled=true, verifiedSkillDefaults=true, legacyNativeAdapters=false, experimentalNightmaresMagic=true and experimentalScopedSlayerCoatings=true in tensura_aci.properties. The new flag defaults off. The tested unowned adult Goblin already knew the spell via native storage and had an original mutual unowned adult vanilla Zombie opponent. Neither natural acquisition nor graphical/full Vance behavior is established.

| Skill | Observed real melee outcome | Coverage |
| --- | --- | --- |
| Gravity Dragon Claw | 104.8 total HP (ordinary contact plus native bonus pair); heavy gravity (60 ticks) | new mapping |
| Gravity God Heavy Hand | 107.4 total HP (ordinary contact plus native bonus pair); heavy gravity (60 ticks) | new mapping |
| Light God Radiant Fist | 137.9 total HP (ordinary contact plus native bonus pair); flashed blindness (60 ticks) | requalified, not counted again |
| Dark God Nightfall Claws | 115.9 total HP (ordinary contact plus native bonus pair); true blindness (60 ticks) | requalified, not counted again |
| Holy Devil Fists | 140.9 total HP (ordinary contact plus native bonus pair); holy damage (60 ticks) | requalified, not counted again |
| Crystal Devil Gauntlets | 128.9 total HP (ordinary contact plus native bonus pair); fragility (60 ticks) | requalified, not counted again |
| Sand Devil Fang | 104.8 total HP (ordinary contact plus native bonus pair); movement interference (60 ticks) | requalified, not counted again |
| Wood Dragon Fist | 104.8 total HP (ordinary contact plus native bonus pair); vine rooted (60 ticks) | requalified, not counted again |
| Space Devil Void Edge | 107.4 total HP (ordinary contact plus native bonus pair); spatial blockade (60 ticks) | requalified, not counted again |

The provider owns the coating and its 15-second lifetime, one 6,000-magicule activation (zero aura), 25-second cooldown, ordinary melee, split bonus damage and status. ACI tags the original native coating record, limits only its extra melee components to the original opponent and validates independently when the native queued bonus is due. Ordinary melee damage to a separately struck bystander remains ordinary; the separate stock-owned control still coats both contacts. Two deliberately forced normal contacts in one tick get their two ordinary hits but only one scoped queue bonus. A temporary retarget, ownership change or expiry cannot carry the coating to a later contact. Retargeting after the coating's status has already happened blocks the outstanding damage pair without rolling back the already-committed base damage, status, activation cost or cooldown. Different Gild, persistent hazard and linked cases were not broadened; the older independent SlayerArms implementation remains unchanged.

165 isolated scenarios across four clean dedicated .250 boots: three 40-case coating panels (exact opt-in, absent flag, renamed companion), and 45 previous ZoneArt cases. Coverage: 374 of 1,719 mapped (368 conditional, 6 reference executable), 267 discovery-only, 1,078 unsupported, 705 catalogued races unchanged. No live Vance or GitHub changes.
