# ACI .232 | Scoped Slayer Shots

Private server-side lab for Java 21, Minecraft 1.21.1 and NeoForge 21.1.250. The seven new routes are restricted to the exact eleven companion JARs listed in evidence/companions.sha256. They are not live Vance defaults.

```properties
enabled=true
verifiedSkillDefaults=true
legacyNativeAdapters=false
experimentalNightmaresMagic=true
experimentalSlayerShots=true
```

The new switch defaults to false. The earlier Slayer Channels switch is independent. To try this privately, stop the isolated server, replace its single ACI JAR and merge the settings. Do not change production.

## What changed

The scoped release/impact system now handles actual native traveling shots, their flight collision checks and terminal splash across three TR Nightmare engines. The native shot still chooses its trajectory, strikes, sounds, status timing, block collision, fan geometry and cost. ACI only removes unrelated living entities from its own shot's native collision and splash results. It will not apply a shot to a bystander, restore lost targeting after retargeting, or create an extra effect. A wall can still intercept a shot. No pull, split, terrain-editing or unbounded variant was admitted.

Only an already learned permanent mode-0 skill on an eligible adult unowned Goblin fighting its original unowned adult vanilla Zombie qualifies in this narrow lab. Other stacks, native controllers, ownership conflicts, blocked paths and absent skills are left alone.

|Skill|Native mechanism|MP|Cooldown (s)|
|---|---|---:|---:|
|Blood Devil Lance|SlayerForms single traveling shot|18,000|14|
|Sand Devil Cannon|SlayerForms fan and scoped splash|18,000|14|
|Gold Devil Coins|SlayerForms fan|1,400|5|
|Wood Dragon Thorn Volley|SlayerForms fan|18,000|14|
|Light God Spear|SchoolSlayerArts traveling spear|16,000|12|
|Holy Devil Lance|SchoolSlayerArts traveling spear|18,000|14|
|Black Lightning Cannon|GodSlayerArts traveling ball and scoped splash|20,000|14|

## Evidence and limits

Every listed skill damaged the intended foe with one native release and one debit in isolated tests. Controls covered late crossing and splash bystanders, stone-wall interception after payment, original-target withdrawal and reacquisition, already-active native shots, and off/renamed-companion runs. The .231 beam and cone family also passed unchanged. Staged permanent learning in native storage is fixture setup, not proof that these skills are naturally acquired. No human clients, full modpack or live Vance test. Exact profile selectors and progression are unchanged.

Coverage: 318 of 1,719 mapped across profiles, with 6 reference executable, 312 conditional, 267 discovery-only and 1,134 unsupported. The 705-race inventory is unchanged. See evidence/slayer-shots-232 and inventory/execution.tsv. ACI's own JAR, source and evidence only; no third-party binaries.
