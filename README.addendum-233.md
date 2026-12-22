# ACI .233 | Scoped Recovery

Private server-side lab for Java 21, Minecraft 1.21.1 and NeoForge 21.1.250. This is not a live Vance or full-pack RC.

```properties
enabled=true
verifiedSkillDefaults=true
legacyNativeAdapters=false
experimentalNightmaresMagic=true
experimentalScopedRecovery=true
```

The new switch defaults off and admits only the exact 11-companion fingerprint. Existing features and profile selectors are unchanged.

## Qualified held support

Healing Waters mode 0 is the first scoped native recovery pulse. This bounded lane handles already learned Healing Waters on unowned adult Goblins. It prioritizes the wounded caster, otherwise selects one explicitly allied, unowned Goblin within six blocks and in line of sight during an active encounter with a qualifying vanilla Zombie. It checks the original recipient, team/ownership, budget and original combat focus every pulse, never adds anyone to the native healing list, never occupies a preassigned ability slot, and returns native pulse scope before normal AI. Neither ACI activation nor tick code writes a magicule balance, changes cooldowns or applies a heal. Native channels stop after ten ticks or as soon as the selected opportunity fails. The exact default native healing/efficiency config and base native boost are required.

The isolated cases recorded +30 HP / 6 MP self, +10 HP / 2 MP shorter self, and +50 HP / 10 MP to the ally. A budget interruption stopped after the first +5 HP / 1 MP pulse. No aura debit, fabricated cooldown, extra release, slot change, or ally/enemy spill. An unmarked native held call still healed three recipients and debited 0.8 MP in total. Negative max-health/spiritual-health modifiers defer ACI so the native spell will not erase unrelated modifiers through this new lane.

## Deliberately withheld

* Rejuvenate: the pinned provider's non-player actors have no writable spiritron state. The default native spell requires two spiritrons after its magicule debit. The actual Goblin probe cannot gain spiritrons through provider setters and fails the native payment gate. This build does not fake spiritrons or spend magicules on a failed cast.
* Healing Rain: creates a persistent moving barrier; it is not a synchronous held heal and is not admitted into this scope.
* Water-boost variants, nondefault provider recovery tuning, stock-Sentient overlap, owned subjects and other caster species are not qualified. The optional legacy adapter is separate and retains its previous behavior.

The owned-caster control never entered ACI recovery and showed the same 1100 MP background change in enabled, off and mismatched runs. The recovery spell was staged as already learned in the fixture; no evidence of natural learning is claimed. Four isolated dedicated boots included default-off, same-bytes renamed-companion standdown, and regression of .232 native shots. Human-client/full modpack and live Vance remain untested, and GitHub was not modified.

Coverage: 319 of 1,719 mapped, comprising 6 reference executable and 313 conditional. 267 discovery-only, 1,133 unsupported, and 705 catalogued races. Only one distinct new ID is counted even though both self and allied recovery executed.
