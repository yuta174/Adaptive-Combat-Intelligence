> **Unverified branch:** See [ACI source draft v181](DRAFT-v181.md) for scope and verification status. This is not a release.

# Adaptive Combat Intelligence

## Development branch 0.1.129

[Native progression and casting setup](NATIVE-PROGRESSION.md) covers this branch. Java 21 compilation succeeded. Gameplay qualification is pending. Experimental features require explicit opt-in. The private offline Skeleton profile is omitted, so that optional path stays disabled. No binary release accompanies this branch.

The release notes below apply to 0.1.102.

Adaptive Combat Intelligence (ACI) lets eligible Tensura mobs cast supported skills they already possess. Tensura controls the native effects, requirements, cooldowns and costs.

## 0.1.102 Wind lab prerelease scope

The tested runtime is **Minecraft 1.21.1, Java 21 and NeoForge 21.1.250** with the exact six base mods below. The dedicated server runs ACI. Two matching graphical clients connected as spectators without ACI installed and observed server-side gameplay. Wider modpacks, mastered Wind modes, direct player targeting and sustained production deployment are outside this qualification.

| Dependency | Version | SHA-256 |
| --- | --- | --- |
| Tensura Reincarnated | 2.0.1.5 | `e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549` |
| ManasCore | 4.0.0.2 | `29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d` |
| Architectury API | 13.0.8 | `5ec578f814e8cca87aeffa6e424032e78d9ea5ea6b603dd834c2dc13c31141ee` |
| GeckoLib | 4.9.3 | `20a1995e4074f387ff549e2c57ea79dd7d41ee83c6afb9dd6a6e840e592d1c47` |
| SmartBrainLib | 1.16.7 | `fe0d5b2be0d721828526507a1bf0912782b8c3daf195839901550a576dc78cbf` |
| TerraBlender | 4.1.0.8 | `0c49b5ef447a7f09100e9a210888a7347fbda0aa75322063991f6063b25fe3f9` |

On this profile, install `tensura_aci-0.1.102-wind-250-lab.jar` in the dedicated server's `mods` folder and remove earlier ACI versions from that folder. Players need the matching base profile. The qualified Wind modes run through the default verified path and require the mob to possess the corresponding skill. The tested JAR's SHA-256 is `f7c1b57c68e49d8c1405f9da930ac1815cf4a3b4eced62c82b91224012c27dd6`.

In the isolated connected test, Wind Blade dealt 20 damage in one native event and Wind Cutter dealt 40 total damage in two events from the same projectile. Each cast launched one projectile and paid 500 magicules once. Spirit restrictions, allied obstruction, target withdrawal, and the Healer control passed. Dedicated Recovery and Full Recovery regression passed 93 checks on the same production build. The release does not qualify production modpacks.

## Build from source

The original build uses Java 21 and Gradle 9.2.1 with a locally installed NeoForge **21.1.262 compile SDK**. This SDK version is separate from the .250 runtime qualification above. Obtain the required mod JARs independently and place any optional compile-time addon dependencies in a separate local directory.

```sh
./gradlew --offline aciJar \
  -PneoForgeServer=/path/to/neoforge-21.1.262-server \
  -PcompileAddons=/path/to/local-compile-dependencies
```

The JAR is written to `build/libs`. Run `bash tools/test-isolated.sh` for dependency-free policy checks, or `bash tools/test-policies.sh` after building for the full policy suite. Older engineering documents describe older versions.

ACI source is available under the [MIT License](LICENSE).
