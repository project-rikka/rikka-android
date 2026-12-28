#!/usr/bin/env python3
"""Takes the parts of Android that programs run on out of a build of Android's own continuous integration."""

import argparse
import hashlib
import json
import os
import shutil
import subprocess
import tomllib
import urllib.request
import zipfile
from fnmatch import fnmatchcase
from pathlib import Path

HERE = Path(__file__).resolve().parent.parent
BUILDS = "https://ci.android.com/builds/submitted/{build}/{target}/latest/raw/{file}"
PARTITIONS = ("system", "system_ext", "product")
CHUNK = 1 << 20


def run(*command, **options):
    subprocess.run([str(part) for part in command], check=True, **options)


def download(pin, to):
    product = pin["target"].rpartition("-")[0]
    address = BUILDS.format(file=f"{product}-img-{pin['build']}.zip", **pin)
    digest = hashlib.sha256()
    with urllib.request.urlopen(address, timeout=60) as answer, to.open("wb") as file:
        while chunk := answer.read(CHUNK):
            digest.update(chunk)
            file.write(chunk)
    if digest.hexdigest() != pin["sha256"]:
        raise SystemExit(f"{address} has sha256 {digest.hexdigest()}")


def unpack_image(image, folder):
    """Writes the files of an ext4 or EROFS image into a folder."""
    with image.open("rb") as file:
        file.seek(1024)
        head = file.read(64)
    if head[:4] == b"\xe2\xe1\xf5\xe0":
        run("fsck.erofs", f"--extract={folder}", image, stdout=subprocess.DEVNULL)
    elif head[56:58] == b"\x53\xef":
        folder.mkdir(parents=True)
        run("debugfs", "-R", f'rdump / "{folder}"', image, stderr=subprocess.DEVNULL)
    else:
        raise SystemExit(f"{image} has an unknown file system")


def unpack_partitions(archive, work):
    with zipfile.ZipFile(archive) as images:
        images.extract("super.img", work)
    run("simg2img", work / "super.img", work / "super.raw")
    (work / "super.img").unlink()
    parts = work / "parts"
    parts.mkdir()
    for name in PARTITIONS:
        run("lpunpack", "-p", f"{name}_a", work / "super.raw", parts)
        unpack_image(parts / f"{name}_a.img", work / name)
    (work / "super.raw").unlink()
    shutil.rmtree(parts)


def apex_name(package):
    """The name in a manifest, a protocol buffer whose first field it is."""
    with package.open("apex_manifest.pb") as manifest:
        data = manifest.read()
    if data[0] != 0x0A or data[1] >= 0x80:
        raise SystemExit("package has an unknown manifest")
    return data[2 : 2 + data[1]].decode()


def unpack_packages(work):
    folders = (work / "system/system/apex", work / "system_ext/apex", work / "product/apex")
    for file in sorted(file for folder in folders if folder.is_dir() for file in folder.iterdir()):
        if file.suffix == ".capex":
            with zipfile.ZipFile(file) as outer:
                file = Path(outer.extract("original_apex", work))
        elif file.suffix != ".apex":
            continue
        with zipfile.ZipFile(file) as package:
            image = Path(package.extract("apex_payload.img", work))
            unpack_image(image, work / "apex" / apex_name(package))
        image.unlink()


def matches(name, patterns, found):
    hits = [pattern for pattern in patterns if fnmatchcase(name, pattern)]
    found.update(hits)
    return bool(hits)


def select(source, to, keep, drop, found):
    for folder, folders, files in os.walk(source):
        links = [name for name in folders if (Path(folder) / name).is_symlink()]
        for name in files + links:
            path = Path(folder) / name
            relative = path.relative_to(source)
            if not matches(str(relative), keep, found) or matches(str(relative), drop, found):
                continue
            target = to / relative
            target.parent.mkdir(parents=True, exist_ok=True)
            if path.is_symlink():
                target.symlink_to(path.readlink())
            else:
                shutil.copyfile(path, target)
                target.chmod(0o755 if path.stat().st_mode & 0o100 else 0o644)


def check(name, patterns, found):
    unused = [pattern for pattern in patterns if pattern not in found]
    if unused:
        raise SystemExit(f"nothing in {name} matches {', '.join(unused)}")


def select_all(work, tree):
    contents = tomllib.loads((HERE / "contents.toml").read_text())
    for name in PARTITIONS:
        source = work / name / "system" if name == "system" else work / name
        rules, found = contents[name], set()
        select(source, tree / name, rules["keep"], rules["drop"], found)
        check(name, rules["keep"] + rules["drop"], found)
    rules, found = contents["apex"], set()
    for package in sorted((work / "apex").iterdir()):
        if matches(package.name, rules["left_out"], found):
            continue
        keep = ["*"] if matches(package.name, rules["whole"], found) else rules["keep"]
        select(package, tree / "apex" / package.name, keep, rules["drop"], found)
    check("apex", rules["left_out"] + rules["whole"], found)


def report(tree):
    sizes = {}
    for path in tree.rglob("*"):
        if path.is_file() and not path.is_symlink():
            part = "/".join(path.relative_to(tree).parts[:2])
            sizes[part] = sizes.get(part, 0) + path.stat().st_size
    for part, size in sorted(sizes.items(), key=lambda item: -item[1]):
        print(f"{size / 1e6:8.1f} MB  {part}")
    print(f"{sum(sizes.values()) / 1e6:8.1f} MB  in all")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("work", type=Path, help="an empty folder with 10 GB of room")
    parser.add_argument("archive", type=Path, help="where to write rikka-android.tar.zst")
    options = parser.parse_args()
    work, tree = options.work.resolve(), options.work.resolve() / "tree"
    work.mkdir(parents=True, exist_ok=True)
    pin = json.loads((HERE / "upstream.json").read_text())
    download(pin, work / "images.zip")
    unpack_partitions(work / "images.zip", work)
    unpack_packages(work)
    select_all(work, tree)
    shutil.copyfile(HERE / "upstream.json", tree / "upstream.json")
    report(tree)
    run(
        "tar", "--create", "--zstd", "--file", options.archive, "--directory", tree, "--sort=name",
        "--owner=0", "--group=0", "--numeric-owner", "--mtime=@0", ".",
        env={**os.environ, "ZSTD_CLEVEL": "19", "ZSTD_NBTHREADS": "0"},
    )


if __name__ == "__main__":
    main()
