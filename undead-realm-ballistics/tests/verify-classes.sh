#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR/.."

JAVAP="/home/raughav/.local/share/PrismLauncher/java/java-runtime-delta/bin/javap"
CLASSES_DIR="build/classes/com/undeadrealm/ballistics"

if [[ ! -x "$JAVAP" ]]; then
    printf 'javap is not executable: %s\n' "$JAVAP" >&2
    exit 1
fi

if [[ ! -d "$CLASSES_DIR" ]]; then
    printf 'Class directory not found: %s\n' "$CLASSES_DIR" >&2
    exit 1
fi

shopt -s globstar nullglob
classes=("$CLASSES_DIR"/**/*.class)
if ((${#classes[@]} == 0)); then
    printf 'No class files found under %s\n' "$CLASSES_DIR" >&2
    exit 1
fi

common=()
client=()
for f in "${classes[@]}"; do
    if [[ $f == "$CLASSES_DIR"/client/* ]]; then client+=("$f"); else common+=("$f"); fi
done
(( ${#common[@]} > 0 ))
if (( ${#client[@]} )); then "$JAVAP" -v "${client[@]}" >/dev/null; fi
echo "Isolated client classes: ${#client[@]}"
count=$("$JAVAP" -v "${common[@]}" | awk '/net[./]minecraft[./]client[./]/ { n++ } END { print n+0 }')
echo "CLIENT_REF_COUNT=$count"
test "$count" -eq 0
