#!/usr/bin/env python3
"""Build the Android package (android/): the native library per ABI with the
NDK's CMake toolchain, the game's files staged as APK assets, then Gradle.

    python tools/local/build_android.py [--abi arm64-v8a ...] [--no-gradle]

Needs the Android SDK and NDK (ANDROID_HOME or the default install folder),
a JDK 17+ (JAVA_HOME or Android Studio's), cmake, ninja and glslc on PATH.
The disc image is never packaged: the app asks for it on first launch."""
import re
import argparse, os, shutil, subprocess, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'android' / 'app'
ABIS = ('arm64-v8a', 'x86_64')


def sdk_dir():
    for name in ('ANDROID_HOME', 'ANDROID_SDK_ROOT'):
        if os.environ.get(name): return Path(os.environ[name])
    local = os.environ.get('LOCALAPPDATA')
    return Path(local) / 'Android' / 'Sdk' if local else Path.home() / 'Android' / 'Sdk'


def newest_ndk(sdk):
    found = sorted((p for p in (sdk / 'ndk').iterdir() if p.is_dir()), key=lambda p: [int(x) for x in p.name.split('.') if x.isdigit()])
    if not found: raise SystemExit(f'no NDK under {sdk / "ndk"}')
    return found[-1]


PLATFORM = 'android-29'


def build_library(abi, ndk):
    out = ROOT / f'build-android-{abi.split("-")[0]}'
    # Android 10 (API 29) at least: below it the NDK emulates thread-local
    # variables, a function call at every access (__emutls_get_address). The
    # game's state is thread-local since the redraw workers are threads, and
    # the emulation thread spent over 40% of its time in those calls: the game
    # ran at two thirds of its speed where it has all the processor it needs.
    cache = out / 'CMakeCache.txt'
    if not (out / 'build.ninja').exists() or not re.search(rf'^ANDROID_PLATFORM:\w+={PLATFORM}$', cache.read_text(errors='replace'), re.M):
        subprocess.run(['cmake', '-S', str(ROOT), '-B', str(out), '-G', 'Ninja',
                        f'-DCMAKE_TOOLCHAIN_FILE={(ndk / "build/cmake/android.toolchain.cmake").as_posix()}',
                        f'-DANDROID_ABI={abi}', f'-DANDROID_PLATFORM={PLATFORM}', '-DCMAKE_BUILD_TYPE=RelWithDebInfo',
                        '-DPSX_DEBUG_TOOLS=ON', '-DPSX_RECOMP_UI=OFF', '-DPSX_ENABLE_VULKAN=ON', '-DPSX_NETPLAY=OFF'], check=True)
    subprocess.run(['cmake', '--build', str(out), '--target', 'psx-runtime', '--parallel', str(os.cpu_count() or 4)], check=True)
    built = next(out.glob('lib*Recompiled.so'))
    host = next((ndk / 'toolchains/llvm/prebuilt').iterdir())
    strip = next(host.glob('bin/llvm-strip*'))
    dest = APP / 'libs' / abi / 'libmain.so'
    dest.parent.mkdir(parents=True, exist_ok=True)
    # The unstripped library carries half a gigabyte of debug information.
    subprocess.run([str(strip), '--strip-unneeded', '-o', str(dest), str(built)], check=True)
    return out


def stage_assets(build):
    """What sits beside the executable on a desktop, minus the disc."""
    dest = APP / 'staged-assets'
    if dest.exists(): shutil.rmtree(dest)
    dest.mkdir(parents=True)
    shutil.copyfile(ROOT / 'game.local.toml', dest / 'game.toml')
    shutil.copyfile(build / 'game_options.toml', dest / 'game_options.toml')
    shutil.copyfile(ROOT / 'android' / 'env.txt', dest / 'env.txt')
    for folder in ('bios', 'mods'):
        shutil.copytree(build / folder, dest / folder)
    (dest / 'assets').mkdir()
    shutil.copyfile(ROOT / 'assets' / 'psxrecomp.png', dest / 'assets' / 'psxrecomp.png')
    for folder in ('lights', 'atlas'):
        shutil.copytree(ROOT / 'assets' / folder, dest / 'assets' / folder)
    for pack in list(build.glob('ttk-*.pack')) + list(build.glob('ttk-fonts.json')):
        shutil.copyfile(pack, dest / pack.name)


def java_home():
    if os.environ.get('JAVA_HOME'): return os.environ['JAVA_HOME']
    studio = Path(os.environ.get('ProgramFiles', 'C:/Program Files')) / 'Android' / 'Android Studio' / 'jbr'
    return str(studio) if studio.exists() else None


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument('--abi', action='append', choices=ABIS, help='default: both')
    p.add_argument('--no-gradle', action='store_true', help='stage the library and assets only')
    p.add_argument('--release', action='store_true', help='assembleRelease (unsigned) instead of assembleDebug')
    a = p.parse_args()
    sdk = sdk_dir()
    ndk = newest_ndk(sdk)
    builds = [build_library(abi, ndk) for abi in (a.abi or ABIS)]
    stage_assets(builds[0])
    if a.no_gradle: return 0
    (ROOT / 'android' / 'local.properties').write_text('sdk.dir=' + sdk.as_posix() + '\n')
    env = os.environ.copy()
    if java_home(): env['JAVA_HOME'] = java_home()
    wrapper = ROOT / 'android' / ('gradlew.bat' if os.name == 'nt' else 'gradlew')
    task = 'assembleRelease' if a.release else 'assembleDebug'
    subprocess.run([str(wrapper), task], cwd=ROOT / 'android', env=env, check=True)
    for apk in (APP / 'build' / 'outputs' / 'apk').rglob('*.apk'): print('APK:', apk)
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
