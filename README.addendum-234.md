# ACI .234 | Native Dragon Force

Private server-side lab for Java 21, Minecraft 1.21.1 and NeoForge 21.1.250. The exact 11-companion manifest is in evidence/companions.sha256. This is not a Vance RC.

```properties
enabled=true
verifiedSkillDefaults=true
legacyNativeAdapters=false
experimentalNightmaresMagic=true
experimentalScopedDragonForce=true
```

The new switch defaults off. All older switches and the 68/69-companion Vance selectors are independent.

## What works

Five mode-0 native self-toggles on eligible unowned adult Goblins with an original unowned adult Zombie encounter, no nearby players and exactly one Nightmare magic learned. The native toggle event can veto or change context before a charge. Trigger only when injured for Fire/Iron, approaching for Lightning, genuinely falling for Sky or affected by vanilla Poison for Poison. Already-running, manually or stock-controlled toggles remain independent, including an external off/on in the same game tick.

The pinned provider schedules its fast form callback for server players, not these naturally ticking mobs; their ordinary Manas tick gate is false. ACI schedules the same native fast callback only for its own leased mode. The callback itself applies/refreshes the effects, charges 250 MP at its own 20-tick cadence, tracks mastery and switches off if depleted. Native activation charges 30,000 MP once. ACI introduces no MP or aura write, fake cooldown, ability slot assignment or skill grant. The lease stops after 105 ticks or on scope loss; it will never be adopted for a new foe.

|Mode|Observed behavior in the exact fixture|Total native MP in positive run|
|---|---|---:|
|Fire|Full native knockback resistance; actual knockback impulse 0|31,500|
|Iron|Knockback resistance +0.30, armor +10, toughness +6; actual knockback impulse 0.70|31,500|
|Lightning|Movement speed +0.04 in the fixture (native +20% modifier)|31,250|
|Sky|Native Slow Falling during and briefly after the toggle; normal effect expiration|31,250|
|Poison|Cleared actual vanilla splash Poison; vanilla Poison applied again after turn-off|31,250|

Cold JVM reload of the actual saved actor NBT disabled all five tagged ACI leases without any new debit and did not change five unmarked native toggles. Source, compiled metadata and loader version agree. Stock, learned-state, native-veto, target-loss, caster owner changes, low start/ongoing resources, walls, wrong companions and flag-off controls were exercised. Do not infer that the unmarked NPCs received a new speed/charge scheduler; their former behavior is unchanged.

## Scope limits

No school spell amplification route was added or qualified. The lease excludes other known Nightmare magic on the same actor. Different schools, White/Shadow/Gravity Force and altered provider configs are not claimed. Sky's native timed effect expires normally after switch-off; it is not deleted as if it were an ACI-added potion. Fixtures teach the skills before ACI makes decisions; natural acquisition is unverified. No client/full pack or live Vance test. This package has ACI source/JAR, inventories and isolated evidence only; no third-party binaries.

Coverage: 324 / 1,719 mapped (6 reference, 318 conditional), 267 discovery-only and 1,128 unsupported; 705 races unchanged. See evidence/native-dragon-force-234 and inventory/execution.tsv.
