# Contributing to ACI

ACI is in pre-release. The development source is available here; a complete reproducible NeoForge build and public release are still pending.

## Useful contributions
- Describe a mod integration use case and the relevant public API.
- Report a reproducible combat AI behavior with the exact mod versions.
- Propose a bounded decision algorithm or a test scenario.
- Submit focused fixes, tests, or documentation improvements; discuss large changes first.

## Bug report checklist
Include Minecraft, NeoForge, Java, ACI and relevant mod versions; client or dedicated server; expected and actual behavior; reproduction steps; and relevant sanitized log excerpts. Do not upload credentials, personal information or third-party binaries.

## Code expectations
Prefer deterministic tests, small changes and clear explanations. Respect skill ownership, resource costs, cooldowns, mod boundaries and server performance. Avoid unbounded per-tick searches and global mutable combat state. Disclose AI-assisted work where relevant to review, and verify the actual behavior yourself.

Run the isolated policy smoke tests using Java 21 and `bash tools/test-isolated.sh`. Passing these tests does not establish real-mod compatibility.

## Licensing
Original ACI code and associated documentation are available under the [MIT License](LICENSE). By submitting original contributions, you agree to license them under MIT and confirm that you have the right to do so. Third-party materials retain their own applicable licenses and notices. Do not submit code or assets without appropriate rights.
