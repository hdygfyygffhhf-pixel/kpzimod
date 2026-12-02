#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Install the SMAPI-compatible runtime in an unsigned ARM64 APK."""

import argparse
import re
import shutil
from pathlib import Path
from zipfile import ZipFile

MONO_ENTRY = "lib/arm64-v8a/libmonosgen-2.0.so"
SIGNATURE_ENTRY = re.compile(r"META-INF/(?:MANIFEST\.MF|[^/]+\.(?:RSA|DSA|EC|SF))", re.IGNORECASE)


def package(apk, runtime, output):
    with ZipFile(apk) as source, ZipFile(output, "w") as destination:
        if source.namelist().count(MONO_ENTRY) != 1:
            raise ValueError(f"Expected exactly one {MONO_ENTRY} in the APK")
        for entry in source.infolist():
            if SIGNATURE_ENTRY.fullmatch(entry.filename):
                continue
            data = runtime.open("rb") if entry.filename == MONO_ENTRY else source.open(entry)
            with data, destination.open(entry, "w") as target:
                shutil.copyfileobj(data, target)


def verify(apk, runtime):
    with ZipFile(apk) as archive:
        if archive.namelist().count(MONO_ENTRY) != 1 or archive.read(MONO_ENTRY) != runtime.read_bytes():
            raise ValueError("The APK does not contain the SMAPI-compatible Mono runtime")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--verify", action="store_true")
    parser.add_argument("apk", type=Path)
    parser.add_argument("runtime", type=Path)
    parser.add_argument("output", type=Path, nargs="?")
    args = parser.parse_args()
    if args.verify:
        verify(args.apk, args.runtime)
    elif args.output is not None:
        package(args.apk, args.runtime, args.output)
    else:
        parser.error("provide an output APK when packaging")
