# Adaptive Combat Intelligence 0.1.249 | Bloom Support Lab

Private, server-only, opt-in. The native hybrid handler can now activate Bloom Dragon Mode when a Goblin or a nearby teammate needs healing. One newly supported skill has two qualified follow-ups. The other .248 forms and the existing attacks retain their own settings.

## Installation

Use Minecraft 1.21.1, Java 21 and NeoForge 21.1.250 with all 11 companion filenames and hashes in evidence/companions.sha256. Stop the isolated server. Replace any older ACI JAR with the sole JAR from server/. Do not install the QA probe. Add or update these entries in config/tensura_aci.properties and restart.

```properties
enabled=true
verifiedSkillDefaults=true
legacyNativeAdapters=false
experimentalNightmaresMagic=true
experimentalHybridForms=true
experimentalHybridBloom=true
experimentalSlayerVolley=true
experimentalScopedDragonDashes=true
```

Omit experimentalHybridBloom or set it to false to disable new activations. It defaults off. The three existing experimental switches for forms, volleys and dashes can enable other abilities. Wood Dragon Roar needs the volley switch. White Dragon Flash needs the dash switch.

## Required knowledge and combat conditions

An adult unowned Tensura Goblin must permanently know unmastered Bloom Dragon Mode, Wood Dragon Slayer, White Dragon Slayer and at least one available follow-up. ACI never grants them. The native partner test must pass. The current opponent must be a mutual hostile unowned adult vanilla Zombie, 5–10 blocks away. Grounding, line of sight, native eligibility, no player within 32 blocks and the existing stock AI reservation rules apply. ACI declines competing dual and hybrid forms. The form cannot start when its cooldown is active.

Trigger at or below 75% health on the caster or an injured adult unowned Goblin teammate within five blocks. The teammate must share the caster's scoreboard team, be visible, qualify as a native ally and not target the caster. Only the caster receives the form. Native code controls the five-block aura, on-hit healing and recipients. Allies entering later can benefit even if they could not have triggered activation. This is not an exclusive ally lock. The secondary area roar is excluded.

ACI checks the form price, a compatible attack price and a reserve of 10% maximum magicules. The ordinary scheduler selects attacks separately. They may be interrupted. Recovery of the triggering wound before release, losing the opponent and release veto all stopped activation without spending magicules in the fixture. Once activated, the native form can outlast the fight.

## Dedicated evidence

| Follow-up | Direct damage per release, off → on | Form plus one attack | Teammate HP at start → end |
|---|---|---|---|
| Wood Dragon Roar | 232 → 266.8 | 40,000 + 13,000 MP | 1,200 → 2,116.01 |
| White Dragon Flash | 176 → 202.4 | 40,000 + 1,500 MP | 1,200 → 2,107.59 |

Each activation spent 40,000 magicules once. The form lasted 600 ticks and entered its native 120-second cooldown. The tested neutral and injured bystander gained no health. See evidence/bloom-support-249 for paired runs, self-healing and limitations.

Inventory totals across profiles are 378 conditional, 6 executable references, 267 discovery-only and 1,068 unsupported out of 1,719. Only Bloom moved out of unsupported. No claim of natural acquisition, human gameplay, connected-client or full-pack qualification. No evolution changes. Earlier receipts refer to their original versions.
