# Development roadmap

All milestones below are planned unless supported by a linked commit and reproducible test result.

## M0 — Source import and licensing
- [ ] Obtain the current original development source and version history where available.
- [ ] Review ownership, dependency licenses and redistribution rights; exclude secrets, local worlds, proprietary JARs and generated files.
- [ ] Select a compatible open-source license for original code.
- [ ] Reproduce the Java 21 / NeoForge 1.21.1 build from a clean checkout.

## M1 — Combat engine
- [ ] Define immutable combat observations and ability descriptors.
- [ ] Add deterministic ability scoring, cost/cooldown validation and bounded scheduling.
- [ ] Associate delayed outcomes with original actor, target and ability; test target switching, despawn and duplicate events.
- [ ] Provide safe fallback when no legal action is available.

## M2 — Mod integration
- [ ] Identify supported Tensura API hooks and entity skill ownership rules.
- [ ] Verify skill discovery and activation for representative skill-bearing mobs.
- [ ] Respect actual casting rules and resource deductions; avoid bypasses unless explicitly supported by the underlying ability.
- [ ] Test targeted boss integration and generic skill-bearing entities separately.

## M3 — Public integration API
- [ ] Document adapter discovery, capability checks, execution results and lifecycle.
- [ ] Provide a minimal example adapter and versioning policy.
- [ ] Add test fixtures for unsupported skills and missing dependencies.

## M4 — Release readiness
- [ ] Test on a dedicated server with multiple mobs, projectiles and target switching.
- [ ] Benchmark against a baseline with identical worlds, settings and entity counts; report MSPT and percentiles.
- [ ] Verify resource conservation, cleanup, bounded queues and safe failure paths.
- [ ] Publish reproducible build instructions, compatibility matrix, known limitations and release notes.

## M5 — Community
- [ ] Publish a playable release when validated.
- [ ] Welcome independent bug reports, adapters and documentation improvements.
- [ ] Track adoption using real release and contribution data.
