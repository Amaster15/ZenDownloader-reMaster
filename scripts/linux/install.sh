#!/usr/bin/env bash
set -euo pipefail
if [[ $(id -u) == 0 ]]; then echo 'Run this installer as your desktop user, without sudo.' >&2; exit 1; fi
source_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
data_home=${XDG_DATA_HOME:-$HOME/.local/share}
case "$data_home" in /*) ;; *) echo 'XDG_DATA_HOME must be absolute.' >&2; exit 1;; esac
# Desktop Exec fields have their own escaping rules. Spaces are supported.
if [[ "$data_home" == *[\"\$\`\\%]* || "$data_home" == *$'\n'* || "$data_home" == *$'\r'* ]]; then
 echo 'This installation path contains characters unsupported by the desktop launcher.' >&2; exit 1
fi
root="$data_home/zendownloader-remaster"
apps="$data_home/applications"
[[ -f "$source_dir/launcher.jar" && -f "$source_dir/runtime/bin/java" && -f "$source_dir/icon.png" && -f "$source_dir/run.sh" ]] || { echo 'Incomplete installer package.' >&2; exit 1; }
if [[ -e "$root" && ! -f "$root/.zen-installation" ]]; then echo "Refusing to replace an unrecognized directory: $root" >&2; exit 1; fi
mkdir -p "$root/versions" "$apps"
touch "$root/.zen-installation"
stage=$(mktemp -d "$root/versions/install-XXXXXXXX")
cleanup() { [[ -z ${stage:-} ]] || rm -rf -- "$stage"; }
trap cleanup EXIT
cp -a "$source_dir/." "$stage/"
chmod +x "$stage/run.sh" "$stage/runtime/bin/java" "$stage/uninstall.sh"
# One stable launcher path survives app updates and installer upgrades.
ln -s "${stage#"$root/"}" "$root/current.new.$$"
mv -Tf "$root/current.new.$$" "$root/current"
stage=''
entry=$(mktemp "$apps/.zen-launcher-XXXXXXXX")
cat > "$entry" <<DESKTOP
[Desktop Entry]
Type=Application
Version=1.0
Name=ZenDownloader reMaster
Comment=Browse, watch and download your series
Exec="$root/current/run.sh"
Icon=$root/current/icon.png
Terminal=false
Categories=AudioVideo;Video;
StartupNotify=true
DESKTOP
chmod 644 "$entry"
mv -f "$entry" "$apps/zendownloader-remaster.desktop"
if command -v update-desktop-database >/dev/null; then update-desktop-database "$apps" >/dev/null 2>&1 || true; fi
printf 'Installed ZenDownloader reMaster. Open it from your applications menu.\nLocation: %s\nUninstall: bash "%s/current/uninstall.sh"\n' "$root" "$root"
