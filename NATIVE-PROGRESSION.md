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

# Historical ACI 0.1.129 native progression preview

The remaining sections record the earlier 0.1.129 development snapshot. Its instructions and property names are preserved as historical notes only. They are not validated as a v289 configuration profile.

This development snapshot compiled under Java 21 against NeoForge 21.1.262. Runtime behavior is unverified. Use a disposable world. Earlier gameplay evidence applies only to its original versions. Keep backups of worlds and configurations before testing, since replacing the JAR does not reverse native progression.

## Historical 0.1.129 install and configuration

The old 0.1.129 notes referred to Minecraft 1.21.1, Java 21, NeoForge 21.1.250 or 21.1.262, Tensura Reincarnated 2.0.1.5 and ManasCore 4.0.0.2. Those settings are not a current v289 recipe. The experimental options below belong to the old snapshot only.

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

## Historical NPC progression

With NEF absent, the old optional origin step filled an empty race attachment via the ManasCore API for exact native Goblins, Lizardmen, unevolved Orcs and lesser, greater or arch daemons that passed the ordinary NPC gates. Goblins and Lizardmen used their native Hobgoblin or Dragonewt flags. It waited at least 200 entity ticks, required an idle healthy adult and left existing attachments in place. Binding and evolution occurred on separate passes. Naming was left to the original mod. No name, EP, item, ability or awakening was manufactured by ACI.

Normal progression followed the entity's live branch list. ACI required a compatible class profile, all supported criteria fulfilled and at least 100% finite native progress. EP, physical body, ability and naming criteria were supported. Ties used a ready native default or waited. Branch data was rechecked before RaceHelper was called. An enabled NEF provider took precedence and used its own API. Its separate bindNativeRaces option was unchanged.

Race attachment and NPC model state could differ. ACI did not invoke a naming animation or duplicate its rewards to force visual parity. The existing entity remained in place. Native callbacks could change attributes and abilities. Retained skills, ownership and persistence needed inspection before using any valuable world. Postcondition checks could not undo native mutations. The old command /aci evolution-paths <mob> was inspection-only.

## Historical combat and provider notes

The old companion casting path required pinned Tensura, ManasCore, TR Nightmare 1.0.6.6 and NightmareUtils 0.1.0. Eligible Goblins, Orcs and evolved Lizardmen required actual learned skills, valid owners when tamed and a mutual hostile mob fight. Stock reservations still won. The old combat-art route admitted the existing combined Reinforced Barrier, Diamond Path, default Magic Aura, Sacred Haki coat and Demon Lord Haki coat. Learned Dragon Mode used an evolved Lizardman. Barrier and Magic Barrier used eligible Goblins and Orcs. Existing range, mode, active-effect, aura, magicule and cooldown checks still applied.

Optional provider authors could opt into experimentalAddonSkillBindings=true and, where necessary, experimentalAddonEntityBindings=true. They registered exact synchronous native magic profiles and supplied the ownership callback for custom entities through AciApi. Provider registrations were separate from registry discovery.

## Historical 0.1.129 build notes

The old instructions used a NeoForge 21.1.262 server tree and the optional compile dependencies including tensura_nef 0.1.0-dev. This is not the current v289 target. For v289, use the recipe in the current section above and the actual v289 build.gradle.
