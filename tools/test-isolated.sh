#!/usr/bin/env bash
# Isolated policy smoke tests: no Minecraft runtime or proprietary mod jars required.
set -euo pipefail
cd "$(dirname "$0")/.."
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
find stubs -name '*.java' | sort > "$work/sources"
mkdir -p "$work/classes"
java -m jdk.compiler/com.sun.tools.javac.Main -source 21 -target 21 -proc:none -d "$work/classes" @"$work/sources"
java -m jdk.compiler/com.sun.tools.javac.Main -source 21 -target 21 -proc:none -cp "$work/classes" -d "$work/classes" \
  src/main/java/dev/tensura/aci/{DecisionBudget,Policy,Settings,LegacyConfig,SpellDiscovery,CombatMemory}.java \
  src/test/java/dev/tensura/aci/{DecisionBudgetTest,PolicyTest,SpellDiscoveryTest,MemoryTest}.java
for suite in DecisionBudgetTest PolicyTest SpellDiscoveryTest MemoryTest; do
  java -cp "$work/classes" "dev.tensura.aci.$suite"
done
