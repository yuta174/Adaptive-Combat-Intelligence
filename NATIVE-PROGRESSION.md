# Native progression engineering notes

> **Historical document:** this file contains earlier ACI 0.1.129 development instructions and must not be treated as the current 0.1.289 configuration guide. The current checkpoint and qualification limits are in [BUILD-REPORT-v289.md](BUILD-REPORT-v289.md). Do not copy old experimental properties into a newer build without checking its own config schema.

## Current v0.1.289 checkpoint

The v0.1.289 lab verified native Tensura force-evolution interoperability for qualified ACI NPC races and the Ascension 3.0.1 subordinate Evolve/Check interface. See the build report for exact behavior, test conditions, artifact hashes and remaining limitations.

# ACI 0.1.129 native progression preview

This development snapshot compiled under Java 21 against NeoForge 21.1.262. Runtime behavior is unverified. Use a disposable world. Earlier gameplay evidence applies only to its original versions. Keep backups of worlds and configurations before testing, since replacing the JAR does not reverse native progression.

## Install and configuration

Use Minecraft 1.21.1, Java 21, NeoForge 21.1.250 or 21.1.262, Tensura Reincarnated 2.0.1.5 and ManasCore 4.0.0.2 with compatible dependencies. Install one ACI JAR on the dedicated server only. Clients need the normal content mods. The experimental options are off by default. With the server stopped, merge the following into config/tensura_aci.properties to try the integrated profile.

```properties
enabled=true
verifiedSkillDefaults=true
legacyNativeAdapters=false
experimentalRotateLearnedSkills=true
experimentalNightmaresMagic=true
experimentalMakerFamilies=true
experimentalPackCasting=true
experimentalFieldCasters=true
experimentalFieldEnhancements=true
experimentalFieldRecovery=true
autonomousProgression=true
experimentalNormalBranches=true
experimentalAddonBranches=true
experimentalNpcOrigins=true
experimentalNativeCombatArts=true
experimentalPackArts=true
experimentalEvolvedDragonMode=true
experimentalNativeMobBarriers=true
experimentalFieldSupport=true
expandedBuffs=true
experimentalTempestStarLightning=true
```

## NPC progression

With NEF absent, the optional origin step fills an empty race attachment via the ManasCore API for exact native Goblins, Lizardmen, unevolved Orcs and lesser, greater or arch daemons that pass the ordinary NPC gates. Goblins and Lizardmen use their native Hobgoblin or Dragonewt flags. It waits at least 200 entity ticks, requires an idle healthy adult and leaves existing attachments in place. Binding and evolution occur on separate passes. Naming is left to the original mod. No name, EP, item, ability or awakening is manufactured by ACI.

Normal progression follows the entity's live branch list. ACI requires a compatible class profile, all supported criteria fulfilled and at least 100% finite native progress. EP, physical body, ability and naming criteria are supported. Ties use a ready native default or wait. Branch data is rechecked before RaceHelper is called. An enabled NEF provider takes precedence and uses its own API. Its separate bindNativeRaces option is unchanged.

Race attachment and NPC model state can differ. ACI never invokes a naming animation or duplicates its rewards to force visual parity. The existing entity remains in place. Native callbacks can change attributes and abilities. Check retained skills, ownership and persistence before using any valuable world. Postcondition checks cannot undo native mutations. Use /aci evolution-paths <mob> to inspect without committing.

## Combat

The companion casting path requires pinned Tensura, ManasCore, TR Nightmare 1.0.6.6 and NightmareUtils 0.1.0. Eligible Goblins, Orcs and evolved Lizardmen require actual learned skills, valid owners when tamed and a mutual hostile mob fight. Stock reservations still win. The new combat-art route admits the existing combined Reinforced Barrier, Diamond Path, default Magic Aura, Sacred Haki coat and Demon Lord Haki coat. Learned Dragon Mode uses an evolved Lizardman. Barrier and Magic Barrier use eligible Goblins and Orcs. Existing range, mode, active-effect, aura, magicule and cooldown checks still apply. The configuration also selects earlier Make, healing, field support, enhancement, mental and Tempest Star Wolf paths. Automatic scanning pages through large learned collections. A registered ID alone cannot start a cast.

Optional provider authors can opt into experimentalAddonSkillBindings=true and, where necessary, experimentalAddonEntityBindings=true. Register exact synchronous native magic profiles and supply the ownership callback for custom entities through AciApi. The new path recognizes the actual registered adapter without enabling legacy mode. No unknown release method is called by convention. Provider registrations are separate from registry discovery.

## Build

Run Gradle with Java 21 using the original build.gradle and settings.gradle. Supply an installed patched NeoForge 21.1.262 server tree, its libraries, mods and MixinExtras module, plus the compile-only optional dependencies including tensura_nef 0.1.0-dev. No dependencies are redistributed.

```sh
gradle aciJar -PneoForgeServer=/path/to/server -PcompileAddons=/path/to/deps
```
