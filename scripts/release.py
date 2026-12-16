#!/usr/bin/env python3
"""Validate the release files and extract notes for a GitHub release."""

import argparse
import datetime
import re
from pathlib import Path


VERSION = re.compile(r"(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)")
HEADING = re.compile(r"^## \[([^]]+)\](?: - (\d{4}-\d{2}-\d{2}))?\s*$", re.M)
BASE_URL = "https://github.com/hyperdevs-team/poeditor-android-gradle-plugin/compare/"


def parse_version(value: str) -> tuple[int, int, int]:
    if not VERSION.fullmatch(value):
        raise ValueError(f"Invalid stable version: {value!r}")
    return tuple(map(int, value.split(".")))


def release_data(root: Path, previous: str | None = None) -> tuple[str, str]:
    version = (root / ".version").read_text(encoding="utf-8").strip()
    current_parts = parse_version(version)
    if previous is not None and current_parts <= parse_version(previous):
        raise ValueError(f"Release version {version} must be newer than {previous}")

    changelog = (root / "CHANGELOG.md").read_text(encoding="utf-8")
    visible = re.sub(r"<!--.*?-->", "", changelog, flags=re.S)
    headings = list(HEADING.finditer(visible))
    if len(headings) < 3 or headings[0].group(1) != "Unreleased":
        raise ValueError("Changelog must start with an Unreleased section and a release")
    release = headings[1]
    if release.group(1) != version or release.group(2) is None:
        raise ValueError(f"Latest changelog release must be [{version}] with a date")
    try:
        datetime.date.fromisoformat(release.group(2))
    except ValueError as exc:
        raise ValueError("Latest changelog release has an invalid date") from exc

    notes = visible[release.end():headings[2].start()].strip()
    if not re.search(r"^### (Added|Changed|Deprecated|Removed|Fixed|Security)\s*$", notes, re.M):
        raise ValueError("Release notes need a Keep a Changelog category")
    if not re.search(r"^- (?!No (?:new|changed|deprecated|removed|fixed|security))\S", notes, re.M):
        raise ValueError("Release notes have no actual changes")

    unreleased_link = f"[Unreleased]: {BASE_URL}{version}...HEAD"
    if unreleased_link not in visible:
        raise ValueError("Unreleased comparison link must start at .version")
    if previous is not None:
        release_link = f"[{version}]: {BASE_URL}{previous}...{version}"
        if release_link not in visible:
            raise ValueError("Release comparison link does not match the previous version")
    return version, notes + "\n"


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=("validate", "notes"))
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    parser.add_argument("--previous", help="Version in .version before the release PR")
    parser.add_argument("--output", type=Path, help="Write release notes to this file")
    args = parser.parse_args()
    version, notes = release_data(args.root, args.previous)
    if args.command == "notes":
        if args.output:
            args.output.write_text(notes, encoding="utf-8")
        else:
            print(notes, end="")
    else:
        print(f"Validated {version}")


if __name__ == "__main__":
    main()
