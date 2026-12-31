# Native progression engineering notes

> **Current v289 reference:** this document preserves earlier ACI 0.1.129 engineering notes for historical context. They are not a current v289 configuration recipe. The v289 implementation and qualification boundary are documented in [BUILD-REPORT-v289.md](BUILD-REPORT-v289.md) and [RELEASE-NOTES-v289.md](RELEASE-NOTES-v289.md). Do not copy old experimental properties into a newer build without checking that build's own source and config schema.

## Current checkpoint: 0.1.289-integrated-lab

### Native Tensura force-evolution interoperability

The v289 lab integrates with Tensura's existing force-evolution command rather than globally changing RaceHelper behavior. Qualified ACI NPC race routes can be recognized and mapped to actual registered next forms. The integration resolves an existing supported origin where needed, prefers the native default branch, and refuses ambiguous branches instead of inventing a species choice.

An administrator may bypass an ordinary numerical EP-only gate with the native force-evolution command. This bypass does not waive special skills, mastery, awakening, ownership, boss history, item/event requirements, or unique world claims. Unrecognized entities and players retain stock command behavior. Physical-form transitions require native rewards to be enabled. This administrator path does not force ordinary automatic evolution.

The v289 build report records these isolated native transitions:

- Giant Ant → mysticism:hardshell_ant_insectar.
- Goblin → tensura:hobgoblin, with the physical form transition confirmed.

### Ascension 3.0.1 subordinate integration

The optional Ascension bridge enriches owner-authorized subordinate roster entries with the actual ManasCore race and last assessed native requirements. Unloaded entries are left untouched. Only a single-rule EP threshold is exported to the existing packet, using the provider's existing EP display.

The ACI client detail panel can show compact race/progression status in **Ctrl+L → Subordinates**. The normal Evolve action requires the current owner, the Ascendancy talent, provider pins, and live native prerequisites. It does not call the administrator force-evolution path or claim exceptional branches.

The isolated fixture denied an incorrect owner and missing talent. A low-EP ant did not evolve; at 5M base magicules it reached Hardshell Ant Insectar and retained ownership. The client fixture verified Evolve/Check visibility for a live ACI route and hid the control for stock no-route and dead rows. Human click-through remains unverified.

### v289 coverage and limits

- 1,334 / 1,719 scoped skill routes (77.6%); 385 remain outside the mapped route set.
- 705 / 705 conditional race classes, including six existing-holder-only profiles.
- Java 21 / Minecraft 1.21.1 / NeoForge 21.1.250 / Tensura Reincarnated 2.0.1.5 compilation and identity checks passed.
- Exact packaged JAR reached full-addon client texture-atlas startup and dedicated-server world-ready in the isolated lab.
- Full pinned addon set required. Base-only compatibility remains unresolved.
- Human UI click-through, broad gameplay, skill-by-skill behavior, and multiplayer protocol qualification remain open.
- No live Vance server or world changes.

### Current v289 build recipe

The v289 archive's build.gradle uses the base plugin and does not include a Gradle wrapper. It requires Java 21, a system Gradle installation, and an installed NeoForge production server directory. NeoForge version defaults to 21.1.250; the compile-addon directory defaults to deps.

From the extracted source/ directory:

    gradle aciJar -PneoForgeServer=/path/to/neoforge-server -PneoForgeVersion=21.1.250 -PcompileAddons=/path/to/deps

ManasCore 4.0.0.2 must be present in the compile-addon directory or the server's mods/ directory. The build uses the production server's patched NeoForge JAR, libraries, MixinExtras module, server mods, compile-addon JARs, and embedded ManasCore modules. Expected output:

    build/libs/tensura_aci-0.1.289-integrated-lab.jar

The build checks Java 21 and verifies that the NeoForge mod metadata version exactly matches the Gradle project version. A successful build does not establish gameplay or multiplayer qualification.

---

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
