#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR/.."

JDK="$HOME/.local/share/PrismLauncher/java/java-runtime-delta/bin"

./build.sh
bash tests/verify-classes.sh

TEST_CLASSES_DIR="$(mktemp -d build/test-classes.XXXXXX)"
"$JDK/javac" --release 21 -encoding UTF-8 -proc:none \
    -cp build/classes -d "$TEST_CLASSES_DIR" \
    tests/TreasuryTest.java tests/RecoveryTrackTest.java

"$JDK/java" -ea -cp "build/classes:$TEST_CLASSES_DIR" \
    com.undeadrealm.ballistics.TreasuryTest
"$JDK/java" -ea -cp "build/classes:$TEST_CLASSES_DIR" RecoveryTrackTest

JAR="build/undead_realm_ballistics-1.3.0.jar"
if "$JDK/jar" tf "$JAR" | grep -E '(^|/)[^/]*Probe[^/]*\.class$' >/dev/null; then
    printf 'Unexpected Probe class found in %s\n' "$JAR" >&2
    exit 1
fi

python3 - src/main/resources "$JAR" <<'PY'
import json
import pathlib
import struct
import sys
import zipfile

root = pathlib.Path(sys.argv[1])
files = sorted(root.rglob("*.json"))
if not files:
    raise SystemExit(f"No JSON resources found under {root}")
for path in files:
    json.loads(path.read_text(encoding="utf-8"))
print(f"Validated {len(files)} JSON resources.")

with zipfile.ZipFile(sys.argv[2]) as jar:
    for name in ("ark", "distress_beacon"):
        model_path = f"assets/undead_realm_ballistics/models/item/{name}.json"
        model = json.loads(jar.read(model_path))
        expected = f"undead_realm_ballistics:item/{name}"
        if model.get("textures", {}).get("layer0") != expected:
            raise SystemExit(f"{model_path}: layer0 must be {expected}")

        texture_path = f"assets/undead_realm_ballistics/textures/item/{name}.png"
        png = jar.read(texture_path)
        if png[:8] != b"\x89PNG\r\n\x1a\n" or struct.unpack(">II", png[16:24]) != (32, 96):
            raise SystemExit(f"{texture_path}: expected a 32x96 PNG")

        meta_path = texture_path + ".mcmeta"
        animation = json.loads(jar.read(meta_path)).get("animation", {})
        frames = animation.get("frames")
        if not isinstance(frames, list):
            raise SystemExit(f"{meta_path}: animation frames must be a list")
        indexes = set()
        for frame in frames:
            if not isinstance(frame, dict) or type(frame.get("index")) is not int or frame["index"] not in (0, 1, 2):
                raise SystemExit(f"{meta_path}: frames must use indexes 0, 1, and 2")
            if type(frame.get("time")) is not int or frame["time"] <= 0:
                raise SystemExit(f"{meta_path}: frame times must be positive")
            indexes.add(frame["index"])
        if indexes != {0, 1, 2}:
            raise SystemExit(f"{meta_path}: frames must use indexes 0, 1, and 2")
print("Validated packaged item models, textures, and animations.")
PY
