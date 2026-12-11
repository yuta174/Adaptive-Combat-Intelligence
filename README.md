# Adaptive Combat Intelligence 0.1.35-dev (Kijin and Ogre experiment)

> **Development status (2026-12-11):** The latest tested development checkpoint is `0.1.102-wind-250-lab`. It has isolated dedicated-server and two-client qualification on NeoForge 21.1.250; the connected clients did not need ACI. Full Vance SMP qualification is still open. This repository's current source remains the older `0.1.35-dev` snapshot until the newer source is synchronized. This notice is not a release or installation recommendation.

ACI is a standalone NeoForge 1.21.1 addon for Tensura Reincarnated. It makes supported learned skills available to eligible mobs while their native AI retains targeting and movement. ACI remembers which attacks worked against each opponent.

## Installation

Replace the old ACI JAR. Use Java 21, NeoForge 21.1.262, Tensura Reincarnated 2.0.1.5 and ManasCore 4.0.0.2. The tested stack also includes Architectury 13.0.8, GeckoLib 4.9.3, SmartBrainLib 1.16.7 and TerraBlender 4.1.0.8. Tensura Another and Natural Evolution Framework are optional. Dedicated-server and client test coverage are documented separately. See the [verification report](verification.txt) for gameplay coverage.

## Usage

- **0.1.35 dev:** Owned Nightmares Kijin and Ogres join the experimental subordinate gate. ACI only casts a supported skill if NightmareUtils autocast is disabled or excludes that specific skill under its own config; the mod does not change the NightmareUtils config. Wild examples, unverified Ogre evolution stages, and automatic toggle management remain excluded.

- **0.1.34 dev:** Set `discoverUnusedMagic=true` to let healthy non-boss mobs favor a first attempt with an already-learned, supported combat spell at zero mastery. This never grants a skill, bypasses a cast condition, changes the preset, or accelerates the charge. The normal AI still chooses the best move. The trial bonus is bounded per mob session and off by default.

- **0.1.33 dev:** Base spell adapters and projectiles reuse a shared native casting profile. Spiritual Lightning Lance is the first additional move on this path. The projectile opt-in still applies. No new required dependency.

- **0.1.32 candidate:** Nightmares opt-in adds Fire God Pyre Ward and Sky God Gale Wall as learned defensive casts. ACI does not recast or overwrite an active native Slayer ward. The startup log reads the version from loaded mod metadata.

- **0.1.31 candidate:** All eight learned Make Grappling Hook variants can use native grappling to close on a hostile mob along a safe ground route. ACI leaves manual block grapples alone, rejects a blocked route, gap or a different first hit, and stops the exact tracked tether when its original foe is no longer eligible. This does not grant arbitrary traversal or change players' grapples.

- **Added in 0.1.30:** The eight learned Make Unlimited forms can run with the Nightmares magic opt-in. An ACI cast focuses on one hostile that the native form would hit, retains the native pulse and damage cycle, and records at most one actual-hit observation. It won't retarget later shots, hit through new cover, or continue after the cast expires. The server limits concurrent ACI forms. Manual use is unchanged.

- **Added in 0.1.29:** With the Nightmares magic opt-in, mobs can deploy the eight learned Make Ramparts against a nearby ranged mob. Their wall blocks eligible shots from that opponent, but does not push living entities or intercept other projectiles. Manual walls retain their native behavior.

- **Added in 0.1.28:** With the Nightmares magic opt-in, eligible mobs can use eight learned Make Prisons against ordinary hostile vanilla mobs. ACI does not imprison players or bosses and does not override immunity to forced movement. The mob must aim at the correct target. ACI keeps native damage, movement restraint and cooldown, then leaves the target a shared grace period before any other ACI caster can use Prison on it. Existing manual casting remains unchanged.

- **Added in 0.1.27:** Eligible mobs can use all eight learned Make Saucers with the Nightmares magic opt-in. The native saucer travels out and back. ACI only lets it affect the original hostile if still eligible. The outbound and return legs can both land, but only one confirmed result updates history. Manual throws retain standard multi-target behavior.

- **Added in 0.1.26:** Eligible mobs can use the eight Make Twin Blades when they already know them and are fighting nearby. The native buff adds damage to regular melee hits without replacing movement or targeting. While a Blade buff is active, ACI won't overwrite it with another variant. ACI-created bonuses don't apply to non-hostiles or continue after replacing the exact learned skill. Manual use is unchanged.

- **Added in 0.1.25:** With `experimentalNightmaresMagic=true`, eligible mobs can use the eight learned Make Bows. ACI uses the native delayed strike path, does not pierce other targets, and rechecks the original hostile's range and line of sight at impact. Manual native bows still pierce as configured.

- **Added in 0.1.24:** With `experimentalNightmaresMagic=true`, eligible mobs can cast all eight learned Make Geysers. An ACI cast uses the native fixed ground impact and delay. Only the original, still-hostile target can receive damage, launch, or elemental effects, and that target can dodge by moving out of the area. Player and other non-ACI casts retain normal splash.

- **Added in 0.1.22:** The eight opt-in Make Cannons use Nightmares' native mob auto-fire. ACI keeps each armed burst aimed at the original opponent; range and hostility are checked before emission and impact. The native barrage is shut down if the target leaves range, becomes an ally, or the learned instance changes. Native shots from casts ACI did not start are unchanged.
 
- **New in 0.1.21:** Eligible mobs with the Nightmares magic opt-in can cast all eight learned Make Floors. The field stays at its original position. Only the original hostile can be affected. Changing teams or replacing the learned skill stops later effects. ACI records one confirmed control or damage observation per field.

- **New in 0.1.20:** With `experimentalNightmaresMagic=true`, eligible mobs can use learned Blood, Crystal, Gold, Ice, Sand, Shadow, Steel and Wood Make Hammer. The impact point is fixed when the cast releases. The original hostile can dodge the area, and ACI casts do not hit nearby bystanders. Casts ACI did not start retain their native area behavior.

- **New in 0.1.19:** With `experimentalNightmaresMagic=true`, eligible mobs can cast learned Blood, Crystal, Gold, Ice, Sand, Shadow, Steel and Wood Make Lance. ACI locks the volley’s original aim and only permits a late hit on its original target if that target is still hostile at impact. Out-of-range or blocked foes can still be missed. Native casts not started by ACI keep their behavior. 
- **New in 0.1.18:** With the Nightmares magic opt-in, a qualified mob can channel learned Healing Waters when it or its owner is injured. The native spell distributes healing to eligible allies within the native radius. ACI stops when the original recipient is no longer an eligible healing target, the spell cannot continue, or 40 held ticks have passed. The adapter declines native radii above 16 blocks.
- **New in 0.1.17:** Set `experimentalNightmaresMagic=true` on the server for the eight native Make Shield variants (Blood, Crystal, Gold, Ice, Sand, Shadow, Steel and Wood), Crystal Devil Carapace, and Sky God Restoration. This opt-in requires Nightmares 1.0.6.6. Mobs must already know the skill and meet the normal ACI and native conditions.
- A Make Shield faces the mob’s current enemy during casting and does not replace an active Make Shield. Carapace is self-defense only. Sky God Restoration heals and cleanses the caster or its injured owner only when the native targeting function selects that same recipient.
- This does not enable the other Arcane Slayer spells or blanket support for wild boss AI. ACI-started Make Bows are deliberately single-target; manual casting retains native piercing.

- **New in 0.1.16:** Set `expandedBuffs=true` for native self-use of Healthcare and Wind Protection during combat, plus Antidote when a caster has poison, weakness, or nausea and its native aim would select itself. Fatal Poison and ally cleansing are not enabled by this adapter.
- Set `experimentalProjectiles=true` for Fire Lance, Thunder Lance, and spiritual Lightning Lance in single-projectile mode 0. If an ACI cast loses its target while charging, it discards only its own prepared projectile. Uncommitted projectiles cannot hit, and saved uncommitted projectiles are rejected on reload. Rain and other modes are not enabled.
- Set `experimentalNightmaresSubordinates=true` to let owned Lesser, Greater and Arch Angels, Fallen, and Phantoms from Nightmares 1.0.6.6 use their known, supported abilities. Wild mobs of these types stay excluded. Default boss and Luminous protections are unchanged. This flag does not give the mob a skill or enable addon race evolution.
- Operators can use `/aci coverage <mob>` to inspect supported or missing modes for learned skills. It does not activate anything and respects the distinction between having an adapter and meeting runtime prerequisites. `coverage.tsv` in the source archive audits the loaded skill registry.

- With `experimentalProjectiles=true`, eligible mobs can cast their learned aspectual Water Cutter (`tensura:water_cutter_aspectual`) in single-shot mode. Spiritual Water Cutter and Fire Bolt use the same per-opponent learning system.

- With `cooperativeCombat=true`, subordinates normally leave a shared owner to one active charged heal at a time. An interrupted cast releases its reservation so a second healer can take over on its next eligible decision. An owner below 35% health can receive emergency backup. Instant native heals can still be used when no reservation blocks them. This flag is off by default.

- With `experimentalUniqueSkills=true`, a mob that owns Healer can use mode 0 on itself or an injured owner within five blocks. The owner must be in sight and be the exact native ray target. When the owner route fails, the mob can still heal itself if injured. The native ability consumes magicules and applies its own cooldown. This applies to existing eligible mobs.

- Ordinary mobs can cast at their native brain's attack target while the vanilla target is empty. ACI reads the brain memory without assigning it.
- Set `ownerProtection=true` to let an ordinary mob with no native target cast at its nearby owner's recent attacker. Retaliation uses the owner's native damage record for up to 100 ticks and applies a 24-block limit between each participant. The caster must have line of sight and be able to attack the target. ACI leaves the mob's target and navigation under its native controller. Boss casting remains subject to the existing restrictions.
- `/aci memory <mob>` lists current and saved combat scores. `/aci memory clear <mob>` erases both for the selected mob. These commands require permission level 2. Saved history is limited to 64 entries per mob; a crowded group of slots may evict an older entry. Saved memory can be inspected and cleared even when persistence is disabled. Projectile damage scores account for immediate health changes at impact. With persistent memory enabled, late impacts can still update the original opponent’s history after the mob switches targets. Later fire damage and other delayed effects are outside that measurement.
- `/aci disable <mob>` pauses ACI for one mob and cancels its ACI-owned held cast on the next native held tick. The block is stored with the mob. `/aci enable <mob>` clears the block and normal eligibility rules apply. Both commands require permission level 2.
- `/aci inspect <mob>` shows the current cast, profile, learned skills, supported modes and cooldowns.
- `/aci stats` reports the current dimension's last 200 completed server ticks, with separate timings for budgeted decisions and ACI-owned held callbacks. It excludes native mob AI, world simulation, and checks performed before a decision is admitted. The reported peak can exceed the configured decision time threshold because a cast already admitted completes its native work.
- Edit `config/tensura_aci.properties` and restart. `decisionsPerTick` defaults to 32 per dimension. `decisionBudgetMicrosPerTick` defaults to 1500 and accepts 0 to disable the time threshold while retaining the decision count cap. Existing held casts still get their validation steps. Due cohorts periodically change to reduce repeat starvation in crowded dimensions.
- Uriel's native self barrier requires `experimentalUltimateSkills=true` and `advancedUltimateSkills=true`. The mob must already own the skill. ACI skips the native mode while its positive barrier modifier remains in place. The older opt-in flags and defaults are listed in the [development history](CHANGELOG.md).

## Install on a test world and roll back

1. Back up your world and the server’s `config/tensura_aci.properties` before replacing an existing JAR. Do not put two ACI versions in the same `mods` folder.
2. Boot with defaults first. Check the server log for ACI initialization and use `/aci coverage <mob>` to see that mob’s learned abilities and their supported modes. This does not grant the skills.
3. Optional Nightmares magic stays off until enabled in the server config and the server is restarted. Prefer a disposable world when combining new mods or enabling evolution.
4. To stop ACI, set `enabled=false` and restart, or use `/aci disable <mob>` for one mob. To roll back, stop the server and restore the prior JAR and config. Restore the world backup if you need to undo progression or other gameplay effects already applied in the save.

## Build and test

Use Java 21 and the included Gradle 9.2.1 wrapper. Install the [NeoForge 21.1.262 server](https://maven.neoforged.net/releases/net/neoforged/neoforge/21.1.262/neoforge-21.1.262-installer.jar) and place the base mods in the server mods directory. Provide NEF 0.1.0-dev and TR: Nightmare 1.0.6.6 for compilation via the server mods or the compile-addon directory. Both are optional at runtime.

```sh
./gradlew build -PneoForgeServer=/path/to/server -PcompileAddons=/path/to/addons
tools/test-installed.sh /path/to/server /path/to/addons /path/to/empty-fixture base
```

The result is `build/libs/tensura_aci-0.1.35-dev.jar`. Windows can use `gradlew.bat`. The test script runs `base`, `full`, `crowd`, `targets`, `support`, `squad`, `restart`, `bosses`, `adaptation`, `switching`, `shared-caster`, `kijin`, `coverage`, `nightmares-family`, `nightmares-lances`, `nightmares-hammers`, `nightmares-cannons`, `nightmares-geysers`, `nightmares-bows`, `nightmares-blades`, `nightmares-saucers`, `nightmares-prisons`, `nightmares-ramparts`, `nightmares-unlimited`, `nightmares-unlimited-cap`, `nightmares-grapples`, `nightmares-floors`, `nightmares-floor-damage`, `nightmares-waters`, `patch` and unmodified `load` and `nightmares-load` scenarios. Its test copy includes fixtures that stay out of the distribution JAR. The full scenario also requires NEB 2.0.0.3, Nightmares 1.0.6.6, Nightmare Utils 0.1.0, Better Subordinates 1.2.4 and NEF 0.1.0-dev. The patch scenario additionally loads Luminous Asmodeus Patch 0.1.1-dev. The bosses scenario requires Nightmares and Nightmare Utils.

## License

Original ACI source code and associated documentation are licensed under the [MIT License](LICENSE). Third-party components, including Gradle wrapper materials and external mod dependencies, retain their respective licenses and notices. The MIT license does not grant rights to redistribute third-party mods or assets. See [CONTRIBUTING.md](CONTRIBUTING.md) for contribution terms.
