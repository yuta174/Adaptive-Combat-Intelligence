# ACI .227 | Dragon Contact

Private server-only build. Use Java 21 and Minecraft 1.21.1 on NeoForge 21.1.250. See evidence/companions.sha256 for the 11 dependency files used in isolation. Back up the isolated server, stop it, replace the single ACI jar under mods/ with the one in server/, merge the following properties into config/tensura_aci.properties and restart. No ACI client install.

```properties
enabled=true
verifiedSkillDefaults=true
legacyNativeAdapters=false
experimentalNightmaresMagic=true
experimentalDragonContact=true
```

The new experimentalDragonContact switch defaults to false. Turn it off to disable all nine routes independently. The existing Nightmare switch can also expose other eligible skills. No changes to earlier defaults, ownership, evolution or the Amatsu selector. The build uses the JDK compiler against a local .250 patched server. For the Gradle build run aciJar from source/ with -PneoForgeServer=<patched-server-directory> -PcompileAddons=<dependency-directory>.

## New learned skills

* Blood Devil Hemorrhage, Ice Devil Zeroth Prison, Sand Devil Coffin, Sky God Tempest Cage and Wood Dragon Bind use the provider's HoldArt release. Each must match the exact spell and native type. Range must exceed four blocks, stay within native reach and not exceed 12 blocks. Only targets without Movement Interference. Native pulses stay attached to the selected victim after release.
* Fire Dragon Iron Fist, Lightning Dragon Jaw, Sky Dragon Claw and Sky Dragon Crushing Fang use the native short-range strike callbacks. The supported configuration caps reach and applicable secondary radius at five blocks each. Isolation is checked around the caster and target enclosing box, inflated by 12 blocks for strikes and two for holds. The deliberate margin prevents use in crowds. The gravity holds remain excluded because their native effects can leave a hazard.

Both families use mode 0. They require learned permanent skills, mutual hostile targeting with line of sight and the existing field policy for adult Goblins, Orcs, evolved Lizardmen and unowned Barghests, Giant Bears and Horned Bears. Opponents must be grounded, unowned adult vanilla Zombies or Skeletons. Skill use goes through the ACI decision loop, native slot, selector and release. ACI grants no skill or target and applies no custom damage. No dependency binaries included.

## Measured scope

On this narrow .250 stack a fixture-equipped Goblin attacked a Zombie with each of the nine skills. Every case showed one activation and release, the quoted MP debit, a cooldown and actual target HP loss. All five holds also applied Movement Interference. See evidence/contact-227/. This does not prove natural acquisition, every listed species, all underlying damage pulses, or combat after the target changes ownership mid-effect. No connected clients, full pack, or live testing.

Across 1,719 IDs, .226 to .227 moves nine entries from unsupported (1,174 to 1,165) to conditional (272 to 281). Mapped IDs increase from 278 to 287. Six inherited executable references and 267 discovery-only entries are unchanged. Prior evidence describes earlier binaries. Use inventory/execution.tsv delta_227 for this build. The earlier unsupported-review-226 table remains a historical snapshot.
