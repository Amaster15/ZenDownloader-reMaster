#!/usr/bin/env python3
"""Package prebuilt app/launcher JARs with extracted platform Java runtimes."""
import argparse
import hashlib
from pathlib import Path
import shutil
import zipfile
import tarfile

p = argparse.ArgumentParser()
p.add_argument('--version', required=True)
p.add_argument('--linux-runtime', type=Path, required=True)
p.add_argument('--windows-runtime', type=Path, required=True)
a = p.parse_args()
repo = Path(__file__).resolve().parents[1]
out = repo / 'app/build/releases' / a.version
out.mkdir(parents=True, exist_ok=True)
app = repo / f'app/build/custom-jars/ZenDownloader-{a.version}.jar'
launcher = repo / 'bootstrap/build/libs/launcher.jar'
assert launcher.is_file(), 'Build :bootstrap:packageBootstrapJar before packaging'
readme = '''ZenDownloader-reMaster {version}

Extract the entire ZIP before running. Keep app, runtime, and launcher.jar together.
Windows x64: double-click run.bat.
Linux x64: run bash install.sh to add the app to your applications menu.
The Linux .run installer does this directly without extracting a ZIP manually.
For portable use, run chmod +x run.sh, then ./run.sh.
Uninstall with the installed current/uninstall.sh; settings and videos are kept.
Java 21 is included. On first launch, the app automatically downloads a private
Chrome for Testing browser and matching driver from Google into ~/.zen_database/browser.
Missing FFmpeg/FFplay tools are downloaded from Tyrrrz/FFmpegBin into ~/.zen_database.
Internet access is required for first-time setup; progress appears in the app.
No separate Java or browser installation is required on Windows/Linux x64.
Linux requires the standard desktop libraries used by Chrome and FFplay.
On Ubuntu, the app checks for a blocked browser sandbox on startup and offers
Repair with administrator authentication when needed, including after in-app updates.
The scoped policy is applied only after approval. If graphical authentication is
unavailable, run bash setup-browser-apparmor.sh as your normal desktop user.
VLC and MPV are optional external players; FFplay is prepared automatically.
Settings and download history are stored in your user profile, outside this folder.

WCO retries default to 30 attempts after the initial attempt, 30 seconds apart.
HiAnime Fallback is enabled by default and runs after all WCO work finishes.
It requires an exact show/episode/language match; unavailable matches are skipped.
Normal HTTPS certificate validation is enabled by default.

Windows package is cross-built; interactive Windows testing was not available.
Source and issue information: https://github.com/Amaster15/ZenDownloader-reMaster
Original project: https://github.com/NobilityDeviant/ZenDownloader
'''.format(version=a.version)
assets = []
for os, runtime in [('windows', a.windows_runtime), ('linux', a.linux_runtime)]:
    name = f'ZenDownloader-reMaster-{a.version}-{os}-x64'
    stage = out / name
    if stage.exists():
        shutil.rmtree(stage)
    (stage / 'app').mkdir(parents=True)
    shutil.copy2(app, stage / 'app' / app.name)
    shutil.copy2(launcher, stage / 'launcher.jar')
    shutil.copytree(runtime, stage / 'runtime', symlinks=False)
    shutil.copy2(repo / 'LICENSE', stage / 'LICENSE')
    (stage / 'README.txt').write_text(readme)
    if os == 'windows':
        (stage / 'run.bat').write_bytes(b'@echo off\r\nset "DIR=%~dp0"\r\n"%DIR%runtime\\bin\\java.exe" -jar "%DIR%launcher.jar" %*\r\nif errorlevel 1 pause\r\n')
        assert (stage / 'runtime/bin/java.exe').exists()
    else:
        shutil.copy2(repo / 'scripts/setup-browser-apparmor.sh', stage / 'setup-browser-apparmor.sh')
        for helper in ['install.sh', 'uninstall.sh']:
            shutil.copy2(repo / 'scripts/linux' / helper, stage / helper)
        shutil.copy2(repo / 'app/src/main/resources/images/icon.png', stage / 'icon.png')
        script = stage / 'run.sh'
        script.write_text('#!/usr/bin/env bash\nset -euo pipefail\nDIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"\nexec "$DIR/runtime/bin/java" -jar "$DIR/launcher.jar" "$@"\n')
        script.chmod(0o755)
        (stage / 'runtime/bin/java').chmod(0o755)
    archive = out / (name + '.zip')
    with zipfile.ZipFile(archive, 'w', zipfile.ZIP_DEFLATED, compresslevel=6) as z:
        for file in sorted(stage.rglob('*')):
            if file.is_file():
                z.write(file, file.relative_to(out))
    assets.append(archive)
    if os == 'linux':
        payload = out / '.linux-install-payload.tar.gz'
        with tarfile.open(payload, 'w:gz') as tar:
            tar.add(stage, arcname='payload')
        digest = hashlib.sha256(payload.read_bytes()).hexdigest()
        installer = out / (name + '-install.run')
        header = r'''#!/usr/bin/env bash
set -euo pipefail
if [[ $(id -u) == 0 ]]; then echo 'Run this installer as your desktop user, without sudo.' >&2; exit 1; fi
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
line=$(awk '/^__ZEN_PAYLOAD__$/ {print NR + 1; exit}' "$0")
tail -n +"$line" "$0" > "$work/package.tar.gz"
printf '%s  %s\n' '__HASH__' "$work/package.tar.gz" | sha256sum --check --status || { echo 'Installer checksum failed.' >&2; exit 1; }
tar -xzf "$work/package.tar.gz" -C "$work"
bash "$work/payload/install.sh"
exit 0
__ZEN_PAYLOAD__
'''.replace('__HASH__', digest)
        with installer.open('wb') as output:
            output.write(header.encode())
            with payload.open('rb') as source:
                shutil.copyfileobj(source, output)
        installer.chmod(0o755)
        payload.unlink()
        assets.append(installer)
standalone = out / app.name
shutil.copy2(app, standalone)
assets.append(standalone)
(out / 'SHA256SUMS.txt').write_text(''.join(f'{hashlib.sha256(f.read_bytes()).hexdigest()}  {f.name}\n' for f in assets))
for f in assets:
    print(f'{f.name}: {f.stat().st_size:,} bytes')
