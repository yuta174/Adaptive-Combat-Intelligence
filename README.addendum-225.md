# ACI 0.1.225 Spatial Recovery and Restraints | private lab

Built from .223. Five additional conditional IDs in two shared native handlers. No new default promotions. The .224 Heat Wave experiment is excluded because its affected area was not safely established.

|Skill IDs counted once|.223|.225|
|---|---:|---:|
|Executable references on the earlier pinned base profile|6|6|
|Conditional routes|243|248|
|Discovery only|267|267|
|Unsupported|1203|1198|

See inventory/execution.tsv, especially delta_225. Mapped IDs rise from 249 to 254 of 1,719. These are policy classifications across profiles. They do not count successful casts or imply every mode works. The six references are inherited. No .225 gameplay qualification.

## Installation

Back up the isolated server. With it stopped, replace the previous ACI JAR with only the JAR in server/ under mods/. Leave clients unchanged. Target Java 21, Minecraft 1.21.1 and NeoForge 21.1.250. Both new routes require the pinned Tensura Reincarnated 2.0.1.5, ManasCore 4.0.0.2, TR Nightmare 1.0.6.6 and NightmareUtils 0.1.0 with their dependencies. No dependencies bundled. For source builds use Gradle in source/ with aciJar -PneoForgeServer=<patched-server-directory> -PcompileAddons=<dependency-directory>.

Merge only the desired keys in config/tensura_aci.properties, then restart. Both new switches default to false. The existing experimentalNightmaresMagic switch also permits other eligible Nightmare magic. Leave it off for Tensura-only cleansing.

```properties
enabled=true
verifiedSkillDefaults=true
legacyNativeAdapters=false
experimentalSpatialRecovery=true
experimentalNativeRestraints=true
experimentalNightmaresMagic=true
```

## Eligibility and limits

Only permanent learned skills on eligible adult Goblins, Orcs, evolved Lizardmen or unowned Barghests, Giant Bears and Horned Bears. Existing ownership rules require a valid present owner for tamed actors. Unmounted, active combat with a mutually hostile, unowned non-neutral enemy mob in sight within 12 blocks. Existing native ownership and Sentient reservations apply. No acquisition, naming, evolution, stock AI or player-targeting changes. No claim of natural acquisition by any listed species.

* Spatial Domination mode 1 and Spacetime Manipulation mode 3 press the native self-cleanse only with the correct learned mode tag, a positive severance amount and enough magicules for the full native integer quote. No shift or training branch. Spacetime requires the Nightmare magic switch.
* Chrono Lock, Crystal Prison and Bubble Prison use mode 0 native chants and native target selection. Range must exceed four blocks and stay within both native reach and 12 blocks. Only exact adult vanilla Zombies or Skeletons on ground outside water and lava. Both native prison queries must be clear. No player, area or fallback victim. Crystal shatter and bubble damage or expiry remain under native control after release. ACI does not cancel a committed native effect on later retargeting or inspect private time-freeze state.

Native handlers own payment, effects, mastery and cooldown. No manual debits. Outstanding in-game checks include eligibility after learning, interruption, single charges, actual cooldown and expiry, stock coexistence, adverse retargeting, and progression after reload. Keep opt-ins disabled outside an isolated trial. Prior evidence and instructions refer only to their named builds.
