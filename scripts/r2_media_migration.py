#!/usr/bin/env python3
"""Safe, resumable Cloudflare R2 migration for approved local frontend assets.

Only frontend/src/assets image files are considered. Dry-run is the default.
This tool uses the Python standard library and AWS Signature V4; credentials are
read from private .env or the process environment and are never printed.
"""
from __future__ import annotations

import argparse
import csv
import hashlib
import hmac
import json
import mimetypes
import os
import shutil
import subprocess
import tempfile
import time
import uuid
import xml.etree.ElementTree as ET
from concurrent.futures import ThreadPoolExecutor, as_completed
from datetime import datetime, timezone
from pathlib import Path
from urllib.error import HTTPError, URLError
from urllib.parse import quote, urlencode
from urllib.request import Request, urlopen

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "frontend" / "src" / "assets"
SUPPORTED = {".png", ".jpg", ".jpeg", ".webp", ".svg"}
WARNING_BYTES = 8 * 1024**3
LIMIT_BYTES = 9 * 1024**3


def load_config() -> dict[str, str]:
    values: dict[str, str] = {}
    env_path = ROOT / ".env"
    if env_path.exists():
        for line in env_path.read_text(encoding="utf-8").splitlines():
            stripped = line.strip()
            if not stripped or stripped.startswith("#") or "=" not in stripped:
                continue
            key, value = stripped.removeprefix("export ").split("=", 1)
            key, value = key.strip(), value.strip()
            if len(value) >= 2 and value[0] == value[-1] and value[0] in "\"'":
                value = value[1:-1]
            values[key] = value
    for key, value in os.environ.items():
        if key.startswith("R2_") or key in {"NOVA_APPROVED_R2_BULK_UPLOAD", "NOVA_IMAGE_MAX_BYTES"}:
            values[key] = value
    aliases = {
        "R2_PUBLIC_BUCKET": values.get("R2_BUCKET_NAME", ""),
        "R2_PUBLIC_BASE_URL": values.get("R2_PUBLIC_URL", ""),
    }
    for key, value in aliases.items():
        if not values.get(key):
            values[key] = value
    missing = [key for key in (
        "R2_ACCOUNT_ID", "R2_ACCESS_KEY_ID", "R2_SECRET_ACCESS_KEY",
        "R2_ENDPOINT", "R2_PUBLIC_BUCKET", "R2_PUBLIC_BASE_URL",
    ) if not values.get(key)]
    if missing:
        raise RuntimeError("Missing private R2 settings: " + ", ".join(missing))
    return values


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def content_type(path: Path) -> str:
    known = {".svg": "image/svg+xml", ".webp": "image/webp"}
    return known.get(path.suffix.lower(), mimetypes.guess_type(path.name)[0] or "application/octet-stream")


def object_key(relative: str) -> str:
    path = Path(relative)
    parts = path.parts
    if parts[0] == "products":
        prefix, tail = "products", parts[1:]
    elif parts[0] == "categories" and len(parts) > 1 and parts[1] == "subcategory-sprites":
        prefix, tail = "subcategories", parts[2:]
    elif parts[0] == "categories":
        prefix, tail = "categories", parts[1:]
    elif parts[0] == "brand-logos":
        prefix, tail = "brands", parts[1:]
    elif parts[0] == "beauty-promos":
        prefix, tail = "beauty/banners", parts[1:]
    elif path.name.startswith("beauty-brand-"):
        prefix, tail = "beauty/brands", (path.name,)
    elif parts[0] == "beauty":
        prefix, tail = "beauty", parts[1:]
    elif parts[0] in {"icons", "thumbnails", "collections", "offers", "grocery"}:
        prefix, tail = parts[0], parts[1:]
    else:
        prefix, tail = "miscellaneous", parts
    return "nova/" + prefix + ("/" + "/".join(tail) if tail else "")


def optimize_png(source: Path, temp_dir: Path) -> Path:
    if source.suffix.lower() != ".png" or shutil.which("cwebp") is None:
        return source
    source_id = hashlib.sha256(source.as_posix().encode()).hexdigest()[:20]
    candidate = temp_dir / (source_id + ".webp")
    result = subprocess.run(
        ["cwebp", "-quiet", "-lossless", "-z", "6", str(source), "-o", str(candidate)],
        stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, check=False,
    )
    if result.returncode == 0 and candidate.exists() and candidate.stat().st_size <= int(source.stat().st_size * 0.95):
        return candidate
    candidate.unlink(missing_ok=True)
    return source


def plan_assets(temp_dir: Path, max_image_bytes: int) -> list[dict[str, str]]:
    files = sorted(
        path for path in ASSETS.rglob("*")
        if path.is_file() and not path.is_symlink() and path.suffix.lower() in SUPPORTED
        and not path.name.startswith(".") and path.name != ".DS_Store"
    )
    rows: list[dict[str, str]] = []
    seen: dict[str, str] = {}
    for source in files:
        relative = source.relative_to(ASSETS).as_posix()
        original_hash = sha256_file(source)
        optimized = optimize_png(source, temp_dir)
        if optimized.stat().st_size > max_image_bytes:
            raise RuntimeError(f"Image exceeds the configured {max_image_bytes}-byte R2 limit: {relative}")
        optimized_hash = sha256_file(optimized) if optimized != source else original_hash
        key = seen.get(optimized_hash) or object_key(relative)
        if optimized.suffix.lower() != source.suffix.lower():
            key = str(Path(key).with_suffix(optimized.suffix.lower()))
        seen.setdefault(optimized_hash, key)
        rows.append({
            "local_path": "frontend/src/assets/" + relative,
            "relative_path": relative,
            "original_sha256": original_hash,
            "optimized_sha256": optimized_hash,
            "r2_object_key": key,
            "public_url": "",
            "original_bytes": str(source.stat().st_size),
            "optimized_bytes": str(optimized.stat().st_size),
            "content_type": content_type(optimized),
            "status": "planned" if optimized == source else "planned-webp-lossless",
        })
    return rows


def write_manifest(path: Path, rows: list[dict[str, str]]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    fields = ["local_path", "relative_path", "original_sha256", "optimized_sha256",
              "r2_object_key", "public_url", "original_bytes", "optimized_bytes",
              "content_type", "status"]
    with path.open("w", newline="", encoding="utf-8") as stream:
        writer = csv.DictWriter(stream, fieldnames=fields)
        writer.writeheader()
        writer.writerows(rows)
    os.chmod(path, 0o600)


def public_url(base_url: str, key: str) -> str:
    encoded = "/".join(quote(segment, safe="-_.~") for segment in key.split("/"))
    return base_url.rstrip("/") + "/" + encoded


class R2Client:
    def __init__(self, config: dict[str, str]):
        self.endpoint = config["R2_ENDPOINT"].rstrip("/")
        self.host = self.endpoint.split("//", 1)[1].split("/", 1)[0]
        self.bucket = config["R2_PUBLIC_BUCKET"]
        self.base_url = config["R2_PUBLIC_BASE_URL"].rstrip("/")
        self.access = config["R2_ACCESS_KEY_ID"]
        self.secret = config["R2_SECRET_ACCESS_KEY"]

    def request(self, method: str, key: str | None = None, *, query: dict[str, str] | None = None,
                body: bytes = b"", headers: dict[str, str] | None = None) -> tuple[int, dict[str, str], bytes]:
        query = query or {}
        path = "/" + quote(self.bucket, safe="-_.~")
        if key is not None:
            path += "/" + "/".join(quote(segment, safe="-_.~") for segment in key.split("/"))
        canonical_query = urlencode(sorted(query.items()), quote_via=quote, safe="~")
        url = self.endpoint + path + ("?" + canonical_query if canonical_query else "")
        now = datetime.now(timezone.utc)
        amz_date = now.strftime("%Y%m%dT%H%M%SZ")
        day = now.strftime("%Y%m%d")
        payload_hash = hashlib.sha256(body).hexdigest()
        signed = {"host": self.host, "x-amz-content-sha256": payload_hash, "x-amz-date": amz_date}
        for name, value in (headers or {}).items():
            signed[name.lower()] = " ".join(value.strip().split())
        signed_names = ";".join(sorted(signed))
        canonical_headers = "".join(f"{name}:{signed[name]}\n" for name in sorted(signed))
        canonical_request = "\n".join((method, path, canonical_query, canonical_headers, signed_names, payload_hash))
        scope = f"{day}/auto/s3/aws4_request"
        string_to_sign = "\n".join(("AWS4-HMAC-SHA256", amz_date, scope,
                                      hashlib.sha256(canonical_request.encode()).hexdigest()))
        def hmac_sha(key_bytes: bytes, data: str) -> bytes:
            return hmac.new(key_bytes, data.encode(), hashlib.sha256).digest()
        key_date = hmac_sha(("AWS4" + self.secret).encode(), day)
        key_region = hmac_sha(key_date, "auto")
        key_service = hmac_sha(key_region, "s3")
        signing_key = hmac_sha(key_service, "aws4_request")
        signature = hmac.new(signing_key, string_to_sign.encode(), hashlib.sha256).hexdigest()
        authorization = (f"AWS4-HMAC-SHA256 Credential={self.access}/{scope}, "
                         f"SignedHeaders={signed_names}, Signature={signature}")
        request_headers = {name: value for name, value in (headers or {}).items()}
        request_headers.update({
            "Host": self.host,
            "x-amz-content-sha256": payload_hash,
            "x-amz-date": amz_date,
            "Authorization": authorization,
        })
        request = Request(url, data=body if method in {"PUT", "POST"} else None,
                          headers=request_headers, method=method)
        for attempt in range(4):
            try:
                with urlopen(request, timeout=30) as response:
                    return response.status, dict(response.headers.items()), response.read()
            except HTTPError as error:
                if error.code in {429, 500, 502, 503, 504} and attempt < 3:
                    time.sleep(attempt + 1)
                    continue
                return error.code, dict(error.headers.items()), error.read()
            except (URLError, TimeoutError, OSError):
                if attempt == 3:
                    raise RuntimeError(f"R2 {method} request failed after retries") from None
                time.sleep(attempt + 1)
        raise RuntimeError("R2 request failed")

    def inventory(self) -> tuple[int, int]:
        token = ""
        count = total = 0
        while True:
            query = {"list-type": "2", "max-keys": "1000"}
            if token:
                query["continuation-token"] = token
            status, _, body = self.request("GET", query=query)
            if status != 200:
                raise RuntimeError(f"R2 bucket inventory failed with HTTP {status}")
            root = ET.fromstring(body)
            for item in root.findall(".//{*}Contents"):
                count += 1
                size = item.find("{*}Size")
                total += int(size.text or "0") if size is not None else 0
            truncated = root.find("{*}IsTruncated")
            if truncated is None or truncated.text != "true":
                return count, total
            next_token = root.find("{*}NextContinuationToken")
            if next_token is None or not next_token.text:
                raise RuntimeError("R2 bucket inventory was truncated without a continuation token")
            token = next_token.text

    def head(self, key: str) -> tuple[int, dict[str, str]]:
        status, headers, _ = self.request("HEAD", key)
        return status, {name.lower(): value for name, value in headers.items()}

    def upload(self, key: str, source: Path, sha: str, mime: str) -> None:
        data = source.read_bytes()
        status, _, _ = self.request("PUT", key, body=data, headers={
            "Content-Type": mime,
            "Cache-Control": "public, max-age=31536000, immutable",
            "x-amz-meta-sha256": sha,
        })
        if status not in (200, 201):
            raise RuntimeError(f"R2 upload failed with HTTP {status}")


def test_upload_and_public_access(client: R2Client) -> None:
    source = ASSETS / "categories" / "grocery-kitchen.webp"
    if not source.is_file():
        raise RuntimeError("R2 verification image is missing from the local asset set")
    body = source.read_bytes()
    digest = hashlib.sha256(body).hexdigest()
    key = f"nova/migration-checks/{uuid.uuid4()}.webp"
    public_status = 0
    public_headers: dict[str, str] = {}
    public_body = b""
    attempted = False
    try:
        attempted = True
        client.upload(key, source, digest, content_type(source))
        status, meta = client.head(key)
        if (status != 200 or meta.get("x-amz-meta-sha256") != digest
                or int(meta.get("content-length", "-1")) != len(body)):
            raise RuntimeError("R2 test image metadata, size, or checksum verification failed")
        public_status, public_headers, public_body = remote_url_get(public_url(client.base_url, key))
    finally:
        if attempted:
            status, _, _ = client.request("DELETE", key)
            if status not in (200, 204):
                raise RuntimeError(f"Temporary R2 test object cleanup failed with HTTP {status}")
    if public_status != 200:
        raise RuntimeError(f"R2 public image GET failed with HTTP {public_status}; temporary object was removed")
    if (hashlib.sha256(public_body).hexdigest() != digest
            or public_headers.get("content-type", "").split(";", 1)[0].lower() != "image/webp"):
        raise RuntimeError("R2 public image bytes or Content-Type differed from the local source")


def remote_url_get(url: str) -> tuple[int, dict[str, str], bytes]:
    try:
        # The R2 development endpoint rejects urllib's default Python user agent
        # with 403 even when the same uploaded object loads in a real browser.
        # Mirror the standard browser request used by the storefront verifier.
        with urlopen(Request(url, headers={
            "Accept": "image/avif,image/webp,image/apng,image/svg+xml,image/*,*/*;q=0.8",
            "User-Agent": "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
        }), timeout=30) as response:
            return response.status, {name.lower(): value for name, value in response.headers.items()}, response.read()
    except HTTPError as error:
        return error.code, {name.lower(): value for name, value in error.headers.items()}, b""
    except (URLError, TimeoutError, OSError):
        return 0, {}, b""


def verify_bucket(client: R2Client) -> tuple[int, int]:
    status, _, _ = client.request("HEAD")
    if status != 200:
        raise RuntimeError(f"R2 public bucket check failed with HTTP {status}")
    return client.inventory()


def choose_key(client: R2Client, row: dict[str, str]) -> tuple[str, str]:
    key = row["r2_object_key"]
    status, metadata = client.head(key)
    expected = row["optimized_sha256"]
    if status == 404:
        return key, "upload"
    if status == 200 and metadata.get("x-amz-meta-sha256") == expected:
        return key, "already-present"
    suffix = Path(key).suffix
    candidate = key[:-len(suffix)] + "-" + expected[:12] + suffix if suffix else key + "-" + expected[:12]
    conflict_status, conflict_metadata = client.head(candidate)
    if conflict_status == 404:
        return candidate, "versioned-upload"
    if conflict_status == 200 and conflict_metadata.get("x-amz-meta-sha256") == expected:
        return candidate, "already-present"
    raise RuntimeError("An existing R2 object conflicts with the planned key; no object was overwritten")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    action = parser.add_mutually_exclusive_group()
    action.add_argument("--check", action="store_true", help="check TLS bucket access and usage")
    action.add_argument("--test-upload", action="store_true", help="upload, retrieve, and remove a temporary object")
    action.add_argument("--upload", action="store_true", help="perform the approved, resumable bulk upload")
    parser.add_argument("--manifest", type=Path, help="CSV migration manifest output path")
    args = parser.parse_args()
    try:
        config = load_config()
        max_image_bytes = int(config.get("NOVA_IMAGE_MAX_BYTES", "5242880"))
        if max_image_bytes < 1:
            raise RuntimeError("NOVA_IMAGE_MAX_BYTES must be a positive integer")
        with tempfile.TemporaryDirectory(prefix="nova-r2-optimized-") as temp_name:
            rows = plan_assets(Path(temp_name), max_image_bytes)
            unique = {row["optimized_sha256"] for row in rows}
            original_bytes = sum(int(row["original_bytes"]) for row in rows)
            optimized_bytes = sum(int(row["optimized_bytes"]) for row in rows)
            unique_optimized_bytes = sum(
                int(row["optimized_bytes"]) for digest, row in {
                    row["optimized_sha256"]: row for row in rows
                }.items()
            )
            default_manifest = ROOT / "NOVA-Backups" / "r2-migration-dry-run.csv"
            manifest = args.manifest or default_manifest

            if not (args.check or args.test_upload or args.upload):
                write_manifest(manifest, rows)
                print(f"DRY RUN: {len(rows)} public assets; {len(unique)} unique contents; "
                      f"{original_bytes} source bytes; {optimized_bytes} per-reference optimized bytes; "
                      f"{unique_optimized_bytes} unique planned bytes.")
                print(f"Planned object prefix: s3://{config['R2_PUBLIC_BUCKET']}/nova/(products|brands|banners|categories|subcategories|icons|thumbnails|miscellaneous)/")
                print(f"Manifest: {manifest.relative_to(ROOT) if manifest.is_relative_to(ROOT) else manifest}")
                if len(unique) != len(rows):
                    print(f"Duplicate content references to reuse: {len(rows) - len(unique)}")
                return 0

            client = R2Client(config)
            count, used = verify_bucket(client)
            print(f"R2 TLS/API check: PASS; {count} existing objects; {used} bytes in the configured bucket.")
            if used >= WARNING_BYTES:
                print("WARNING: current bucket usage has crossed the 8 GB application warning threshold.")
            if used + unique_optimized_bytes > LIMIT_BYTES:
                raise RuntimeError("Upload stopped: existing plus planned data would exceed the 9 GB application limit")
            if args.check:
                print(f"Available application upload headroom: {LIMIT_BYTES - used} bytes before the 9 GB limit.")
                return 0

            if args.test_upload:
                test_upload_and_public_access(client)
                print("R2 upload, metadata, public URL, TLS retrieval, and temporary-object cleanup: PASS.")
                return 0

            if config.get("NOVA_APPROVED_R2_BULK_UPLOAD", "false").lower() != "true":
                raise RuntimeError("Bulk upload gate is closed; set NOVA_APPROVED_R2_BULK_UPLOAD=true for this invocation")
            test_upload_and_public_access(client)
            print("R2 public upload/retrieval/cleanup preflight: PASS.")
            if not (ROOT / "NOVA-Backups").is_dir():
                raise RuntimeError("Upload stopped: no local NOVA-Backups directory exists")

            dedup: dict[str, dict[str, str]] = {}
            selected: list[tuple[dict[str, str], Path]] = []
            for row in rows:
                source = ASSETS / row["relative_path"]
                optimized = optimize_png(source, Path(temp_name))
                sha = row["optimized_sha256"]
                if sha in dedup:
                    row["status"] = "pending-duplicate-reference"
                else:
                    dedup[sha] = row
                    selected.append((row, optimized))

            write_manifest(manifest, rows)
            errors: list[str] = []
            canonical_errors: dict[str, str] = {}
            def migrate(item: tuple[dict[str, str], Path]) -> tuple[dict[str, str], str | None]:
                row, optimized = item
                try:
                    key, disposition = choose_key(client, row)
                    row["r2_object_key"] = key
                    row["public_url"] = public_url(client.base_url, key)
                    if disposition != "already-present":
                        client.upload(key, optimized, row["optimized_sha256"], row["content_type"])
                    status, meta = client.head(key)
                    if status != 200 or meta.get("x-amz-meta-sha256") != row["optimized_sha256"]:
                        return row, "object metadata/checksum verification failed"
                    if int(meta.get("content-length", "-1")) != int(row["optimized_bytes"]):
                        return row, "uploaded object size verification failed"
                    public_status, public_headers, public_body = remote_url_get(row["public_url"])
                    if public_status != 200:
                        return row, f"public URL verification returned HTTP {public_status}"
                    if (hashlib.sha256(public_body).hexdigest() != row["optimized_sha256"]
                            or public_headers.get("content-type", "").split(";", 1)[0].lower() != row["content_type"].lower()):
                        return row, "public URL bytes or Content-Type did not match the uploaded asset"
                    row["status"] = "already-present-verified" if disposition == "already-present" else "uploaded-verified"
                    return row, None
                except Exception as error:  # Errors are sanitized; never print SDK/auth headers.
                    return row, type(error).__name__

            with ThreadPoolExecutor(max_workers=4) as pool:
                futures = [pool.submit(migrate, item) for item in selected]
                for future in as_completed(futures):
                    row, error = future.result()
                    if error:
                        row["status"] = "failed: " + error
                        errors.append(row["relative_path"] + ": " + error)
                        canonical_errors[row["optimized_sha256"]] = error
                    write_manifest(manifest, rows)
            for row in rows:
                if row["status"] != "pending-duplicate-reference":
                    continue
                canonical = dedup[row["optimized_sha256"]]
                if canonical["status"] in {"uploaded-verified", "already-present-verified"}:
                    row["r2_object_key"] = canonical["r2_object_key"]
                    row["public_url"] = canonical["public_url"]
                    row["status"] = "duplicate-reference-verified"
                else:
                    reason = canonical_errors.get(row["optimized_sha256"], "canonical asset failed verification")
                    row["status"] = "failed: " + reason
                    errors.append(row["relative_path"] + ": " + reason)
            write_manifest(manifest, rows)
            map_rows = {row["relative_path"]: row["r2_object_key"] for row in rows if row["status"] in {
                "uploaded-verified", "already-present-verified", "duplicate-reference-verified"}}
            map_path = ROOT / "frontend" / "r2-asset-map.json"
            map_temp = map_path.with_suffix(".json.tmp")
            map_temp.write_text(json.dumps(map_rows, indent=2, sort_keys=True) + "\n", encoding="utf-8")
            map_temp.replace(map_path)
            statuses: dict[str, int] = {}
            for row in rows:
                statuses[row["status"]] = statuses.get(row["status"], 0) + 1
            print(f"Migration manifest: {manifest}")
            print(f"Static asset map: {map_path.relative_to(ROOT)}")
            print("Upload statuses: " + ", ".join(f"{key}={value}" for key, value in sorted(statuses.items())))
            if errors:
                print(f"Migration stopped with {len(errors)} failed assets; local sources and database remain untouched.")
                return 1
            print("Every R2 object passed metadata, size, checksum, and public URL verification. Local sources were retained.")
            return 0
    except Exception as error:
        print(f"R2 migration stopped safely: {error}")
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
