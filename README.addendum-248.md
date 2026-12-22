# Adaptive Combat Intelligence 0.1.248 | Hybrid Forms Lab

Private, opt-in, dedicated-server build for Minecraft 1.21.1, Java 21 and NeoForge 21.1.250. The shared handler lets a Goblin activate three learned Nightmare hybrid forms before using an existing compatible attack. It requests only the first native release. The separate area roar while transformed is excluded.

## Setup

With the isolated server stopped, replace the prior ACI JAR with the single JAR in server/. Match the exact 11 companion names and SHA-256 values in evidence/companions.sha256. Do not install the QA probe. Edit config/tensura_aci.properties and restart.

```properties
enabled=true
verifiedSkillDefaults=true
legacyNativeAdapters=false
experimentalNightmaresMagic=true
experimentalHybridForms=true
experimentalSlayerVolley=true
experimentalScopedDragonDashes=true
```

The new experimentalHybridForms setting defaults to false. Set it to false or omit it to keep the existing attacks without ACI activating these forms. Slayer Volley enables the Wood attack path and Scoped Dragon Dashes enables the White path. Those existing switches can enable other attacks too. No changes to earlier defaults, autonomous progression or the separate Amatsu selector.

## Eligible combinations

Each row requires permanent ownership of the form, both Dragon Slayer root skills and the named follow-up. The fixture staged knowledge. ACI grants none of these. The adapter requires an available attack before spending resources. The attack then follows ordinary scheduling and may be interrupted.

| Learned form | Roots | Attack | Direct HP per release, off → on | Additional native effect |
|---|---|---|---|---|
| Ash | Wood + Fire | Wood Dragon Roar | 232 → 266.8 | Ignition and Flashed Blindness |
| Ironwood | Wood + Iron | Wood Dragon Roar | 232 → 266.8 | Bleeding and +1 caster knockback resistance during form |
| Solar Flare | White + Fire | White Dragon Flash | 176 → 202.4 | Ignition and Flashed Blindness |

Only adult unowned Goblins fighting a mutual unowned adult vanilla Zombie, on the ground, 5–10 blocks apart, with line of sight and no player within 32 blocks. Existing attack-specific restrictions apply. Native partner knowledge, interaction, activation, cost, cooldown and stock reservation checks remain in force. An active hybrid or dual form blocks another activation. Native effects persist for their own duration and can influence later compatible attacks. ACI checks the original opponent through activation, without locking the mob to that opponent afterward.

Each successful activation spent 40,000 magicules once and lasted 600 ticks. A 120-second native cooldown appeared at expiry. Attack costs were separate at 13,000 for Wood Dragon Roar and 1,500 for White Dragon Flash. ACI budgets the attack plus 10% of maximum magicules beyond the form price. Losing the target or vetoing the form on release left the activation unpaid.

## Scope

117 isolated cases across three dedicated boots with positive, opt-out and renamed-companion controls. See evidence/hybrid-forms-248. The inventory changed from 374 to 377 conditional and 1,072 to 1,069 unsupported. Six reference executable and 267 discovery-only entries remain unchanged, totaling 1,719. Only the three added routes were qualified here. No claim of natural acquisition, connected-client qualification, full-pack compatibility or live deployment.

Excluded other hybrid forms because of area pulls, ambient effects, ally healing, spread or delayed meteors. Secondary roars, alternative prerequisites, multiple competing forms and persistence through unload were not qualified.
