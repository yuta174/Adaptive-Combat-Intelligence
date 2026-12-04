#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
test -d build/classes/aci
mkdir -p build/policy-stubs build/policy-tests
find stubs -name '*.java' > build/policy-stub-sources
find src/test -name '*.java' > build/policy-test-sources
java -m jdk.compiler/com.sun.tools.javac.Main -source 21 -target 21 -proc:none \
    -d build/policy-stubs @build/policy-stub-sources
java -m jdk.compiler/com.sun.tools.javac.Main -source 21 -target 21 -proc:none \
    -cp build/classes/aci:build/policy-stubs -d build/policy-tests @build/policy-test-sources
for file in src/test/java/dev/tensura/aci/*Test.java; do
    suite=$(basename "$file" .java)
    java -cp build/classes/aci:build/policy-stubs:build/policy-tests "dev.tensura.aci.$suite"
done
