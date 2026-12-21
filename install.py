"""Install the independent player and stage an unmodified local Game Jolt release."""
import argparse
import hashlib
from pathlib import Path
import subprocess

HERE = Path(__file__).resolve().parent
FILES = "/sdcard/Android/data/dev.thor.frick3ds/files"
ZIP_SHA = "8b92fff930e3f280e66e6281c4f7308a94093dbd9e62e7200159e92c06024c45"
DATA_SHA = "fe7ec56f1efebc0ba861a6de2fd1ec8d4d6363b534a11245ddd81c1b22d0cba1"

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path)
    parser.add_argument("--adb", default="adb")
    args = parser.parse_args()
    with args.archive.open("rb") as f:
        if hashlib.file_digest(f, "sha256").hexdigest() != ZIP_SHA:
            parser.error("Use the original Four Layers Down 2.2.4 ZIP from Game Jolt.")

    def adb(*cmd):
        return subprocess.check_output([args.adb, *cmd], text=True).strip()

    def shell(line):
        return adb("shell", "cd " + FILES + " && " + line)

    print(adb("install", "--no-incremental", "-r", HERE / "out/Frickbears3DS-debug.apk"))
    adb("shell", "mkdir -p " + FILES)
    if shell("if test -e Game; then echo installed; fi"):
        if not shell("sha256sum Game/data.win").startswith(DATA_SHA):
            raise SystemExit("Unexpected game data. Existing installation left in place.")
        print("Updated the player. Kept the game, settings and saves.")
        return
    stage = shell("mktemp -d ./fb3.XXXXXX")
    if not stage.startswith("./fb3.") or not stage[6:].isalnum():
        raise SystemExit("Could not create staging folder")
    print(adb("push", args.archive, FILES + "/" + stage + "/install.zip"))
    if not shell(f"sha256sum {stage}/install.zip").startswith(ZIP_SHA):
        raise SystemExit("Incomplete transfer")
    shell(f"mkdir {stage}/Game && unzip -q {stage}/install.zip -d {stage}/Game")
    if not shell(f"sha256sum {stage}/Game/data.win").startswith(DATA_SHA):
        raise SystemExit("Unpacked game failed verification")
    adb("push", HERE / "gmrunner.ini", FILES + "/" + stage + "/Game/gmrunner.ini")
    shell(f"test ! -e Game && mv {stage}/Game Game && rm {stage}/install.zip && rmdir {stage}")
    print("Open Frickbear’s 3 DS on the upper panel.")

if __name__ == "__main__":
    main()
