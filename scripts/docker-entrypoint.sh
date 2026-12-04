#!/usr/bin/env bash
set -euo pipefail

case "${1:-backend}" in
    backend)
        if (( $# > 0 )); then shift; fi
        # JAVA_OPTS is a space-separated list of JVM arguments.
        exec java ${JAVA_OPTS:-} -jar /app/app.jar "$@"
        ;;
    desktop)
        : "${TRIBUNALTRACK_API_BASE_URL:?Set TRIBUNALTRACK_API_BASE_URL to your server address}"
        ;;
    *)
        echo "Usage: tribunaltrack-container [backend | desktop]" >&2
        exit 2
        ;;
esac

export DISPLAY=:99
session_dir="$(mktemp -d)"
export XDG_CONFIG_HOME="$session_dir/config"
export XDG_CACHE_HOME="$session_dir/cache"
pids=()

cleanup() {
    if (( ${#pids[@]} > 0 )); then
        kill "${pids[@]}" 2>/dev/null || true
        wait "${pids[@]}" 2>/dev/null || true
    fi
    rm -rf "$session_dir"
}

trap cleanup EXIT
trap 'exit 143' TERM
trap 'exit 130' INT

Xvfb "$DISPLAY" -screen 0 1440x900x24 -nolisten tcp -noreset &
pids+=("$!")
for (( attempt = 0; attempt < 50; attempt++ )); do
    if xdpyinfo >/dev/null 2>&1; then break; fi
    sleep 0.2
done
if ! xdpyinfo >/dev/null 2>&1; then
    echo "The virtual desktop could not start." >&2
    exit 1
fi

# VNC authentication accepts up to eight characters. Generate a new password
# for this viewer every time the container starts.
viewer_password="$(openssl rand -base64 6)"
x11vnc -storepasswd "$viewer_password" "$session_dir/vnc.pass" >/dev/null

openbox &
pids+=("$!")
x11vnc -localhost -rfbport 5900 -rfbauth "$session_dir/vnc.pass" -forever -quiet &
pids+=("$!")
websockify --web /usr/share/novnc 0.0.0.0:6080 127.0.0.1:5900 &
pids+=("$!")
JAVA_OPTS="${JAVA_OPTS:-} -Dprism.order=sw -Duser.home=$session_dir" \
    /opt/tribunaltrack-desktop/bin/tribunaltrack &
pids+=("$!")

printf 'Open http://127.0.0.1:6080/vnc.html?autoconnect=1&resize=scale\n'
printf 'Desktop viewer password: %s\n' "$viewer_password"
wait -n "${pids[@]}"
