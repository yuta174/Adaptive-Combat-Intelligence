# Adaptive Combat Intelligence (ACI)

An extensible adaptive combat intelligence framework for modded Minecraft.

**Status: pre-release.** This repository currently contains project documentation and a proposed architecture. The existing development implementation has not yet been imported or independently verified here. No public build or compatibility guarantee is available from this repository yet.

## Motivation

Many modded mobs have powerful abilities but limited decision-making about when and how to use them. ACI aims to provide a server-side framework for selecting appropriate abilities, learning from combat outcomes and coordinating mod-specific mechanics without hardcoding every mob.

## Target environment

- Minecraft 1.21.1
- NeoForge
- Java 21
- Initial integration: Tensura Reincarnated

## Design goals

- Discover supported abilities through explicit integration adapters.
- Select legal, affordable abilities using combat context, cooldowns and observed outcomes.
- Attribute delayed effects to the correct opponent, even after a target switch.
- Support skill-bearing mobs beyond individual bosses, subject to adapter coverage.
- Respect ownership, targeting, casting rules, immunities and resource costs.
- Bound server tick work, memory and recursion.
- Expose a documented integration API for other mod developers.

These are goals, not claims of shipped functionality.

## Getting involved

See [the roadmap](docs/ROADMAP.md) for milestones and [the contribution guide](CONTRIBUTING.md) for useful reports and proposals. Please do not redistribute third-party mod code or assets without permission.

## Licensing

A source license will be selected after the original code and dependency licensing are reviewed. Until then no open-source license is asserted for this repository. Third-party mods remain subject to their respective licenses.
