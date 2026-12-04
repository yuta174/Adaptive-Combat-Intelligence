# Source archive audit — 0.1.35-dev

Date: 2026-12-04

The maintainer supplied `tensura_aci-0.1.35-source.zip` (SHA-256 `c60626b05035977f539fbe151cc3502e1a075797984a5c11c93f966f55266171`). It contains 183 files, including 162 Java files (implementation, tests, fixtures and stubs). This report records a local inspection; the complete archive is not yet committed to this repository.

## Findings

- Gradle and NeoForge metadata identify version 0.1.35-dev, Minecraft 1.21.1, Java 21, Tensura 2.0.1.5 and ManasCore 4.0.0.2. The build expects a locally installed NeoForge 21.1.262 server and compile-time add-ons.
- The archive includes AciApi, Combat, CombatMemory, DecisionBudget, spell-discovery logic, native adapters and opt-in Nightmares integration.
- The Kijin/Ogre experiment covers owned eligible entities and specific supported learned abilities, subject to NightmareUtils autocast ownership. Wild and unverified evolution branches are not claimed to be supported.
- The mod metadata declares MIT, but no standalone LICENSE file is present. Confirm original-code ownership and dependency redistribution terms before adding the license. The Gradle launch scripts carry Apache-2.0 notices.
- No obvious credentials were found by an initial text-pattern scan. This does not establish that all files are safe or legally redistributable.
- No dependency mod JARs are included. The only JAR is the Gradle wrapper; its provenance has not been independently checked.
- README references verification.txt and coverage.tsv, neither of which is included. Dedicated-server reports remain unverified here.

## Local checks

Using OpenJDK 21, compiled the supplied stub classes and selected original ACI classes (DecisionBudget, Policy, Settings, SpellDiscovery, CombatMemory). Ran four supplied test mains:

| Suite | Reported assertions | Outcome |
|---|---:|---|
| DecisionBudgetTest | 9 | Pass |
| PolicyTest | 41 | Pass |
| SpellDiscoveryTest | 20 | Pass |
| MemoryTest | 28 | Pass |
| Total | 98 | Pass |

These are isolated Java tests, not a full NeoForge build or an in-game validation. Remaining test mains, real mod interactions, server load and full release readiness have not been verified.

## Next steps

Import the source without alteration, review licensing and wrapper provenance, obtain the matching dependencies from authorized sources, reproduce the full build, run the remaining fixtures, then publish a candidate release with known limitations.
