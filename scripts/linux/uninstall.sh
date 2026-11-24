#!/usr/bin/env bash
set -euo pipefail
here=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)
root=$(dirname -- "$(dirname -- "$here")")
[[ -f "$root/.zen-installation" && "$here" == "$root/versions/"* ]] || { echo 'Run the uninstaller from the installed application.' >&2; exit 1; }
read -r -p 'Remove ZenDownloader from this account? Settings and downloaded videos will be kept. [y/N] ' answer
[[ "$answer" == y || "$answer" == Y ]] || exit 0
apps="$(dirname -- "$root")/applications"
rm -f -- "$apps/zendownloader-remaster.desktop"
rm -rf -- "$root"
if command -v update-desktop-database >/dev/null; then update-desktop-database "$apps" >/dev/null 2>&1 || true; fi
echo 'ZenDownloader removed. Settings and videos were kept.'
