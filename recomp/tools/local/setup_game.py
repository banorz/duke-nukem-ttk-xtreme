#!/usr/bin/env python3
"""Make the game from your own disc, in one step.

    python recomp/tools/local/setup_game.py [disc image] [--android] [--jobs N]

Checks the compiler, makes the Python environment, recompiles your SLUS-00583
disc into the game (build.py) and writes a launcher beside the repository's
README: play.bat on Windows, play.sh on Linux. --android also builds the APK
(build_android.py). No game data comes with the source: nothing here can be
built without the disc.

Standard library only, so it runs before the environment exists."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]          # recomp/
REPO = ROOT.parent
WINDOWS = os.name == 'nt'
MSYS2_PACKAGES = ('mingw-w64-x86_64-gcc mingw-w64-x86_64-cmake mingw-w64-x86_64-pkgconf '
                  'mingw-w64-x86_64-shaderc mingw-w64-x86_64-glslang mingw-w64-x86_64-spirv-cross '
                  'mingw-w64-x86_64-vulkan-headers')


def step(text):
    print(f'\n== {text}', flush=True)


def run(args, env=None, cwd=None):
    print('+', ' '.join(map(str, args)), flush=True)
    subprocess.run(list(map(str, args)), cwd=cwd or REPO, env=env, check=True)


def msys2_root():
    for candidate in (os.environ.get('MSYS2_ROOT'), 'C:/msys64', 'D:/msys64'):
        if candidate and (Path(candidate) / 'mingw64' / 'bin').is_dir():
            return Path(candidate)
    return None


def toolchain_path():
    """PATH with the compiler in front; exits with what to install if it is missing."""
    path = os.environ.get('PATH', '')
    if WINDOWS:
        root = msys2_root()
        if root is None:
            raise SystemExit('MSYS2 was not found (C:\\msys64, or set MSYS2_ROOT).\n'
                             'Install it from https://www.msys2.org, then in its "MSYS2 MINGW64" shell run:\n'
                             f'  pacman -S --needed {MSYS2_PACKAGES}')
        path = str(root / 'mingw64' / 'bin') + os.pathsep + path
        needed = ('gcc', 'g++', 'cmake', 'glslc')
        advice = f'In the "MSYS2 MINGW64" shell run:\n  pacman -S --needed {MSYS2_PACKAGES}'
    else:
        needed = ('gcc', 'g++', 'cmake', 'pkg-config')
        advice = 'Install them with your package manager; see documentation/04-build-and-run.md.'
    missing = [tool for tool in needed if not shutil.which(tool, path=path)]
    if missing:
        raise SystemExit(f'Missing from the toolchain: {", ".join(missing)}.\n{advice}')
    return path


def ensure_submodules():
    if (ROOT / 'psxrecomp' / 'runtime').is_dir() and (ROOT / 'recomp-ui').is_dir() and any((ROOT / 'recomp-ui').iterdir()):
        return
    if not (REPO / '.git').exists():
        # A downloaded source archive has no submodules and no way to fetch them.
        raise SystemExit('The framework folders are empty: this is a source archive, not a git clone.\n'
                         'Get the source with:\n'
                         '  git clone --recurse-submodules https://github.com/banorz/duke-nukem-ttk-overkill.git')
    step('Fetching the framework (git submodules)')
    run(['git', 'submodule', 'update', '--init', '--recursive'])


def ensure_environment():
    """The repository's own Python environment, with ninja and the image tools."""
    folder = REPO / '.venv'
    python = folder / ('Scripts/python.exe' if WINDOWS else 'bin/python')
    if not python.exists():
        step('Making the Python environment (.venv)')
        run([sys.executable, '-m', 'venv', folder])
    stamp = folder / '.requirements-installed'
    wanted = (ROOT / 'requirements-local.txt').read_bytes()
    if not stamp.exists() or stamp.read_bytes() != wanted:
        step('Installing the Python packages')
        run([python, '-m', 'pip', 'install', '--disable-pip-version-check', '-r', ROOT / 'requirements-local.txt'])
        stamp.write_bytes(wanted)
    return python


def ask_for_image():
    """A file window, where there is a desktop; None otherwise."""
    try:
        import tkinter
        from tkinter import filedialog
        window = tkinter.Tk()
        window.withdraw()
        chosen = filedialog.askopenfilename(title='Your Duke Nukem: Time to Kill disc image (USA, SLUS-00583)',
                                            filetypes=[('Disc image', '*.cue *.bin *.img *.ccd'), ('All files', '*.*')])
        window.destroy()
        return Path(chosen) if chosen else None
    except Exception:
        return None


def has_dump():
    game = REPO / 'game'
    return game.is_dir() and any(p.suffix.lower() in ('.cue', '.bin', '.img', '.ccd') for p in game.iterdir())


def write_launcher(python, path):
    if WINDOWS:
        root = msys2_root()
        target = REPO / 'play.bat'
        target.write_text('@echo off\r\n'
                          'rem Written by recomp/tools/local/setup_game.py. Opens the launch panel, then the game.\r\n'
                          f'cd /d "{ROOT}"\r\n'
                          f'set "PATH={root / "mingw64" / "bin"};%PATH%"\r\n'
                          f'"{python}" tools\\local\\launch_panel.py %*\r\n'
                          'if errorlevel 1 pause\r\n')
    else:
        target = REPO / 'play.sh'
        target.write_text('#!/bin/sh\n'
                          '# Written by recomp/tools/local/setup_game.py. Opens the launch panel, then the game.\n'
                          f'cd "{ROOT}" && exec "{python}" tools/local/launch_panel.py "$@"\n')
        target.chmod(0o755)
    return target


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument('image', nargs='?', type=Path, help='your disc image (.cue/.bin/.img); default: the one in game/, or a file window')
    p.add_argument('--android', action='store_true', help='also build the Android APK (needs the Android SDK, NDK and a JDK)')
    p.add_argument('--jobs', type=int, default=os.cpu_count() or 4, help='parallel compile jobs (default: every core)')
    a = p.parse_args()
    if a.jobs < 1: p.error('--jobs must be positive')
    if a.image is not None and not a.image.is_file(): p.error(f'no such file: {a.image}')

    if sys.version_info < (3, 11):
        raise SystemExit(f'Python 3.11 or newer is needed; this is {sys.version.split()[0]}. Start this script with a newer one.')
    step('Checking the compiler')
    path = toolchain_path()
    ensure_submodules()
    python = ensure_environment()

    image = a.image
    if image is None and not has_dump():
        image = ask_for_image()
        if image is None:
            raise SystemExit('No disc image. Give its path, or put your SLUS-00583 dump in game/.')

    env = os.environ.copy()
    env['PATH'] = str(python.parent) + os.pathsep + path
    step('Building the game from your disc (the first time takes a while)')
    command = [python, ROOT / 'tools/local/build.py', '--jobs', a.jobs]
    if image is not None: command += ['--image', image.resolve()]
    run(command, env=env)

    if a.android:
        step('Building the Android APK')
        run([python, ROOT / 'tools/local/build_android.py'], env=env, cwd=ROOT)

    launcher = write_launcher(python, path)
    step('Done')
    print(f'Play with: {launcher}')
    if a.android:
        print(f'APK: {ROOT / "android/app/build/outputs/apk/debug/app-debug.apk"}')
    return 0


if __name__ == '__main__':
    try:
        raise SystemExit(main())
    except subprocess.CalledProcessError as failed:
        raise SystemExit(f'\nStopped: a step failed (exit {failed.returncode}). The lines above say which.')
