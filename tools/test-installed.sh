#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 4 ]]; then
    echo "Usage: $0 /path/to/installed-server /path/to/addons /path/to/empty-test-dir base|full|crowd|targets|support|squad|patch|restart|bosses|adaptation|switching|shared-caster|kijin|endurance|packed-endurance|siege|coverage|nightmares-family|nightmares-waters|nightmares-lances|nightmares-hammers|nightmares-floors|nightmares-floor-damage|nightmares-cannons|nightmares-geysers|nightmares-bows|nightmares-blades|nightmares-saucers|nightmares-prisons|nightmares-ramparts|nightmares-unlimited|nightmares-unlimited-cap|nightmares-grapples|nightmares-load|load" >&2
    exit 2
fi
runtime=$(realpath "$1")
inputs=$(realpath "$2")
testdir=$(realpath -m "$3")
scenario=$4
case "$scenario" in base|full|crowd|targets|support|squad|patch|restart|bosses|adaptation|switching|shared-caster|kijin|endurance|packed-endurance|siege|coverage|nightmares-family|nightmares-waters|nightmares-lances|nightmares-hammers|nightmares-floors|nightmares-floor-damage|nightmares-cannons|nightmares-geysers|nightmares-bows|nightmares-blades|nightmares-saucers|nightmares-prisons|nightmares-ramparts|nightmares-unlimited|nightmares-unlimited-cap|nightmares-grapples|nightmares-load|load) ;; *) exit 2 ;; esac
cd "$(dirname "$0")/.."
mkdir -p "$testdir"
if [[ -n $(ls -A "$testdir") ]]; then
    echo "Verification directory must be empty: $testdir" >&2
    exit 2
fi
mkdir -p "$testdir/mods" "$testdir/classes" "$testdir/modules"
ln -s "$runtime/libraries" "$testdir/libraries"
cp "$runtime/eula.txt" "$testdir/"
cat > "$testdir/server.properties" <<'PROPERTIES'
allow-nether=false
level-type=minecraft\:flat
online-mode=false
server-ip=127.0.0.1
spawn-protection=0
simulation-distance=3
view-distance=3
PROPERTIES
for jar in "$runtime"/mods/*.jar; do
    case "$(basename "$jar")" in
        tensura-another*|*probe*|trnightmare*|*better_subs*|nightmareutils*|tensura_neb*|tensura_nef*|lumi_asmodeus*|tensura-aci*|tensura_aci*) continue ;;
    esac
    ln -s "$jar" "$testdir/mods/"
done
if [[ $scenario == kijin || $scenario == full || $scenario == patch || $scenario == bosses || $scenario == siege || $scenario == packed-endurance || $scenario == coverage || $scenario == nightmares-family || $scenario == nightmares-waters || $scenario == nightmares-lances || $scenario == nightmares-hammers || $scenario == nightmares-floors || $scenario == nightmares-floor-damage || $scenario == nightmares-cannons || $scenario == nightmares-geysers || $scenario == nightmares-bows || $scenario == nightmares-blades || $scenario == nightmares-saucers || $scenario == nightmares-prisons || $scenario == nightmares-ramparts || $scenario == nightmares-unlimited || $scenario == nightmares-unlimited-cap || $scenario == nightmares-grapples || $scenario == nightmares-load ]]; then
    nightmare_utils=$(find -L "$inputs" "$runtime/mods" -maxdepth 1 -name 'nightmareutils-0.1.0.jar' -print -quit)
    test -n "$nightmare_utils"
    ln -s "$nightmare_utils" "$testdir/mods/"
    nightmare=$(find -L "$inputs" "$runtime/mods" -maxdepth 1 -name 'trnightmare-1.0.6.6*.jar' -print -quit)
    test -n "$nightmare"
    ln -s "$nightmare" "$testdir/mods/"
    for jar in "$inputs"/tensura_neb*.jar "$inputs"/tensura_better_subs*.jar "$inputs"/tensura_nef*.jar; do
        test ! -f "$jar" || ln -s "$jar" "$testdir/mods/"
    done
fi
if [[ $scenario == patch || $scenario == packed-endurance ]]; then
    ln -s "$inputs/lumi_asmodeus-0.1.1-dev.jar" "$testdir/mods/"
fi
if [[ $scenario != load && $scenario != nightmares-load ]]; then
    mkdir -p "$testdir/config"
    printf "%s\n" experimentalProjectiles=true experimentalExtraSkills=true experimentalUniqueSkills=true experimentalUltimateSkills=true advancedUltimateSkills=true cooperativeCombat=true skillCombinations=true > "$testdir/config/tensura_aci.properties"
fi
if [[ $scenario == shared-caster ]]; then printf "%s\n" discoverUnusedMagic=true >> "$testdir/config/tensura_aci.properties"; fi
if [[ $scenario == kijin ]]; then
    printf "%s\n" experimentalNightmaresSubordinates=true discoverUnusedMagic=true >> "$testdir/config/tensura_aci.properties"
    mkdir -p "$testdir/config/nightmareutils"
    printf '%s\n' '{"schemaVersion":1,"enabled":true,"denylist":["tensura:lightning_lance","tensura:healer"]}' > "$testdir/config/nightmareutils/autocast.json"
fi
cp build/libs/tensura_aci-0.1.35-dev.jar "$testdir/mods/"
if [[ $scenario != load && $scenario != nightmares-load ]]; then
    manas=$(find -L "$testdir/mods" -name 'manascore-neoforge-4.0.0.2.jar' -print -quit)
    unzip -qq -j "$manas" 'META-INF/jars/*.jar' -d "$testdir/modules"
    jars=$(find -L "$testdir/libraries" "$testdir/modules" "$testdir/mods" -name '*.jar' | sort | paste -sd:)
    neo="$runtime/libraries/net/neoforged/neoforge/21.1.262/neoforge-21.1.262-server.jar"
    java -m jdk.compiler/com.sun.tools.javac.Main -source 21 -target 21 -proc:none -cp "$neo:$jars" \
        -d "$testdir/classes" verification/*.java
    python3 - "$testdir/mods/tensura_aci-0.1.35-dev.jar" "$testdir/classes" verification/fixture.mods.toml <<'PYFIXTURE'
import sys
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
jar, classes, extra = map(Path, sys.argv[1:])
temporary = jar.with_suffix(".tmp")
with ZipFile(jar) as source, ZipFile(temporary, "w", ZIP_DEFLATED) as target:
    for name in source.namelist():
        data = source.read(name)
        if name == "META-INF/neoforge.mods.toml":
            data += b"\n" + extra.read_bytes()
        target.writestr(name, data)
    for path in classes.rglob("*.class"):
        target.write(path, path.relative_to(classes).as_posix())
temporary.replace(jar)
PYFIXTURE
fi
cd "$testdir"
python3 - "$scenario" <<'PY'
import os, pathlib, subprocess, sys, time
scenario = sys.argv[1]
marker = 'For help, type "help"' if scenario in ("load","nightmares-load") else 'ACI-FIXTURE-DONE'
def run(phase):
    log = pathlib.Path(f"run-{phase}.log" if phase else "run.log")
    with log.open("w") as output:
        proc = subprocess.Popen(["java", "-Xmx"+os.environ.get("ACI_FIXTURE_HEAP","2600M"),
                                 "-XX:ActiveProcessorCount="+os.environ.get("ACI_FIXTURE_CPUS","4"), f"-Daci.scenario={scenario}", f"-Daci.restartPhase={phase}",
                                 "@libraries/net/neoforged/neoforge/21.1.262/unix_args.txt", "--nogui", "--port", "0"],
                                stdin=subprocess.PIPE, stdout=output, stderr=subprocess.STDOUT, text=True)
        try:
            deadline = time.monotonic() + 300
            while time.monotonic() < deadline and proc.poll() is None:
                time.sleep(0.5)
                data = log.read_text(errors="replace")
                if "ACI-FIXTURE-FAIL" in data or "Encountered an unexpected exception" in data:
                    break
                if marker in data:
                    # Let first-load chunk and Labyrinth generation finish before saving.
                    if scenario in ("load","nightmares-load"):
                        time.sleep(6)
                    proc.communicate("stop\n", timeout=45)
                    if proc.returncode != 0:
                        sys.exit(proc.returncode)
                    return
            print("\n".join(log.read_text(errors="replace").splitlines()[-90:]))
            sys.exit(1)
        finally:
            if proc.poll() is None:
                proc.kill()
                proc.wait()

for phase in ("write", "clear", "verify") if scenario == "restart" else ("",):
    run(phase)
PY
