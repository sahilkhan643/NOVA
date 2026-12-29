#!/usr/bin/env python3
"""Create a deterministic SHA-256 manifest for authorised local media files."""
from __future__ import annotations

import argparse
import csv
import hashlib
import mimetypes
from pathlib import Path


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("source", nargs="?", default="frontend/src/assets")
    parser.add_argument("output", nargs="?", default="media_manifest.csv")
    args = parser.parse_args()
    source = Path(args.source).resolve()
    output = Path(args.output).resolve()
    if not source.is_dir():
        parser.error(f"media source directory does not exist: {source}")
    files = sorted(path for path in source.rglob("*") if path.is_file() and not path.is_symlink())
    output.parent.mkdir(parents=True, exist_ok=True)
    with output.open("w", newline="", encoding="utf-8") as handle:
        writer = csv.writer(handle)
        writer.writerow(["relative_path", "bytes", "sha256", "content_type"])
        for path in files:
            digest = hashlib.sha256()
            with path.open("rb") as stream:
                for chunk in iter(lambda: stream.read(1024 * 1024), b""):
                    digest.update(chunk)
            writer.writerow([
                path.relative_to(source).as_posix(),
                path.stat().st_size,
                digest.hexdigest(),
                mimetypes.guess_type(path.name)[0] or "application/octet-stream",
            ])
    print(f"Manifest written: {output}")
    print(f"Files: {len(files)}")
    print(f"Bytes: {sum(p.stat().st_size for p in files)}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
