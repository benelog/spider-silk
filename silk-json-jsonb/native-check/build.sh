#!/usr/bin/env bash
# Checks that the JSON-B additions behave the same in a GraalVM native image as
# on the JVM. It compiles src/check against the repository's silk-json modules
# through silk-json-processor, runs it on the JVM, builds it as two native
# images, one with no locale included and one with the locales the check names,
# and compares each image's output with the JVM's byte for byte.
#
#   GRAALVM_HOME=~/.sdkman/candidates/java/25.2.4-graalce silk-json-jsonb/native-check/build.sh
#
# The image without the locales is expected to differ: a locale the build leaves
# out falls back to Locale.ROOT's data with no error. The script fails only when
# the image with the locales differs. Each image takes about a minute to build.
# The output goes to silk-json-jsonb/build/native-check.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
repo=$(cd "$here/../.." && pwd)
graal=${GRAALVM_HOME:-$HOME/.sdkman/candidates/java/25.2.4-graalce}
out=$repo/silk-json-jsonb/build/native-check
locales=de-DE,fr-FR,de-CH,ar-EG,en-IN

paths=$(cd "$repo" && ./gradlew -q -I "$here/classpath.gradle" :silk-json-jsonb:nativeCheckClasspath)
libs=$(sed -n 's/^classpath=//p' <<< "$paths")
processor=$(sed -n 's/^processorpath=//p' <<< "$paths")

rm -rf "$out" && mkdir -p "$out/classes" "$out/generated"
"$graal/bin/javac" -d "$out/classes" -s "$out/generated" -processorpath "$processor" \
    -cp "$libs" "$here"/src/check/*.java
cp="$out/classes:$libs"

"$graal/bin/java" -cp "$cp" check.Main > "$out/jvm.txt"
"$graal/bin/java" -cp "$cp" check.Main probe > "$out/jvm-probe.txt"

build() { # name, extra native-image options...
    local name=$1
    shift
    "$graal/bin/native-image" "$@" -cp "$cp" check.Main -o "$out/$name" > "$out/$name-build.log" 2>&1
    "$out/$name" > "$out/$name.txt" || true
    "$out/$name" probe > "$out/$name-probe.txt" || true
}
build native-default
build native-locales -H:IncludeLocales=$locales

status=0
for name in native-default native-locales; do
    if cmp -s "$out/jvm.txt" "$out/$name.txt"; then
        echo "$name: same as the JVM"
    else
        echo "$name: DIFFERS from the JVM"
        diff "$out/jvm.txt" "$out/$name.txt" || true
        if [ "$name" = native-locales ]; then
            status=1
        fi
    fi
done
exit $status
