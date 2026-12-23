#!/bin/bash
set -euo pipefail
shopt -s nullglob

cd "$(dirname "$0")"

STARSECTOR_CORE="${STARSECTOR_CORE:-../..}"
MODS_DIR="${MODS_DIR:-..}"

cleanup() {
    rm -rf bin sources.txt
}
trap cleanup EXIT

CLASSPATH=""
add_cp() {
    local jar="$1"
    if [ -f "$jar" ]; then
        CLASSPATH="${CLASSPATH:+$CLASSPATH:}$jar"
    fi
}

for jar in \
    "$STARSECTOR_CORE"/starfarer.api.jar \
    "$STARSECTOR_CORE"/json.jar \
    "$STARSECTOR_CORE"/xstream*.jar \
    "$STARSECTOR_CORE"/lwjgl.jar \
    "$STARSECTOR_CORE"/lwjgl_util.jar \
    "$STARSECTOR_CORE"/log4j*.jar \
    "$MODS_DIR"/LunaLib*/jars/*.jar; do
    add_cp "$jar"
done

if [ -z "$CLASSPATH" ]; then
    echo "Error: No Starsector API jars found under STARSECTOR_CORE=$STARSECTOR_CORE" >&2
    exit 1
fi

cleanup
mkdir -p bin jars
find src -name "*.java" | sort > sources.txt

javac -encoding UTF-8 -Xlint:-options --release 17 -sourcepath "" -implicit:none -cp "$CLASSPATH" -d bin @sources.txt
jar cf jars/orbiting_spoons.jar -C bin .

MAJOR_VERSIONS="$(javap -v -cp jars/orbiting_spoons.jar data.campaign.OS_ModPlugin | grep 'major version' | awk '{print $NF}')"
if [ "$MAJOR_VERSIONS" != "61" ]; then
    echo "Error: Expected Java 17 bytecode (major version 61), got: ${MAJOR_VERSIONS:-none}" >&2
    exit 1
fi

echo "Build complete! Output: jars/orbiting_spoons.jar (bytecode major version: $MAJOR_VERSIONS)"
