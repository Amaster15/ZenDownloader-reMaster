"""Exercise installer/upgrade/uninstall without touching the real user's menu."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile

repo = Path(__file__).resolve().parents[1]
with tempfile.TemporaryDirectory(prefix='zen installer ') as temp:
    base = Path(temp)
    package = base / 'package'
    (package / 'runtime/bin').mkdir(parents=True)
    (package / 'app').mkdir()
    for name in ['launcher.jar', 'icon.png', 'app/ZenDownloader-1.4.7.jar']:
        (package / name).write_text('fixture')
    (package / 'runtime/bin/java').write_text('#!/bin/sh\nexit 0\n')
    (package / 'run.sh').write_text('#!/bin/sh\necho launcher-ok\n')
    for name in ['install.sh', 'uninstall.sh']:
        shutil.copy(repo / 'scripts/linux' / name, package / name)
    user_home = base / 'home'
    user_home.mkdir()
    data = user_home / '.local/share'
    env = dict(os.environ, HOME=str(user_home), XDG_DATA_HOME=str(data))
    settings = user_home / '.zen_database'
    settings.mkdir()
    (settings / 'keep').write_text('settings')
    subprocess.run(['bash', str(package / 'install.sh')], env=env, check=True, capture_output=True)
    root = data / 'zendownloader-remaster'
    old = (root / 'current').resolve()
    entry = data / 'applications/zendownloader-remaster.desktop'
    assert 'Name=ZenDownloader reMaster' in entry.read_text()
    assert subprocess.check_output([str(root/'current/run.sh')]).strip() == b'launcher-ok'
    if shutil.which('desktop-file-validate'):
        subprocess.run(['desktop-file-validate', str(entry)], check=True)
    subprocess.run(['bash', str(package / 'install.sh')], env=env, check=True, capture_output=True)
    assert (root / 'current').resolve() != old and old.exists()
    subprocess.run(['bash', str(root/'current/uninstall.sh')], input='n\n', text=True, check=True, capture_output=True)
    assert entry.exists()
    subprocess.run(['bash', str(root/'current/uninstall.sh')], input='y\n', text=True, check=True, capture_output=True)
    assert not root.exists() and not entry.exists() and (settings/'keep').read_text() == 'settings'
    root.mkdir();(root/'unknown').write_text('keep')
    result = subprocess.run(['bash', str(package/'install.sh')],env=env,capture_output=True)
    assert result.returncode != 0 and (root/'unknown').exists()
print('PASS: installation, spaced paths, valid menu entry, launcher, upgrade, cancel/uninstall, settings preservation, unknown directory protection')
