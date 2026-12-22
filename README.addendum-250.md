# Adaptive Combat Intelligence 0.1.250 | Paired Breaths Lab

Private server-side build. ACI can now request the matching learned Fire God Divine Aura or Devil Slayer Mode after the corresponding native breath chant starts. It asks the native skill system to switch off the mode it activated on that caster when the chant ends. Both breaths already existed. Only the two toggles are new coverage.

## Setup

Use Minecraft 1.21.1, Java 21, NeoForge 21.1.250 and the 11 companion names and hashes in evidence/companions.sha256. Stop the isolated server, replace the earlier ACI JAR with the single JAR in server/, edit config/tensura_aci.properties and restart.

```properties
enabled=true
verifiedSkillDefaults=true
legacyNativeAdapters=false
experimentalNightmaresMagic=true
experimentalSlayerChannels=true
experimentalPairedBreathModes=true
```

Omit the last setting or set it to false to retain plain breaths. It defaults off. The existing channels switch can also enable other learned attacks. No Arms or gravity settings are needed for these two pairings.

| New toggle | Required attack | Direct damage over equal observed damage ticks, off → on | Total MP |
|---|---|---|---|
| Fire God Divine Aura | Fire God Bellow | 276 → 386.4 HP over seven damage ticks | 44,000 |
| Devil Slayer Mode | Ice Devil Rage | 240 → 336 HP over four damage ticks | 43,000 |

In the isolated runs both activated once for 30,000 magicules on top of the ordinary breath price. The native breath cooldown was 10 seconds. Ice also applied Chill and Frost. Fire continued dealing damage after its initial pulses, so its recorded total depends on the observation window.

## Eligibility and limits

An adult unowned Goblin must already know both permanent skills, have an unmastered breath, and be fighting a mutual unowned adult vanilla Zombie. The existing channel requires a clear grounded engagement and native aim. Pairing also requires no player within 32 blocks, a ready matching mode and budget for activation, upkeep, breath and a 10% maximum magicule reserve. A missing, mismatched, vetoed or cooling mode leaves the ordinary attack available. Losing the target or obstructing the path at release can retain the mode payment without charging the breath.

123 isolated dedicated cases across enabled, opt-out and mismatched profiles. See evidence/paired-breaths-250. No natural learning, connected-client, long-session or full-pack claim. No change to evolution or prior profile selectors. The 1,719-skill catalog now contains 380 conditional, 6 executable references, 267 discovery-only and 1,066 unsupported. Those totals span profiles.
