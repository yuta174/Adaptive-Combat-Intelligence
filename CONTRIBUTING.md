# Contributing to ACI

ACI is in pre-release. The implementation is not yet available in this repository; architecture feedback and reproducible compatibility reports are welcome.

## Useful contributions
- Describe a mod integration use case and the relevant public API.
- Report a reproducible combat AI behavior with the exact mod versions.
- Propose a bounded decision algorithm or a test scenario.
- Once the source is imported, discuss focused fixes and tests before large changes.

## Bug report checklist
Include Minecraft, NeoForge, Java, ACI and relevant mod versions; client or dedicated server; expected and actual behavior; reproduction steps; and relevant sanitized log excerpts. Do not upload credentials, personal information or third-party binaries.

## Code expectations (once source is available)
Prefer deterministic tests, small changes and clear explanations. Respect skill ownership, resource costs, cooldowns, mod boundaries and server performance. Avoid unbounded per-tick searches and global mutable combat state. Disclose AI-assisted work where relevant to review, and verify the actual behavior yourself.

## Licensing
The source license is pending review. Do not submit third-party code or assets without appropriate rights. Before accepting code contributions, the maintainer will establish clear licensing terms.
