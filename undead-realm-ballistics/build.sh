#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
JDK="/home/raughav/.local/share/PrismLauncher/java/java-runtime-delta/bin"
LIBS="/home/raughav/.local/share/PrismLauncher/libraries"
MODS="/home/raughav/.local/share/PrismLauncher/instances/undead realms modpack/minecraft/mods"

BUILD_DIR="$PROJECT_DIR/build"
CLASSES_DIR="$BUILD_DIR/classes"
OUT_JAR="$BUILD_DIR/undead_realm_ballistics-1.3.0.jar"

rm -rf "$BUILD_DIR"
mkdir -p "$CLASSES_DIR"

CP_JARS=(
  "$LIBS/net/neoforged/neoforge/21.1.268/neoforge-21.1.268-client.jar"
  "$LIBS/net/neoforged/neoforge/21.1.268/neoforge-21.1.268-universal.jar"
  "$LIBS/net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar"
  "$LIBS/net/neoforged/fancymodloader/loader/4.0.45/loader-4.0.45.jar"
  "$LIBS/net/neoforged/bus/8.0.5/bus-8.0.5.jar"
  "$LIBS/net/neoforged/mergetool/2.0.0/mergetool-2.0.0-api.jar"
  "$LIBS/org/lwjgl/lwjgl-glfw/3.3.3/lwjgl-glfw-3.3.3.jar"
  "$LIBS/net/fabricmc/sponge-mixin/0.15.2+mixin.0.8.7/sponge-mixin-0.15.2+mixin.0.8.7.jar"
  "$LIBS/com/electronwill/night-config/core/3.8.3/core-3.8.3.jar"
  "$LIBS/com/electronwill/night-config/toml/3.8.3/toml-3.8.3.jar"
  "$LIBS/org/slf4j/slf4j-api/2.0.17/slf4j-api-2.0.17.jar"
  "$LIBS/org/apache/commons/commons-lang3/3.14.0/commons-lang3-3.14.0.jar"
  "$LIBS/com/google/guava/guava/32.1.2-jre/guava-32.1.2-jre.jar"
  "$LIBS/com/google/code/findbugs/jsr305/3.0.2/jsr305-3.0.2.jar"
  "$LIBS/com/mojang/brigadier/1.3.10/brigadier-1.3.10.jar"
  "$LIBS/com/mojang/datafixerupper/8.0.16/datafixerupper-8.0.16.jar"
  "$LIBS/it/unimi/dsi/fastutil/8.5.12/fastutil-8.5.12.jar"
  "$LIBS/io/netty/netty-buffer/4.1.97.Final/netty-buffer-4.1.97.Final.jar"
  "$LIBS/com/mojang/authlib/6.0.54/authlib-6.0.54.jar"
  "$LIBS/com/google/code/gson/gson/2.10.1/gson-2.10.1.jar"
  "$LIBS/org/joml/joml/1.10.5/joml-1.10.5.jar"
  "$MODS/tacz-neoforge-1.21.1-1.2.0-hotfix2.jar"
  "$MODS"/{superbwarfare-,simpleenemymod-,tacz_sewv-,curios-neoforge-,PlayerRevive_}*.jar
  "$LIBS"/io/netty/netty-common/*/netty-common-*.jar
)

CP="$(IFS=:; echo "${CP_JARS[*]}")"

mapfile -t SOURCES < <(find "$PROJECT_DIR/src/main/java" -name "*.java" | sort)

echo "Compiling ${#SOURCES[@]} source files with JDK 21 (--release 21)..."
"$JDK/javac" --release 21 -encoding UTF-8 -proc:none -Xlint:deprecation -Xlint:unchecked \
  -cp "$CP" -d "$CLASSES_DIR" "${SOURCES[@]}"

echo "Copying resources..."
cp -r "$PROJECT_DIR/src/main/resources/"* "$CLASSES_DIR/"

echo "Packaging $OUT_JAR..."
"$JDK/jar" --create --file "$OUT_JAR" -C "$CLASSES_DIR" .

echo "Done! Built: $OUT_JAR ($(stat -c%s "$OUT_JAR") bytes)"
