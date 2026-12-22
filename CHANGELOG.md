# 0.1.282 integrated lab — experimental (2026-12-22)

- Compiled 1,208/1,719 scoped execution routes (70.3%); +85 since v277.
- Native, earned NPC racial evolution enabled by default; 462 of 705 catalogued race class IDs have conditional profiles. No force-race command.
- Java 21, Minecraft 1.21.1, NeoForge 21.1.250. Not gameplay-verified or stable. See [build report](BUILD-REPORT-v282.md).

# Changelog

## 0.1.129 development snapshot

- Added guarded native casting paths, extended learned-skill selection and optional provider bindings.
- Added registry inventories and actor-specific branch inspection.
- Added optional NPC race binding and normal evolution with native prerequisites and provider reservations.
- Preserved the NEF bridge. See NATIVE-PROGRESSION.md for scope. Runtime qualification is pending.

## 0.1.102-wind-250-lab

- Adds learned, unmastered Wind Blade and Wind Cutter for ordinary unowned Zombies fighting eligible mobs on the pinned NeoForge 21.1.250 base profile.
- Uses native projectile casting and payment, including the Wind spirit requirement for Wind Blade. Preserves target revalidation and Nightmare's existing reservation guard.
- Two connected clients without ACI remained connected during the isolated Wind qualification. The same production JAR passed the Recovery and Full Recovery dedicated regression.
- Prior .101 coverage adds native Recovery and Full Recovery. This snapshot retains the previously tested native combat paths under their existing scope.
- This test prerelease covers the documented exact base stack.

## Earlier public development history


- Opt-in learned spell casting for owned Nightmares Kijin and Ogres, with per-skill separation from NightmareUtils autocast.

## 0.1.34-dev (first-use discovery experiment)

- Adds opt-in zero-mastery spell exploration for ordinary mobs, with native cast checks and a bounded trial budget.

## 0.1.33-dev (shared caster experiment)

- Ordinary direct spells and projectiles share a native casting profile. Audited mode metadata remains separate.
- Adds spiritual Lightning Lance to the experimental projectile catalog. Native charge and costs are unchanged.

# ACI development history through 0.1.6-dev

Experimental, independent prototype, not a merge of any other workspace. Target: Minecraft 1.21.1, Java 21, NeoForge 21.1.250, Tensura 2.0.1.5 and ManasCore 4.0.0.2. NEF 0.1.0-dev is optional at runtime. No dependency JAR modified. This has not run in Minecraft; use a disposable world first, install on both client/server initially.

## Scope
- Discovers learned skill IDs through ManasCore; scans at most 256 learned instances in a decision. Unsupported skills are not activated by ACI. Existing AI is untouched, and native held casts are not intentionally interrupted.
- Seven built-in adapters based on inspected classes: Mental Crush, Hypnos, Shadow Bind, Earth Jail, Healing, Recovery, Full Recovery. Actual skill configuration supplies targeting range; native activation, held ticks and release supply effects, charges, cooldown and mastery. ACI's exact held-object guard allows an owned cast to charge for the actual spell duration (up to 200 ticks), avoiding the short non-slot timeout without speeding up the spell. This guard does not change other held casts.
- Basic utility score includes cast time, health need and bounded encounter memory based on immediate observed physical/spiritual HP loss. This is a heuristic, not a reliable resistance classifier. No delayed damage attribution or persistence. Owner/self healing and team/owner checks, no ACI AoE/projectile casts by default. Native targeting and effects are still dependent on other mods' hooks.
- Defaults: ordinary vanilla/base Tensura mobs, subject to namespace/type exclusions. Known bosses and addon namespaces are excluded by default; explicit extra entity IDs can opt in. Luminous in NEB is always excluded to avoid duplication with the separate patch. Does not replace original goals or adjust stats.
- NEF progression is OFF by default. With NEF installed and autonomousProgression=true, idle eligible mobs can attempt seed, festival, hero awakening or one unambiguous ready race path. Native race binding is separately opt-in because it can affect stats. Multiple ready paths are deliberately left undecided in this build. No soul farming, new races or new awakening mechanics.

## Settings
After loading, config/tensura_aci.properties is generated. Restart after changing it. enabled, autonomousProgression, bindNativeRaces, debug, decisionIntervalTicks, decisionsPerTick (per level), entityNamespaces, extraEntityTypes, blockedEntityTypes. Default progression and binding are false. Default decision interval 20 ticks and budget 32 decisions per level per tick. Existing casts are processed separately, at most one tracked per mob. Log messages: `ACI 0.1.2-dev initialized`, `ACI cast started`, `ACI native release requested` (not proof of actual effect), `ACI disabled for mob`, `NEF progression requested`. First start/release per ability per entity is logged with a bounded set.

## API
`dev.tensura.aci.AciApi.recognized(LivingEntity)` lists learned IDs; `supports(ManasSkillInstance)` checks adapter presence; `register(ResourceLocation, Adapter)` registers release-driven single-target Tensura skill adapters. Register during mod setup before gameplay. Adapters must match the native target query, expose real cast time/range, and must not create area damage or unintended side effects. This API is experimental, not stable; callers must use server thread for entity operations. ACI will not blindly invoke arbitrary new skills.

## Validation and reproducibility
Java 21 offline compilation used the supplied original Tensura, ManasCore and NEF JARs; nested ManasCore libraries are extracted locally by the build script. NeoForge/Minecraft/mixin compile-time API signatures are represented by temporary stubs (not shipped in the built JAR). Maven DNS failed in this environment. No real game classes, server startup, mixin application, combat, NEF integration, or MSPT profiling tested. Twenty-one pure Java policy assertions passed. Run `./build-offline.sh /path/to/tensura.jar /path/to/manascore.jar /path/to/nef.jar` with Java 21. This is not a production NeoForge Gradle build.

## Initial smoke test
1. Back up a disposable world. Install both sides and confirm initialization in server log.
2. Give a disposable ordinary mob a supported spell using your existing Tensura ability grant commands and ensure sufficient energy. Let it attack an enemy. Search `latest.log` for `ACI cast started` and `ACI native release requested`; check actual health/effect, cooldown and energy consumption.
3. Try target switching, loss of sight, ownership change, target death, sitting, skill suppression and chunk unload. Check that casts cancel and native AI continues.
4. Test NEF on a separate copy only after verifying NEF's manual commands. Set autonomousProgression=true and optionally bindNativeRaces=true. Observe a mob with an existing race and satisfied evolution requirements, then verify skill/ownership preservation. Do not enable binding on a valuable subordinate until tested.
5. Report crashes and any unexpected behaviour. Remove ACI from both sides if needed; NEF evolution changes made before removal may persist.

## 0.1.1 development changes
- Added native self-buff adapters for Strength, Agility, Protection and Reinforcement (11 total). The four native release implementations branch to self when not sneaking; ACI does not change sneak state. Existing buffs suppress recasts; Hypnos and Shadow Bind likewise check their original status effect. Effect lookup uses cached native holder resolution and an adapter fails closed when resolution fails.
- Injured mobs and their owners can be considered for healing outside combat. No additional hostile attacks outside combat.
- Basic skill-driven intelligence profiles: instinctive by default, tactical with Sage or Thought Acceleration, analytical with Great Sage or a base-namespace Raphael ID if present. This does not provide Manas-specific profiles or alter native casting speeds. The profiles change learning and resource-efficiency weights, not stats.
- Energy-aware utility penalizes high costs relative to remaining magicules/aura, with a smaller penalty for emergency healing. Budget is spent on eligible active decisions rather than inactive mobs.
- Held guard checks server-thread context. Memory cap allows existing keys to continue updating. Missing target existence storage is handled in immediate damage observations.
- Static checks only: 21 pure Java policy assertions, real Tensura/ManasCore/NEF signatures, source and archive checks. No live verification of the four new buffs, effect resolution, mixin or NEF progression. Projectile/AoE safety, full intelligence profiles, additional Ultimate Skill adapters and persistent memory remain outstanding.
- Replace 0.1.0 with 0.1.1, do not install both. Existing config remains valid.

## 0.1.2 development changes
- Added the mastered self-defense mode (mode 1) of Earth Lock; terrain-changing mode 0 is deliberately unsupported. Existing 11 adapters retained.
- Five experimental projectile adapters: aspectual Fire, spiritual Fire Bolt, spiritual Water Cutter, spiritual Wind Blade, aspectual Wind Cutter. Only these inspected native release-driven spells are supported by this new projectile path. The AI's conservative selection ranges are 16–18 blocks, not native maximum projectile flight distances. Native effects, casting time, charges, cooldowns, damage and mastery remain in the original skill implementations.
- Projectile casting is OFF by default. Add `experimentalProjectiles=true` to config/tensura_aci.properties (existing configs may not have this key) and restart on a disposable world. Projectile casting is limited to a clear shot at the current hostile target; no leading moving targets, no homing, no AoE or arbitrary projectiles. For the exact known projectile types created synchronously during an ACI release, a marker records caster, owner snapshot, intended target and skill. Scoped mixins in native projectile collision and hit methods reject unrelated living targets, newly allied targets and ownership changes; leave original barrier-part collisions to native logic. Native terrain grief is disabled for marked projectiles. Original unmarked projectiles and original boss mechanics are not intentionally changed. Markers are stored in NeoForge persistent entity data; save/load behavior, reflection, redirected or copied projectiles, and other mods overriding native code are untested.
- Projectile memory uses the original hit method result for an intended target once per projectile, ignoring PASS. A miss is not falsely counted as damage resistance on release. A positive result can include applied effects rather than HP damage; not a perfect resistance classifier. Search `ACI projectile impact` for first observed hit per mob/skill; this is native result telemetry, not proof of HP loss.
- Verification: 27 pure Java policy assertions and 18 static archive/native class and method checks. All new runtime paths (including mixins, projectiles, Earth Lock, saving and allied targets) are untested. Existing limitations from previous versions remain. No ACI evolution changes. Existing Luminous patch/NEF unchanged. No external JAR modifications. This is an experimental incremental build, not a full production ACI release.
- Replace ACI 0.1.1, do not install both. Test startup and existing spells first, then enable projectile casting and test with a weak expendable mob against a stationary enemy, including owner crossing the firing line, target switching and a wall. If any error occurs, disable experimentalProjectiles or roll back ACI. Mixin hooks remain installed even with projectile casting disabled; a startup error requires rolling back/removing the JAR.

## 0.1.3 development changes — four feature groups
1. Extra Skills: Steel Strength uses the native mode-0 press, not a synthesized buff. Strengthen Body and Thought Acceleration use the ManasCore toggle event, state, callback and dirty tracking. ACI records its own toggles per entity and attempts to turn them off when the mob leaves combat, becomes ineligible, or the feature is disabled. It does not adopt pre-existing active toggles. If native suppression or an event veto prevents a toggle-off, cleanup must wait until permitted. No direct stat edits. Opt-in: `experimentalExtraSkills=true`.
2. Multi-mode Unique Skills: Healer mode 0 (self-heal, native variable cost, no forced sneak); Oppressor modes 0/1 (repel when injured at close range, attract when healthy at medium range, 12 native held ticks; native hold and release rays must agree on the hostile target; cap selection distance at 16 blocks). Excludes Oppressor AoE/teleport and Healer Virus/Plague because native Infection can spread. Movement may have normal environmental consequences; test away from ledges and valuables. `experimentalUniqueSkills=true` enables the new modes. Press-driven skills end their exact ACI-created held object on its next tick; native cleanup removes held modifiers. Additional ability modes are not guessed. `AciApi.supportedModes` and `supportsToggle` distinguish the new coverage.
3. Resistance-aware learning: family evidence is based on actual immediate damage/control effects or the native projectile hit result, not a cast request alone. Soft penalties spread across known elemental/spiritual families. Analytical profiles consult the registered native resistance/nullification skills only after negative evidence. This is not perfect: barriers, cooldown, regeneration, a miss or mod interference can look like resistance; no immunity or damage changes are made by ACI. Oppressor forced movement is not classified as a damage resistance outcome.
4. Persistent combat memory: 64 fixed hash slots per mob in NeoForge persistent entity data, with full opponent UUID + ability/mode or family keys, collision verification and bounded scores. A slot collision evicts the previous entry rather than mixing opponents. In-memory encounter data is bounded separately. Persistent storage is enabled by default (`persistentCombatMemory=false` disables reading/writing it, not deleting already stored records); `resistanceLearning=false` disables family learning and penalty. No global history or account data. Minecraft save/reload has not been run here.

The 17 previous ability-mode adapters remain. Four new press/hold mode adapters and two toggle handlers bring the initial total to 23 supported actions across 22 distinct abilities, including optional paths. The mode adapters and toggle paths have not been tested in a real server. Logs include mode number, native press/release requests and toggle state; only effect observation can demonstrate actual gameplay success. Entity ownership checks now include Tensura existence ownership fallback and neutral-target checks. The existing Luminous exclusion is unchanged. NEF and boss AI have not been modified.

Offline verification: 41 policy assertions plus 11 storage algorithm assertions with a functional test stub. Test stubs are not real Minecraft NBT and cannot prove save/reload behavior. Java 21 compiles against original Tensura/ManasCore/NEF APIs and compile-only Minecraft, NeoForge, Mixin, Architectury signatures; no real Minecraft runtime test or profiling. Install both sides on a disposable world, replace previous ACI version, and first test the old spells with all experimental flags off. Then enable each new flag individually and inspect the actual effect/cooldown/energy, owner and target switches, native suppression, chunk unload and world restart. Ultimate Skills, cooperative combinations, and broad boss support remain unfinished.

## 0.1.4 development changes — four feature groups

1. Ultimate Skills: first exact class/ID adapter for Nightmares 1.0.6.6 Asmodeus (`trnightmare:asmodeus`, mode 3 Arousal). Native press only, self only, no sneaking, below 55% HP. Native cost and cooldown checks remain; configurable per-HP costs inform scoring. Native code handles cleansing, healing, energy and mastery. No skill grants, stat edits, channels, AoE, possession, drain, Rebirth or Requiem. Nightmares is not required to load ACI. `experimentalUltimateSkills=true` enables this adapter. Nightmares Raphael is recognized for the analytical profile, but its active modes are not supported. Other addon versions have not been audited.
2. Sequential combinations (`skillCombinations=true`): a current Movement Interference effect and a recent successful native buff request can increase follow-up damage priorities for the same encounter. Sleep suppresses this additional combo bonus (normal combat may still attack a sleeping target). No synthetic damage, forced sequences, extra actions per tick or cooldown bypass. Buff tracking is transient and uses native cooldown as a success proxy.
3. Cooperative combat (`cooperativeCombat=true`): bounded, per-level, same-owner intent board, keyed by target and HEAL/CONTROL role. Reduces duplicate healer/controller priorities while an ally's cast intent is recent. Emergency healing ignores the penalty. Entries expire within 240 ticks; maximum 256 entries per level, evict oldest on capacity. Soft preference only, not an exclusive reservation or a guarantee that duplicates cannot happen. No ally scans, no new hostility or target acquisition. Healing selection now also resolves Tensura existence ownership by UUID in the current server level, not only vanilla OwnableEntity. Owner alliance checks use this fallback. No formations or active squad commands.
4. Boss assistance (`experimentalBossAssist=true` plus `bossEntityTypes` comma-separated exact registry IDs): existing target only, must have an owner, no ACI autonomous evolution or toggle activation for bosses, no buff adapters. Luminous remains categorically excluded. Recognized boss entities and all NEB/Nightmares entity types are conservatively treated as boss-like; `extraEntityTypes` no longer bypasses this restriction. Existing boss attack methods, stats and AI goals are not replaced. Other native/custom skills and boss interactions are unverified. This is not full boss-specific intelligence.

All four new feature flags default to false; add keys manually for existing configuration files. The new owner resolution and tightened entity eligibility apply independently. 24 supported actions across 23 distinct abilities (includes the two existing toggle handlers), only one new active Ultimate mode. Unsupported skills remain untouched. Debug logs now include `ACI native heal press` with before/after health and cooldown for first observed native pressed heal per mob/mode. A request alone does not prove healing.

Offline validation: 41 policy + 11 simulated memory + 33 team/combo/boss policy assertions passed. Asmodeus class, inheritance, native mode and config fields inspected in the supplied Nightmares JAR; ServerLevel.getEntity(UUID) signature found in supplied Nightmare bytecode. No actual game-class compilation, runtime or performance testing. Build uses temporary compile-only external API stubs, excluded from the JAR. No dependency JAR was modified. Use a disposable world, test baseline before enabling each flag individually, and do not enable boss assistance on a valuable subordinate until its behaviour is verified. NEF and Luminous patch unchanged. Replace previous ACI JAR rather than installing both.

## 0.1.5 development changes
- Four optional systems: `manasIntelligence`, `defensiveReactions`, `tacticalMovement`, `expandedBuffs` (all false by default; add keys manually to existing config, restart). No new stats, instant casting, parallel casting, or racial skill granting. The exact `trnightmare:manas` race ID was confirmed from NightmareRaces bytecode; race lookup uses the ManasCore race storage API, not player-only helpers. Applies only to already-eligible mobs, not players or arbitrary Manas companions. The MANAS profile increases learning and energy conservation weights and combination preference, and enables the same resistance investigation as analytical mobs.
- Defensive reactions are soft priorities based on sampled health loss and current health. They are not a damage-event hook and cannot react instantaneously; healing, designated defensive buffs and control gain priority. Does not cancel native casts or introduce damage immunity.
- Navigation assistance only requests a vanilla path toward an existing visible hostile target when no valid ability was chosen, an affordable eligible attack is out of range, the mob is healthy, non-instinctive, non-boss, owned, the owner is nearby and its navigation is idle. At most one request per mob per 100 ticks. No teleportation, retreat AI, path override while navigation is active, or movement-speed attribute change. Vanilla navigation may fail or other goals may override it; no guarantee of safe traversal. No global entity scans.
- Two inspected native spells: Lighten (non-sneaking self speed/jump) and Invisible (self invisibility or mastered presence concealment). Existing relevant effects block redundant casting; no target buffs, terrain manipulation or new offensive modes. Total: 26 actions across 25 distinct abilities, counting both tracked toggles. Expanded buffs remain experimental.
- Variable estimated energy cost now checked during selection, immediately before start, and for ACI-owned held casts. Nonfinite/negative/over-budget estimates fail closed. Native charges and cooldown remain authoritative. Conservative estimates may suppress partial healing when full recovery cannot be afforded.
- Offline compile with original Tensura/ManasCore/NEF JARs and external API signature stubs; no Minecraft runtime. 41 policy + 11 simulated NBT + 33 team/combo/boss + 40 tactical/resource assertions passed. Stubs are excluded from binary; the added vanilla navigation method signatures are not live-verified. Nightmare race registration and the two magic release methods were inspected with javap. No claim of verified gameplay or performance. Existing Luminous exclusion and boss/progression protections preserved.
- Replace prior ACI JAR, not alongside it. Test the new options independently on a disposable copy. Manas profile requires an eligible mob with an existing registered Manas race; do not force-bind an important subordinate. Test movement with nearby owner, an idle mob, and an existing target outside cast range; verify no path request while navigation is active. Test low energy, suppression and current cooldown. NEF and Luminous patch unchanged.

## 0.1.6 development changes
- `manasParallelPlanning=true` (requires `manasIntelligence=true`): independently maintains best viable damage/control/buff/heal candidates and arbitrates on the server thread; below 30% health an available heal wins. This is role-separated planning, NOT parallel threads, simultaneous casting, instant casting or a bypass of held-skill restrictions. Four candidate slots maximum; normal checks remain authoritative.
- `advancedUltimateSkills=true` (requires `experimentalUltimateSkills=true`): adds Nightmares 1.0.6.6 Uriel, Lord of Oath, `trnightmare:uriel_lord_of_oath` mode 1, self Universal Barrier. Native mode toggles off a positive existing modifier, so the adapter fails closed unless the modifier is absent or has a finite nonpositive amount. No sneaking, no ally targeting, no prison or AoE. Reflection uses the inspected native class/attribute/modifier names; not tested in game. Native implementation controls barrier size, resources and cooldown. ACI does not give the skill to mobs.
- `autonomousSkillEvolution=true`: opt-in adapter registry `AciApi.registerEvolution(source,target,adapter)`; idle ordinary mobs may request one registered route per 200 ticks, requiring a permanent mastered source, absent result and no held skill. Adapter must enforce all native route requirements, costs, ownership, events and transactional mutation; false must mean no mutation. No built-in routes are registered. Nightmares SkillEvolutionHelper and UltimateEvolutionHelper execute/evolve APIs take Player/ServerPlayer, and were deliberately not called or bypassed. This is an integration foundation, not automatic evolution of existing Nightmares skills. NEF racial progression remains separate.
- `combatSpecialization=true`: bounded transient role preferences for non-instinctive mobs, updated by observed native hostile action outcomes. Damage and control scores cap at +/-6 utility; no stat modification; not persisted. Existing per-opponent memory remains intact.
- All four flags false by default; manually append them to existing configs. 27 supported actions across 26 abilities including toggles, optional modes and adapters. No changes to original dependency JARs, Luminous exclusion or boss defaults. Replace previous ACI JAR. Test on a backup world.
- Offline verification: 41 policy + 11 simulated memory + 33 team/combo/boss + 40 tactical/resources + 28 planning/specialization/evolution gate/barrier policy = 153 assertions passed. The new tests do not instantiate a real mob or verify native skill evolution, Uriel, or server runtime.

## 0.1.8 development changes

- Added read-only brain target fallback for eligible ordinary mobs and optional owner protection based on native recent-attacker records.
- Verified native Fire Bolt from both new routes, including cancellation on owner transfer.
- Verified the original Luminous patch loads in the full test stack and ACI continues to defer Luminous casting.

## 0.1.9 development changes

- Healer mode 0 can target the actual owner through native alternate input. ACI restores the previous look direction and sneak state after the native input returns.
- An unreachable owner no longer prevents a caster from considering itself for the same healing spell. Owner-directed healing uses recipient-based resource estimates and requires exact ray agreement.

## 0.1.10 development changes

- Added short-lived reservations for native charged owner heals under the existing opt-in cooperative mode.
- The reservation belongs to the exact ACI cast. It clears on release, cancellation or caster departure. Expired reservations are discarded automatically and cannot be cleared by an older cast.
- Eligible backup healers can start a native charge once the owner needs help again. Emergency healing can proceed in parallel.

## 0.1.11 development changes

- Added operator commands to inspect or clear ACI combat memory for one mob.
- Added a three-process verification scenario that learns from a native Fire Bolt impact, saves and restarts, clears the memory and restarts again.

## 0.1.12 development changes

- Operators can disable ACI for an individual mob and re-enable it under the normal eligibility rules. The block is stored in entity data and reported by `/aci inspect`.
- The cooperative-heal fixture uses the new command to interrupt the first healer and verifies the backup can take over. The restart fixture checks that the same block persists across server processes.
- Added a dedicated Nightmares scenario for Drago's native phase changes and recognition of Yuuki's native Anti-Skill grant.

## 0.1.13 development changes

- Projectile memory now measures immediate physical and spiritual damage to the intended target. Tensura's projectile hit result also counts ancillary effects such as burn and knockback, which could lead ACI to score a zero-damage impact positively.
- Added a dedicated-server fixture for a native Fire Bolt whose damage is denied through the ManasCore projectile event, followed by a damaging hit against the same target. Native projectile effects and existing saved scores are preserved.

## 0.1.14 development changes

- Added mode 0 of aspectual Water Cutter to the opt-in projectile adapters. It casts one native Water Blade and learns from the impact.
- Analytical profiles now apply the extra resistance hint only for active native resistances and nullifications. Nullification hints respect the world's disable rule.
- Added a dedicated-server fixture for live spell selection against a foe with Tensura's Water Attack Nullification and then against a fresh opponent.

## 0.1.15 development changes
- A projectile outcome that arrives after the caster changes targets can update the original target's persisted skill and resistance-family scores. It does not enter the current target's encounter cache or update active combat specialization. With persistent memory off, only the active encounter is learned.
- Outstanding impacts no longer update learning while the caster is disabled by an operator or server configuration. Projectile collision and native damage are unchanged.
- Immediate released damage/control observations identify the actual affected target rather than using an implicit opponent.
- Saved scores now probe up to four slots before evicting an entry. This can retain a spell and its resistance-family score when they hash to the same slot. Storage is still capped at 64 entries per mob, exact keys remain checked, and existing saved scores remain readable.

## 0.1.16 development changes
- Add Healthcare, Wind Protection, and self Antidote support using native release. The Antidote adapter requires a supported active debuff and a native ray that would select self; it does not cure others.
- Add native mode zero Fire Lance and Thunder Lance. ACI tracks the exact projectile prepared by its own press and permits it to hit only after successful release. Abort and entity-leave paths clean up preparations; a still-pending projectile saved to disk will not be revived. Other modes are untouched.
- Add opt-in coverage for owned Lesser Angel, Lesser Fallen and Lesser Phantom on Nightmares 1.0.6.6. The default wild/boss exclusions survive. No automatic ability grants or addon race evolution.
- Add a learned-skill coverage command and a version-pinned runtime inventory of adapters, partial adapters, native resistances, and unhandled entries.

## 0.1.17 development changes
- Add an exact-version, opt-in adapter shared by the eight Nightmares Make Shield variants. It preserves the native direction, resource cost, and cooldown; an active Make Shield blocks all eight variants from recasting.
- Add Crystal Devil Carapace and Sky God Restoration. Carapace checks the native active state. Restoration checks the native support ray and applies ACI’s existing owner and self rules without forcing a friendly target or invoking the native release directly.
- No ACI grants or broad changes to boss, passive, or affinity behavior.

## 0.1.18-dev
- Nightmares Healing Waters mode zero runs via the native held callback. ACI does not simulate healing or turn it into a release cast. Its trigger is an injured caster or a visible, injured owner accepted by Nightmares; native logic determines which nearby allies receive each pulse.
- The opted-in channel rechecks eligibility and position every held tick, stops within forty pulses, and restores the borrowed skill preset. The adapter will not start if the native radius exceeds sixteen blocks.
- Sky God Restoration now reads its current native range rather than retaining a cached config section object.

## 0.1.19-dev
- Adds the eight Nightmares Make Lance elements on the existing opt-in. The adapter keeps native spell startup, damage, secondary effects and cooldown. Only a volley launched by ACI carries the original target and fixed release aim; a late hit is rejected for other targets, former hostiles, or invalid casters. Landed damage updates the original opponent’s combat history.
- Nightmares compatibility hooks apply only to the tested exact addon version. Base servers and untracked native casts keep their previous path.

## 0.1.20-dev
- Adds all eight native Nightmares Make Hammers to the existing opt-in. An AI-started hammer anchors once at release, retains its native delay and geometry, and filters its original hostile before damage, knock-up, or elemental effects. Only a landed hit updates the original target’s history. Native player and other non-ACI casts keep their normal splash.

## 0.1.21-dev
- Adds the eight opt-in Nightmares Make Floor skills. Only the original eligible enemy can receive effects from an ACI-started floor. A floor retains its native fixed area, pulses, optional damage and cooldown. History records one verified outcome per cast, including non-damaging control. Non-ACI casts are unchanged.

## 0.1.22-dev
- Adds the eight opt-in Nightmares Make Cannons. Native equip, auto-fire, ammo and cooldown are preserved. Target changes cannot redirect the burst. Going out of range, becoming allied or losing the exact learned slot instance stops further effects from its shots. A burst logs one confirmed observation, and non-ACI casts keep native splash.

## 0.1.23-dev
- Extends the Nightmares subordinate opt-in to six more exact owned mob types: Greater and Arch Angels, Fallen, and Phantoms. The existing Lesser types remain supported. Wild members of those lines, unrelated scripted bosses, and Luminous are not enabled by this opt-in.

## 0.1.24-dev
- Adds the eight Make Geyser variants under the Nightmares magic opt-in. ACI anchors the native delayed ground impact to the original target at release. Targets may dodge, and hits are rejected for bystanders, former enemies, disabled casters, and lost or replaced learned skills. Native manual splash is unchanged.
- The pinned optional-stack registry audit shows 83 of 1,415 IDs with at least one known ACI mode or toggle. Recognition of a skill does not bypass mob eligibility, server flags, or native cast requirements.

## 0.1.25-dev (candidate)
- Adds eight Make Bows on the pinned Nightmares opt-in. ACI's shot schedules only an original hostile hit while preserving native release geometry. At impact, the original target must still be hostile, in range and visible. Native manual piercing is unchanged.

## 0.1.26-dev (candidate)
- Adds the eight Make Twin Blades as a native close-combat self-buff. Learned slot, ownership and hostility are validated for ACI-created damage bonuses and effects. The active blade state is not overwritten; a different variant can start after expiry. Normal manual blade states are unchanged.
- The dedicated-server fixture verified real native melee damage for every variant, native ice slow, ally protection, exact learned-instance replacement, native cooldown, expiry and manual unaffected behavior.

## 0.1.27-dev (candidate)
- Adds eight exact opt-in Make Saucers. Preserve native flight, initial block geometry, outbound/return contact and effects. An ACI throw checks the original hostile, present range/line of sight, ownership and learned skill instance. Both valid passes can hit, but the first confirmed loss is the only per-cast memory observation.
- Native manual casts still hit multiple targets. The dedicated fixtures passed all eight variants and the versioned audit found 107 IDs with an ACI mode or toggle, up from 99 with no lost modes.

## 0.1.28-dev (candidate)
- Eight exact Make Prisons use native control, startup damage and cooldown on ordinary hostile vanilla mobs that can be restrained. A shared grace period prevents ACI casters from immediately chaining the control. Guards clear tracked states without modifying manual prisons.
- Dedicated fixtures passed all eight, original-target restraint, guard cleanup, cross-caster grace, and unchanged manual casting. The pinned audit now recognizes 115 IDs with an active mode or toggle without losing previously known modes.

## 0.1.29-dev (candidate)
- Adds eight defensive Make Ramparts. ACI walls retain native geometry and cooldown but filter projectiles by the original hostile ranged caster and do not push bystanders. Tracked wall expiry follows the native cleanup path. Manual walls are unaffected.
- Dedicated fixtures confirmed native interception for all eight, coexistence without stacking ACI walls, ally-change cleanup, pass-through for unrelated projectiles, and unchanged manual behavior. 123 of 1,415 skill IDs have an active ACI mode or toggle.

## 0.1.30-dev (candidate)
- Eight opt-in Make Unlimited variants use the native form and delayed strike path. ACI selects one original foe that meets the native threat test, caps concurrent ACI forms at twelve per dimension, and never replaces a live manual form.
- Each emitted strike rechecks native hostility and immunity, current range and sight, ownership, exact learned skill and lifetime. Retargeting cannot redirect delayed damage. Only the first confirmed result per cast contributes combat history.

## 0.1.31-dev (candidate)
- Adds eight guarded Make Grappling Hooks for ordinary mob pursuit. The native closest entity must be the original hostile. Unsafe footing, blocked routes, invalid entities and unequipped skills invalidate only ACI states; manual grapples retain their native movement. Native ally cleanup, impact and motion were verified for the constrained path.
- Live registry comparison raised the supported-mode inventory to 139 IDs with no previously known mode losses. It does not establish unrestricted support for every mob or situation.

## 0.1.32-dev (candidate)
- Eligible mobs can cast the learned Fire God Pyre Ward or Sky God Gale Wall with the Nightmares opt-in. Native ward state, school and cooldown are retained, and ACI does not replace a live Slayer ward.
- The startup line now uses the actual loaded mod version. Packed endurance reports median, p95, p99 and the worst observed tick for each 200-tick window.
