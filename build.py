"""Build Frickbears3DS with JDK 21 and Android SDK 34. No game files needed."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parent
APP = ROOT / "app"
BUILD = ROOT / "out"
DEPS = ROOT.parent / 'build/frickbears3'
GM = DEPS / 'gmrunner'
SDL = GM / 'third_party/SDL2/android-project/app/src/main/java'
NATIVE = DEPS / 'native'


def run(*args):
    subprocess.run([str(arg) for arg in args], cwd=ROOT, check=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--unsigned", action="store_true", help="Skip local debug signing")
    parser.add_argument("--sdk", default=os.getenv("ANDROID_HOME") or os.getenv("ANDROID_SDK_ROOT"))
    args = parser.parse_args()
    compiler = shutil.which("javac")
    if not compiler:
        parser.error("Add the JDK bin directory to PATH.")
    jdk = Path(compiler).resolve().parent
    java = jdk / "java"
    javac = [compiler, "--release", "8", "-parameters", "-Xlint:-options", "-encoding", "UTF-8"]
    BUILD.mkdir(exist_ok=True)
    if not args.sdk:
        parser.error("Set ANDROID_HOME or pass --sdk PATH.")
    sdk = Path(args.sdk).expanduser().resolve()
    tools = sdk / "build-tools/34.0.0"
    api = sdk / "platforms/android-34/android.jar"
    if not api.is_file() or not tools.is_dir():
        parser.error("Install platforms;android-34 and build-tools;34.0.0 in " + str(sdk))

    with tempfile.TemporaryDirectory(dir=BUILD) as tmp:
        t = Path(tmp)
        classes = t / "classes"
        run(*javac, "-cp", api, "-d", classes, *sorted(APP.glob("*.java")), *sorted(SDL.rglob("*.java")))
        with zipfile.ZipFile(t / "launcher.jar", "w", zipfile.ZIP_DEFLATED) as jar:
            for entry in sorted(classes.rglob("*.class")):
                jar.write(entry, entry.relative_to(classes))
        run(java, "-cp", tools / "lib/d8.jar", "com.android.tools.r8.D8",
            "--min-api", "30", "--release", "--lib", api,
            "--output", t, t / "launcher.jar")
        aapt = tools / "aapt2"
        run(aapt, "compile", "--dir", APP / "res", "-o", t / "res.zip")
        run(aapt, "link", "-I", api, "--manifest", APP / "AndroidManifest.xml",
            "-o", t / "base.apk", t / "res.zip")
        strip = sdk / "ndk/27.2.12479018/toolchains/llvm/prebuilt/windows-x86_64/bin/llvm-strip"
        with zipfile.ZipFile(t / "base.apk", "a", compression=zipfile.ZIP_DEFLATED) as apk:
            for so in [NATIVE / "libmain.so", NATIVE / "SDL2/libSDL2.so"]:
                run(strip,"--strip-unneeded","-o", t / so.name,so)
                apk.write(t / so.name, "lib/arm64-v8a/" + so.name)
            for lic in (GM / "licenses").glob("*.txt"):
                apk.write(lic, "assets/licenses/" + lic.name)
            apk.write(ROOT / "gmrunner.ini", "assets/gmrunner.ini")
            apk.write(t / "classes.dex", "classes.dex")
        aligned = t / "aligned.apk"
        run(tools / "zipalign", "-f", "4", t / "base.apk", aligned)
        if args.unsigned:
            result = BUILD / "Frickbears3DS-unsigned.apk"
            shutil.copyfile(aligned, result)
        else:
            # Use the Android debug keystore only for local development.
            key = Path.home() / ".android/debug.keystore"
            key.parent.mkdir(exist_ok=True)
            if not key.exists():
                run(jdk / "keytool", "-genkeypair", "-keystore", key, "-alias", "androiddebugkey",
                    "-storepass", "android", "-keypass", "android", "-keyalg", "RSA",
                    "-keysize", "2048", "-validity", "10000", "-dname", "CN=Android Debug")
            signer = [java, "-jar", tools / "lib/apksigner.jar"]
            result = BUILD / "Frickbears3DS-debug.apk"
            run(*signer, "sign", "--ks", key, "--ks-pass", "pass:android",
                "--key-pass", "pass:android", "--out", result, aligned)
            run(*signer, "verify", result)
        print(result)


if __name__ == "__main__":
    main()
