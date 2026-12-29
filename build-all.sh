#!/usr/bin/env bash
# Builds the mod for every Minecraft version in versions/ and both loaders, and copies the jars to build/release/.
# Gradle needs Java 25 (set JAVA_HOME if it is not the default).
set -euo pipefail
cd "$(dirname "$0")"

rm -rf build/release
mkdir -p build/release

for file in versions/*.properties; do
    mc="$(basename "$file" .properties)"
    echo "=== Building for Minecraft ${mc}"
    # Drop the jars of the previous version first
    rm -rf fabric/build/libs neoforge/build/libs
    ./gradlew build -Pmc="${mc}"
    find fabric/build/libs neoforge/build/libs -name '*.jar' ! -name '*-sources.jar' -exec cp {} build/release/ \;
done

echo "=== Jars:"
ls -1 build/release
