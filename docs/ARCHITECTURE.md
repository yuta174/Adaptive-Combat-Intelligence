# Proposed architecture

This document describes a proposed interface, not an existing implementation or stable API.

## Decision lifecycle

1. Observe: capture actor, target, relevant combat state and available capabilities on the server thread.
2. Enumerate: ask a registered mod adapter for candidate abilities.
3. Filter: reject unavailable, unaffordable, invalid or unsupported actions.
4. Score: compare remaining actions using situation, prior outcomes and deterministic tie-breaking.
5. Execute: invoke the supported mod API with the original actor and target. The integration owns actual resource and cooldown enforcement.
6. Learn: attribute observable outcomes to an action token containing actor, original target, ability and expiration. Delayed effects must not be reassigned to a new target.
7. Clean up: expire action tokens and release state when entities leave or the server shuts down.

## Proposed boundaries

- Core: platform-independent scoring and bounded combat memory.
- API: versioned adapter contracts and capability descriptions.
- NeoForge bridge: server lifecycle, tick budgeting and entity resolution.
- Tensura adapter: skill discovery and valid activation via supported hooks.
- Test fixtures: deterministic synthetic abilities and delayed effect events.

## Failure handling

Unsupported abilities should be skipped rather than guessed. Missing integrations should disable only the relevant adapter. Cap memory per actor, bound candidate evaluation, avoid recursive execution, and handle target invalidation. Keep authoritative game state on the server thread.

## Verification

Unit tests should cover scoring, budget limits, duplicate outcomes and target switches. Dedicated-server tests must separately verify real skill behavior, compatibility and performance.
