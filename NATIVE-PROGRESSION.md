# ACI 0.1.131 native progression preview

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
experimentalFoxPack=true
experimentalFoxFrontlineCoat=true
experimentalFoxExcitation=true
experimentalFoxCleanse=true
experimentalSlayerSupport=true
experimentalFieldControl=true
experimentalAwakenedBranches=true
experimentalExtendedMaker=true
experimentalFieldMagic=true
experimentalFieldSalvos=true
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


## Changes from .129

The additional mixed-profile routes reuse learned native skills. Their new switches default to false. No new client component is required. They need the pinned Tensura, ManasCore and Nightmare pair, verifiedSkillDefaults, legacyNativeAdapters=false and an eligible adult Goblin, Orc or evolved Lizardman in sight of a mutual hostile mob within 12 blocks. Ownership must resolve consistently. Riding, temporary skills, mastered or toggled instances and reserved casters are excluded. The normal decision loop rereads learned skills, including after native evolution.

experimentalFieldControl with experimentalNightmaresMagic adds mode 0 of Isolate, Wood Bind and Venom Dart against ordinary hostile vanilla mobs. The native selector must agree. Existing binding and dart callbacks retain their delayed checks. The dart path does not enable unrelated projectiles.

experimentalSlayerSupport with experimentalNightmaresMagic adds mode 0 Sky God Restoration below 75% health with the native selector resolving to self, and mode 0 Crystal Devil Carapace only for zero thorn share. Stock nonzero thorns prevent that route. An inaccessible native selector or invalid provider config disables the path.

experimentalFoxPack requires the pinned FoxAblaze Ultimate 1.0.6.6 and TextAnimator builds and a consistent native owner graph. experimentalFoxCleanse permits Fox Uriel mode 2 only on this extension. experimentalFoxExcitation permits Velgrynd mode 1 within eight blocks without the linked avatar tag. experimentalFoxFrontlineCoat permits Fortuna mode 3 for Goblins and Orcs within four blocks. No TR Nightmare Uriel prearming.

experimentalAwakenedBranches permits a live native awakening prerequisite only after true Hero or true Demon Lord status and outside festival processing. Every rule and the native overall progress must still pass. An ability prerequisite requires the actual retained learned instance and requested mastery. No awakening or branch is granted by this gate. NEF still owns progression when installed.

The optional AciApi.registerStatusMagic extension accepts synchronous self wards and direct single-target control with an exact addon version, implementation, mode, registered effect and read-only provider guard. Providers must reject conflicting controllers, unsupported targets and unmet secondary costs, including spiritrons. Only native release may commit the effect and payment. Registration requires experimentalAddonSkillBindings for execution and existing entity permissions. No registration is presumed in the inventory.

## 0.1.131 learned casting

The new switches default to false. The bundled properties file opts in. They require the existing pinned core, Nightmare and NightmareUtils, verifiedSkillDefaults=true and legacyNativeAdapters=false. Actors need a retained skill, valid ownership, an available native input slot and a mutual hostile mob within 12 blocks and in sight. The allowed classes are adult Goblins, Orcs, evolved Lizardmen and unowned Barghests, Giant Bears and Horned Bears. No mounts, passengers, temporary abilities or stock-reserved casters. Skill availability is read again from storage each decision. These are possible users, not claims about spawn loadouts.

experimentalExtendedMaker=true with experimentalMakerFamilies and experimentalNightmaresMagic links the public native spell ID to one of 13 release adapters across eight elements. This extends the existing field path to mastered instances and the three wild species. Configured mastered damage scaling must be finite and positive. The addon applies the multiplier. Existing kind, impact, payment and interruption checks still apply. Unrecognized forms, mismatched spell IDs and summons have no permission through this path.

experimentalFieldMagic=true enables four releases. Night Cloak and Spatial Anchor also need experimentalNightmaresMagic. Night Cloak is a self approach cast beyond four blocks with the native 15,000 magicule cost and no existing speed or concealment effect. Spatial Anchor uses the provider's aimedEnemy selector on the actual opponent beyond four blocks and checks for existing spatial blockade. Earth Jail needs the native earth spirit level, a grounded opponent and no current movement interference. Mastered Earth Lock uses self mode 1 while grounded and within four blocks. Terrain mode is excluded.

experimentalFieldSalvos=true allows mode 0 Fire Lance single, Thunder Lance single and Stone Shot spread beyond four blocks on unmastered skills without Warp Shot. The existing native preparation tracks projectile identities and rejects stale IDs or unbounded batches. The new path checks the live skill, actor and opponent during flight. It leaves the general projectile switch alone. Stone Shot is a native multi-projectile cast. No repeat, rain or chain mode is added.

No gameplay claims. The shape test checks static ID and class mapping, including mismatch rejection. It cannot confirm live provider reflection, spawn loadouts, cooldown, hit, charge, target changes or survival persistence. To repeat it, run dev.tensura.aci.MakerShapeTest with inventory/skills.tsv as its argument after compiling that test and MakerShape with Java 21. No server needed.

## 0.1.132: native wards lab

`experimentalFieldWards` defaults off, including in the supplied profile. It is
independent of the older `experimentalSchoolWards` option. On the pinned
Tensura/ManasCore/Nightmare/NightmareUtils stack, with Nightmare magic enabled
and legacy adapters disabled, it enables an additional close-combat ward route.
Only NPCs that already learned the spell can use it, including supported
post-evolution casters. It uses the existing casting reservation, learned
instance, slot, cooldown, activation, affordability and native release checks.
No NPC receives a free skill, buff, custom debit or invented cooldown.

* Bubble Shield adds one conditional route. It requires a close (at most four
  blocks) mutual fight, no existing native shield, positive finite magicule
  cost, bounded native duration and radius, positive cooldown and melee damage
  reduction. It refuses provider configurations that enable projectile or
  spell deflection, pop damage or pop knockback. Default provider values may
  therefore leave it unavailable. ACI does not edit the provider configuration
  or suppress existing native casts. Treat live provider reconfiguration during
  an active shield as unqualified.
* The same opt-in extends seven already-mapped Slayer school ward routes to
  eligible mastered instances, correctly owned subordinates and the existing
  three wild actor classes. Native ShieldArt metadata and canStart are mandatory.
  Thorns remain disallowed; new actor scopes also require bounded duration and
  finite positive cost. The earlier school ward setting remains available.
* Static review left Refraction Veil and Bubble Prison out: their native
  effects modify other entities or persist beyond the ordinary release. No
  new multi-target or projectile redirection authority is granted.

These changes are compilation/static evidence only. No Vance deployment, new
multiplayer qualification or changes to evolution, existing verified defaults,
or native casting ownership policy. 180 IDs have a mapped route (six reference
routes, 174 conditional), out of 1,719. This is not an in-game success count.

## 0.1.133: delayed Slayer marks

One shared native StrikeArt route serves Gold Devil Verdict, Gravity Dragon
Meteor and Space Devil Cut. `experimentalSlayerMarks` is off by default and
requires `experimentalNightmaresMagic`, the pinned core/Nightmare pair and
ordinary field-caster eligibility. It does not grant any of these spells.
The native selector must point to the existing mutual hostile vanilla mob;
native input, energy checks, payment, effects and cooldown are unchanged.
ACI only permits the primary native strike from its exact committed cast.
It denies splash and revalidates target, same loaded caster, owner, current
learned instance, line of sight and stock reservation at impact. This
intentional single-target limitation applies only to ACI casts. A cancelled
mark after paid release does not refund magicules. Constellation, Brand,
Conductor and Chain Reaction take materially different native paths and
remain excluded. Evolution and the previous native wards are unchanged.

## 0.1.134: magic elemental forms

The seven Extra Skills for magic darkness, earth, flame, light, space, water
and wind transformations use the shared self-effect input transaction.
`experimentalElementalForms` defaults off. The route requires the pinned
base and Nightmare pair, a valid nearby mob fight, a retained learned
instance and an empty transformation effect slot. Native logic does the
resource debit, mastery, cooldown and effect application. Its order is
important: native code sets the cooldown after paying and before installing
the effect. The guarded install permits that new cooldown only after a
matched debit. Existing native/player forms are unchanged.

ACI checks the native element tag and stamps provenance on the effect it
installs. The effect's offensive callback is allowed only against the
original loaded hostile mob, with the same learned instance and owner.
Unrecognized or reloaded ACI-origin forms do not gain an offensive lease.
Ordinary attacks still work; the native self-defense part may remain active
for the native duration. This does not add intrinsic elemental pulses or
automatically teach spells. A paid native press whose application is denied
is not refunded by ACI.

## 0.1.135: learned intrinsic spirit pulses

`experimentalIntrinsicPulses` is off by default. It extends the existing
SpiritPulse adapter to seven exact native intrinsic classes. It adds Darkness,
Flame and Light, and widens Wind, Water, Earth and Space to eligible unowned
field casters on the pinned base .250 or pinned mixed Nightmare stack.
It does not grant skills or bypass evolution, validate every race, or sustain
a player transformation. Native mode 0 receives one paid held tick, with
the existing native effect and visual path. Movement, ownership, learned
instance, stock reservation, combat target, range and native conditions
are checked again at contact. The original species-specific lanes remain
available behind their existing switches.

The scoped authorization admits only the mutual hostile mob and rejects
a second contact. Flame requires Tensura's native skill-grief check to be
false at the cast and contact; it does not place terrain fire in supported
worlds. Existing native/player interactions remain unchanged. This batch
adds no new mixin and does not assert actual cast success.

## 0.1.136: prepared lances

`experimentalExpandedLances` is off by default. It adds learned Icicle
Lance and Lightning Lance, normal mode only, for the existing eligible field
casters on pinned base or mixed stacks, in an active fight with a hostile mob.
The shared preparation logic rejects an occupied projectile or casting-circle
slot instead of adopting it. Neither skill is granted or simulated by ACI.
Native release retains cast time, payment and mastery. Lightning requires the
native wind spirit level. Warp Shot and Icicle's alternate mode are excluded.

During launch, flight, and Lightning's attached follow-up, ACI rechecks
the retained learned instance, original target, owner graph, stock casting
authority and line of sight. Invalid or obstructed lances are discarded.
Barriers stop these lances; they do not receive these scoped hits. Spread,
block grief and surroundings-only effects are not admitted to the ACI
lance route. Native inputs and the separate Raphael body path are unchanged.
This is not a claim of verified combat or Vance compatibility.

## 0.1.137: scoped spiritual fields

`experimentalFieldZones` defaults off. It enables learned mode 0 Shadow
Bind, Curse Bind and Hellfire through one native field lifecycle on pinned
stacks. A nearby hostile vanilla combat mob, stable ownership, the real native
ray, the associated spirit level and native cast prerequisites are required.
ACI does not grant spirits, skills or effect copies. The pre-debit guard
checks the slot and target and native release still charges once and sets the
native cooldown. The field is allowed to affect only its committed opponent.

Shadow Bind follows its native target, with the native grounded restriction,
darkness nullification and native shadow requirement for unmastered casts.
The accepted field must contain the expected movement interference effect,
a bounded duration and damage, and the original target reference. One
field per caster and per victim; invalid, obstructed, unowned, expired or
unloaded ACI fields cannot continue hitting. Hellfire and Curse Bind
retain the existing exact native field geometry and effect restrictions.
No native player behavior or default ACI coverage is promoted by this build.

## 0.1.139: Nightmare field support lab

See the package's START-HERE.md for the pinned .250 instructions. The established
experimentalSlayerSupport path is retained. When enabled separately, Field Wards
adds the bounded zero-thorns Crystal Devil Carapace path and Field Support adds
the short-range native self-only Sky God Restoration path. No default behavior,
autonomous evolution rules, or existing catalog classifications change.

## 0.1.140: Aspectual projectiles

`experimentalAspectualProjectiles` is a standalone opt-in for the base game's
Aspectual Fire and Aspectual Water Cutter on recognized NeoForge .250 profiles.
It uses the existing native single-shot adapter and verifies the exact learned
skill, mode and target. See the package's START-HERE.md for scope and limitations.

## 0.1.141: Ascension blood spells

`experimentalAscensionBlood` allows two pinned native Blood spells on learned
vanilla Zombie casters with sufficient Blood spirit. Delayed effects stay bound
to the exact loaded authorized caster/target pair. See START-HERE.md in the package.

## 0.1.142: TR Arcane recovery

The opt-in `experimentalArcaneRecovery` allows compatible unowned NPCs with a
learned Replenish or Rest skill to restore the matching depleted resource by the
native press and cooldown path. See the package's START-HERE.md for boundaries.
