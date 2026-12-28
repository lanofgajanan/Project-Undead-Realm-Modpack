#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
P="$HOME/.local/share/PrismLauncher"
L="$P/libraries"
J="$P/java/java-runtime-delta/bin"
D="$P/instances/undead realms modpack/minecraft/mods"
: "${T:?set T to disposable test root}"
T=$(realpath -e -- "$T")
[[ -d "$T" && "$T" == /tmp/ur-ops* && "$T" != /tmp/ur-ops ]]
server_mods=$(realpath -e -- "$T/server/mods")
[[ -d "$server_mods" && "$server_mods" == "$T/"* ]]
[[ -f "$T/server/server.properties" ]]
grep -qx 'server-ip=127.0.0.1' "$T/server/server.properties"

shopt -s nullglob
build_jars=(build/undead*.jar)
[[ ${#build_jars[@]} == 1 ]]
build_jar=${build_jars[0]}
[[ -f "$build_jar" && ! -L "$build_jar" ]]

server_jar="$server_mods/${build_jar##*/}"
[[ ! -L "$server_jar" && ( ! -e "$server_jar" || ( -f "$server_jar" && $(stat -c %h -- "$server_jar") == 1 ) ) ]]

if [[ "${URB_CLIENT_PROBE:-0}" == 1 ]]; then
  client_mods=$(realpath -e -- "$T/client/mods")
  [[ -d "$client_mods" && "$client_mods" == "$T/"* ]]
  client_jar="$client_mods/${build_jar##*/}"
  [[ ! -L "$client_jar" && ( ! -e "$client_jar" || ( -f "$client_jar" && $(stat -c %h -- "$client_jar") == 1 ) ) ]]
fi

out=$(mktemp -d "$T/classes.XXXXXX")
"$J/javac" -proc:none -classpath "build/classes:$L/net/neoforged/neoforge/21.1.268/neoforge-21.1.268-client.jar:$D/*:$(find "$L" -name '*.jar'|paste -sd:)" -d "$out" tests/*Probe.java
cp "$build_jar" "$server_jar"
"$J/jar" uf "$server_jar" -C "$out" .

if [[ "${URB_CLIENT_PROBE:-0}" == 1 ]]; then
  client_out=$(mktemp -d "$T/client-classes.XXXXXX")
  "$J/javac" -proc:none -classpath "build/classes:$L/net/neoforged/neoforge/21.1.268/neoforge-21.1.268-client.jar:$D/*:$(find "$L" -name '*.jar'|paste -sd:)" -d "$client_out" tests/client/TabletProbe.java
  cp "$build_jar" "$client_jar"
  "$J/jar" uf "$client_jar" -C "$client_out" .
fi
