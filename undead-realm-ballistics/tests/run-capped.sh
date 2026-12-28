#!/usr/bin/env bash
# Run only disposable integration fixtures. Keep Java, Xvfb and child processes in the same transient unit.
set -euo pipefail
: "${T:?set T to the disposable fixture root}"
root=$(realpath -e -- "$T")
[[ "$root" == /tmp/ur-ops* && "$root" != /tmp/ur-ops && -d "$root" ]]
case "${1:-}" in
    client) max=5500M; minimum=7; duration=240 ;;
    server) max=4G; minimum=7; duration=480 ;;
    *) echo "Usage: T=/tmp/ur-ops... bash tests/run-capped.sh client|server command [args...]" >&2; exit 2 ;;
esac
dir=$(realpath -e -- "$root/$1")
[[ "$dir" == "$root/$1" ]]
if [[ "$1" == server ]]; then
    grep -qx 'server-ip=127.0.0.1' "$dir/server.properties"
fi
shift
(( $# > 0 ))
# Avoid overlapping fixtures and avoid competing with an active Prism session.
exec 9>"$root/.integration.lock"
flock -n 9 || { echo 'Another fixture is active' >&2; exit 1; }
if pgrep -f '^([^ ]*/)?java .*--gameDir .*PrismLauncher/instances/' >/dev/null; then
    echo 'Prism game running. Skipping fixture.' >&2
    exit 1
fi
(( $(awk '/^MemAvailable:/ {print $2}' /proc/meminfo) >= minimum*1024*1024 )) || {
    echo 'Insufficient available memory. Skipping fixture.' >&2
    exit 1
}
exec systemd-run --user --unit=urb-disposable --collect --wait --pipe \
    --working-directory="$dir" -p "MemoryMax=$max" -p MemorySwapMax=0 -p CPUQuota=350% \
    -p "RuntimeMaxSec=${duration}s" -p TimeoutStopSec=12s -p KillMode=control-group -p Nice=10 -- "$@"
