# ACI 0.1.278 integrated lab — checkpoint

**Documentation-only branch update.** This report describes the supplied v278 compiled artifact; source on this branch is inherited from the v181 draft and is NOT the v278 source. The v278 JAR and source ZIP have not been uploaded.

## Build status
- Minecraft 1.21.1, Java 21, NeoForge 21.1.250.
- Reported successful compileAci, verifyModIdentity and aciJar.
- 4,054 classes; 1,433 mixin entries, no missing or duplicate class references reported.
- JAR: `tensura_aci-0.1.278-integrated-lab.jar`
- Reported SHA-256: `79c60228960e82cd5a94baddc25dd8f93273e9ff306f58b9a9571d67ac7011d8`
- Source archive: `ACI-v278-Compiled-Source.zip`
- Not server-booted or gameplay-tested. Do not deploy to a live server.

## Coverage
1,165/1,719 unique skill IDs have scoped execution routes (67.8%), +42 since v277. 554 remain outside this count. Some multi-mode skills have only one mode mapped. All new behavior remains gameplay-unverified. 771 draft route flags are reported present in code. New experimental toggles are off by default.

## Physical evolution
Manual Goblin → Hobgoblin native body evolution is implemented independently of autonomous scheduling. Existing legitimately bound Hobgoblin and Dragonewt stage-0 body state can be reconciled without replaying rewards. Fresh Lizardman → Dragonewt requirements are not bypassed. 49 pre-existing native entity transformations were audited, not newly implemented.

Operator test in a disposable lab:
```mcfunction
/aci evolve-form @e[type=tensura:goblin,sort=nearest,limit=1]
```
Native eligibility is required.

## Subsequent development (reported, not part of v278 qualification)
The shared manual race mechanism has reportedly compiled. A provider-backed bridge for TR Nightmare's NPC-hidden static race/skill lists is in development, without fake players or bypassing actual evolution requirements. No new artifact/version or gameplay evidence supplied for this work.

## Install precautions
Use only one ACI JAR in a disposable matching NeoForge .250 test profile with exact original addon dependencies, Tensura Reincarnated 2.0.1.5 and ManasCore 4.0.0.2. Preserve rollback checkpoints. This is not a stable release.
