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
from xml.etree import ElementTree

HERE = Path(__file__).resolve().parent.parent
BUILDS = "https://ci.android.com/builds/submitted/{build}/{target}/latest/raw/{file}"
PARTITIONS = ("system", "system_ext", "product")
RELEASES = "https://github.com/project-rikka/rikka-android/releases/download/{release}/{file}"
COMPANION = "system/framework/rikka.jar"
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


def unpack_partitions(archive, work, partitions=PARTITIONS):
    with zipfile.ZipFile(archive) as images:
        images.extract("super.img", work)
    run("simg2img", work / "super.img", work / "super.raw")
    (work / "super.img").unlink()
    parts = work / "parts"
    parts.mkdir()
    for name in partitions:
        run("lpunpack", "-p", f"{name}_a", work / "super.raw", parts)
        unpack_image(parts / f"{name}_a.img", work / name)
    (work / "super.raw").unlink()
    shutil.rmtree(parts)


def varint(data, at):
    value = shift = 0
    while True:
        byte = data[at]
        value |= (byte & 0x7F) << shift
        at, shift = at + 1, shift + 7
        if byte < 0x80:
            return value, at


def read_manifest(file):
    """The name and version of a package, the first two fields of a protocol buffer."""
    data, at, fields = file.read_bytes(), 0, {}
    while at < len(data) and len(fields) < 2:
        key, at = varint(data, at)
        value, at = varint(data, at)
        if key & 7 == 2:
            value, at = data[at : at + value].decode(), at + value
        elif key & 7 != 0:
            break
        fields[key >> 3] = value
    if set(fields) != {1, 2}:
        raise SystemExit(f"{file} is an unknown manifest")
    return fields[1], fields[2]


def unpack_packages(work, wanted="*"):
    """Unpacks packages, and returns the partition each came from by its name."""
    partitions = {}
    for partition in PARTITIONS:
        folder = work / partition / ("system/apex" if partition == "system" else "apex")
        for file in sorted(folder.glob(wanted)) if folder.is_dir() else []:
            if file.suffix == ".capex":
                with zipfile.ZipFile(file) as outer:
                    file = Path(outer.extract("original_apex", work))
            elif file.suffix != ".apex":
                continue
            with zipfile.ZipFile(file) as package:
                image = Path(package.extract("apex_payload.img", work))
                name, _ = read_manifest(Path(package.extract("apex_manifest.pb", work)))
            unpack_image(image, work / "apex" / name)
            image.unlink()
            partitions[name] = partition
    return partitions


def list_packages(tree, partitions):
    """Writes what apexd tells the rest of Android about the packages it has mounted."""
    listed = ElementTree.Element("apex-info-list")
    for folder in sorted((tree / "apex").iterdir()):
        name, version = read_manifest(folder / "apex_manifest.pb")
        path = f"/{partitions[name]}/apex/{name}.apex"
        ElementTree.SubElement(listed, "apex-info", {
            "moduleName": name,
            "modulePath": path,
            "preinstalledModulePath": path,
            "versionCode": str(version),
            "versionName": "",
            "isFactory": "true",
            "isActive": "true",
            "lastUpdateMillis": "0",
            "provideSharedApexLibs": "false",
            "partition": partitions[name].upper(),
        })
    ElementTree.ElementTree(listed).write(tree / "apex/apex-info-list.xml", "utf-8", xml_declaration=True)


def matches(name, patterns, found):
    hits = [pattern for pattern in patterns if fnmatchcase(name, pattern)]
    found.update(hits)
    return bool(hits)


def select(source, to, rules, found):
    keep, drop, linked = rules["keep"], rules["drop"], rules.get("linked", [])
    for folder, folders, files in os.walk(source):
        links = [name for name in folders if (Path(folder) / name).is_symlink()]
        for name in files + links:
            path = Path(folder) / name
            relative = path.relative_to(source)
            is_linked = path.is_symlink() and path.readlink().name in linked
            if not (is_linked or matches(str(relative), keep, found)) or matches(str(relative), drop, found):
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
        select(source, tree / name, rules, found)
        check(name, rules["keep"] + rules["drop"], found)
    rules, found = contents["apex"], set()
    for package in sorted((work / "apex").iterdir()):
        if matches(package.name, rules["left_out"], found):
            continue
        keep = ["*"] if matches(package.name, rules["whole"], found) else rules["keep"]
        select(package, tree / "apex" / package.name, {**rules, "keep": keep}, found)
    check("apex", rules["left_out"] + rules["whole"], found)


def add_foreign(work, tree, pin):
    """Adds the libraries programs for ARM64 are run with, which come from the same build."""
    rules = tomllib.loads((HERE / "contents.toml").read_text())["arm64"]
    work.mkdir()
    download(pin, work / "images.zip")
    unpack_partitions(work / "images.zip", work, ["system"])
    (work / "images.zip").unlink()
    unpack_packages(work, rules["package"] + ".*")
    target = tree / rules["folder"]
    target.mkdir(parents=True)
    places = (work / "system/system/lib64", work / "apex" / rules["package"])
    # Rikka puts what the runtime loads for them over this one.
    (tree / "system/lib64/librikka_bridge.so").touch()
    for name in rules["files"]:
        [file] = [place / name for place in places if (place / name).is_file() and not (place / name).is_symlink()]
        shutil.copyfile(file, target / Path(name).name)


def report(tree):
    sizes = {}
    for path in tree.rglob("*"):
        if path.is_file() and not path.is_symlink():
            part = "/".join(path.relative_to(tree).parts[:2])
            sizes[part] = sizes.get(part, 0) + path.stat().st_size
    for part, size in sorted(sizes.items(), key=lambda item: -item[1]):
        print(f"{size / 1e6:8.1f} MB  {part}")
    print(f"{sum(sizes.values()) / 1e6:8.1f} MB  in all")
    return sum(sizes.values())


def describe(archive, release, unpacked):
    with archive.open("rb") as file:
        digest = hashlib.file_digest(file, "sha256").hexdigest()
    return {
        "release": release,
        "url": RELEASES.format(release=release, file=archive.name),
        "sha256": digest,
        "bytes": archive.stat().st_size,
        "unpacked_bytes": unpacked,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("work", type=Path, help="an empty folder with 10 GB of room")
    parser.add_argument("archive", type=Path, help="where to write rikka-android.tar.zst")
    parser.add_argument("companion", type=Path, help="the jar with Rikka's own programs")
    parser.add_argument("description", type=Path, help="where to write what Rikka has to know of the archive")
    parser.add_argument("release", help="the name of the release")
    options = parser.parse_args()
    work, tree = options.work.resolve(), options.work.resolve() / "tree"
    work.mkdir(parents=True, exist_ok=True)
    pin = json.loads((HERE / "upstream.json").read_text())
    download(pin, work / "images.zip")
    unpack_partitions(work / "images.zip", work)
    partitions = unpack_packages(work)
    select_all(work, tree)
    add_foreign(work / "arm64", tree, {"build": pin["build"], **pin["arm64"]})
    list_packages(tree, partitions)
    shutil.copyfile(HERE / "upstream.json", tree / "upstream.json")
    shutil.copyfile(options.companion, tree / COMPANION)
    unpacked = report(tree)
    run(
        "tar", "--create", "--zstd", "--file", options.archive, "--directory", tree, "--sort=name",
        "--owner=0", "--group=0", "--numeric-owner", "--mtime=@0", ".",
        env={**os.environ, "ZSTD_CLEVEL": "19", "ZSTD_NBTHREADS": "0"},
    )
    description = describe(options.archive, options.release, unpacked)
    options.description.write_text(json.dumps(description, indent=2) + "\n")


if __name__ == "__main__":
    main()
