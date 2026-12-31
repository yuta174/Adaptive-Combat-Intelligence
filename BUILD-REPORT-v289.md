# ACI 0.1.289 integrated lab — native evolution interoperability

## Result
- Tensura's actual force-evolution command recognizes qualified ACI NPC races and uses registered next forms. Example: `/tensura edit forceevo @e[type=tensura:giant_ant,sort=nearest,limit=1] race true`.
- Explicit administrators can skip an ordinary EP-only requirement; special evolution prerequisites and protected actor state remain enforced. Automatic progression remains normal, not forced. The native rewards option is honored on ordinary profile-only routes; physical forms require rewards enabled. Unrecognized mobs and players retain stock command behavior.
- Ascension 3.0.1 Ctrl+L > Subordinates shows the real registered race, compact progression state, and native eligible Evolve/Check control. Owner + Ascendancy talent required, normal prerequisites enforced at action time, no forced EP, new world claims, or arbitrary race selection. The server annotates its existing roster packet, and the client detail panel understands those fields. Existing physical controls remain native.

## Verification
- Java 21 / NeoForge 21.1.250 / Minecraft 1.21.1 / Tensura 2.0.1.5: compilation and identity checks passed.
- Exact packaged JAR loaded full addon client through texture-atlas startup and full dedicated server reached world-ready; isolated server cleanly stopped.
- Exact native administrator command: Giant Ant changed to `mysticism:hardshell_ant_insectar`; Goblin changed to `tensura:hobgoblin` with real physical form. Both transitions confirmed by the subsequent native race query.
- Isolated server fixture exercised actual Ascension native Evolve handler. Incorrect owner and missing talent denied; low-EP ant stayed Hardshell Ant; at 5M base magicules it evolved to Hardshell Ant Insectar and retained ownership. Owner-scoped packet projection left the source saved row unchanged.
- Actual client SubordinateScreen fixture confirmed Evolve/Check visibility for live ACI route; stock no-route and dead rows hidden. Human click-through and wider gameplay are still unverified.
- No live Vance changes; full addon pack remains required. Base-only compatibility still unresolved from v288. No skill-by-skill or multiplayer protocol qualification.

## Unchanged coverage
1,334/1,719 scoped skills (77.6%); 385 remain. 705/705 conditional race classes, including six existing-holder-only. These counts are implementation coverage, not a gameplay certification.

## SHA-256
- JAR: `06ba4ed0308a96a113b5bfdc84bb4c2dd4820c738c30cfc301dce3b9edd6b365`
- Source ZIP: `830c71a6233527cf1b7dec66a31d1517924c7dbc27ca39db1d943cc64b3804ab`

Replace v288, never install both.
