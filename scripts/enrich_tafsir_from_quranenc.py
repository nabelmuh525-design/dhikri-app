#!/usr/bin/env python3
"""
Downloads official Arabic Tafsir & Word Meanings directly from QuranEnc.com API
(arabic_moyassar, arabic_seraj, and arabic_mokhtasar) without altering a single character.

Safety guarantees:
- Creates a backup copy (dhikri_database.db.bak) before modifying the database.
- Validates HTTPS scheme and allowed QuranEnc hostnames.
- Enforces zip size limits and safe SQL identifier checks.
- Verifies post-import row counts and SQLite PRAGMA integrity_check.
- Automatically restores the original backup on failure when --strict is passed.
"""

import argparse
import hashlib
import io
import json
import re
import shutil
import sqlite3
import sys
import tempfile
import time
import urllib.parse
import urllib.request
import zipfile
from pathlib import Path

DB_PATH = Path("app/src/main/assets/databases/dhikri_database.db")
API_LIST_URL = "https://quranenc.com/api/v1/translations/list/ar/?localization=ar"
ALLOWED_HOSTS = {"quranenc.com", "www.quranenc.com", "d.quranenc.com"}
TARGET_KEYS = ["arabic_moyassar", "arabic_seraj", "arabic_mokhtasar"]
REQUIRED_KEYS = ["arabic_moyassar", "arabic_seraj"]
MIN_REQUIRED_ENTRIES = 6236
MAX_UNCOMPRESSED_BYTES = 50 * 1024 * 1024  # 50 MB zip-bomb safety cap
SQL_IDENT_RE = re.compile(r"^[A-Za-z_][A-Za-z0-9_]*$")



def backup_sqlite_safe(src_path: Path, dst_path: Path):
    """Creates a WAL/SHM-safe consistent SQLite backup using SQLite Online Backup API."""
    src_conn = sqlite3.connect(str(src_path))
    try:
        try:
            src_conn.execute("PRAGMA wal_checkpoint(TRUNCATE);")
        except sqlite3.OperationalError:
            pass
        dst_conn = sqlite3.connect(str(dst_path))
        try:
            src_conn.backup(dst_conn)
        finally:
            dst_conn.close()
    finally:
        src_conn.close()


def restore_sqlite_safe(backup_path: Path, target_path: Path):
    """Restores backup cleanly and removes stale WAL/SHM sidecar files."""
    for suffix in ("-wal", "-shm"):
        sidecar = Path(str(target_path) + suffix)
        if sidecar.exists():
            sidecar.unlink()
    shutil.copy2(backup_path, target_path)


def validate_url(url: str):
    parsed = urllib.parse.urlparse(url)
    if parsed.scheme != "https" or parsed.hostname not in ALLOWED_HOSTS:
        raise ValueError(f"Blocked untrusted download URL: {url}")


def validate_sql_ident(ident: str) -> str:
    if not SQL_IDENT_RE.match(ident):
        raise ValueError(f"Blocked unsafe SQL identifier: {ident}")
    return ident


def fetch_json(url: str, retries: int = 3) -> dict:
    validate_url(url)
    last_err = None
    for attempt in range(retries):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "DHIKRI-Android-Builder/4.4.3"})
            with urllib.request.urlopen(req, timeout=45) as resp:
                return json.loads(resp.read().decode("utf-8"))
        except Exception as exc:
            last_err = exc
            print(f"[WARN] Attempt {attempt + 1}/{retries} failed for {url}: {exc}")
            if attempt + 1 < retries:
                time.sleep(3 * (attempt + 1))
    raise last_err


def download_bytes(url: str, retries: int = 2) -> bytes:
    validate_url(url)
    last_err = None
    for attempt in range(retries):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "DHIKRI-Android-Builder/4.4.3"})
            with urllib.request.urlopen(req, timeout=60) as resp:
                data = resp.read(MAX_UNCOMPRESSED_BYTES + 1)
                if len(data) > MAX_UNCOMPRESSED_BYTES:
                    raise ValueError("Downloaded payload exceeded size limit")
                return data
        except Exception as exc:
            last_err = exc
            print(f"[WARN] Download attempt {attempt + 1}/{retries} failed for {url}: {exc}")
            if attempt + 1 < retries:
                time.sleep(3)
    raise last_err


def import_from_sqlite_zip(conn: sqlite3.Connection, book_key: str, zip_bytes: bytes, version: str) -> int:
    sha = hashlib.sha256(zip_bytes).hexdigest()
    with zipfile.ZipFile(io.BytesIO(zip_bytes)) as zf:
        sqlite_infos = [i for i in zf.infolist() if i.filename.endswith((".sqlite", ".db"))]
        if not sqlite_infos:
            raise RuntimeError(f"No SQLite file found inside zip for {book_key}")
        target_info = sqlite_infos[0]
        if target_info.file_size > MAX_UNCOMPRESSED_BYTES:
            raise ValueError(f"SQLite entry too large: {target_info.file_size} bytes")
        with tempfile.NamedTemporaryFile(suffix=".sqlite") as tmp:
            tmp.write(zf.read(target_info))
            tmp.flush()
            src = sqlite3.connect(tmp.name)
            try:
                tables = [r[0] for r in src.execute("SELECT name FROM sqlite_master WHERE type='table'").fetchall()]
                target_table = validate_sql_ident(next((t for t in tables if t != "android_metadata"), tables[0]))
                cols = [r[1] for r in src.execute(f'PRAGMA table_info("{target_table}")').fetchall()]
                text_col = validate_sql_ident("translation" if "translation" in cols else ("text" if "text" in cols else cols[-1]))
                foot_col = validate_sql_ident("footnotes") if "footnotes" in cols else None
                sura_col = validate_sql_ident("sura" if "sura" in cols else "sura_id")
                aya_col = validate_sql_ident("aya" if "aya" in cols else "aya_id")

                select_sql = (
                    f'SELECT "{sura_col}", "{aya_col}", "{text_col}"'
                    + (f', "{foot_col}"' if foot_col else ", NULL")
                    + f' FROM "{target_table}"'
                )
                rows = src.execute(select_sql).fetchall()
            finally:
                src.close()

    if len(rows) < MIN_REQUIRED_ENTRIES:
        raise ValueError(f"{book_key} zip contained only {len(rows)} rows (expected >= {MIN_REQUIRED_ENTRIES})")

    cur = conn.cursor()
    cur.execute("DELETE FROM tafsir_entries WHERE book_key = ?", (book_key,))
    cur.executemany(
        "INSERT INTO tafsir_entries (book_key, surah_id, ayah_number, text_content, footnotes) VALUES (?,?,?,?,?)",
        [(book_key, int(s), int(a), str(t), (str(f) if f else None)) for s, a, t, f in rows],
    )
    actual_count = cur.execute("SELECT COUNT(*) FROM tafsir_entries WHERE book_key = ?", (book_key,)).fetchone()[0]
    cur.execute(
        "UPDATE tafsir_books SET is_downloaded = 1, entry_count = ?, version = ?, size_bytes = ? WHERE book_key = ?",
        (actual_count, version, len(zip_bytes), book_key),
    )
    cur.execute(
        "UPDATE download_packages SET status = 'INSTALLED', progress_percent = 100, is_core = 1, version = ?, size_bytes = ?, sha256_checksum = ? WHERE package_key = ?",
        (version, len(zip_bytes), sha, book_key),
    )
    conn.commit()
    print(f"[OK] Imported {book_key}: {actual_count} entries (v{version}, SHA-256={sha[:16]}...)")
    return actual_count


def import_via_sura_api(conn: sqlite3.Connection, book_key: str, version: str) -> int:
    digest = hashlib.sha256()
    all_rows = []
    for sura in range(1, 115):
        url = f"https://quranenc.com/api/v1/translation/sura/{book_key}/{sura}"
        raw = download_bytes(url)
        digest.update(raw)
        data = json.loads(raw.decode("utf-8"))
        for item in data.get("result", []):
            all_rows.append(
                (
                    book_key,
                    int(item["sura"]),
                    int(item["aya"]),
                    item["translation"],
                    item.get("footnotes") or None,
                )
            )

    if len(all_rows) < MIN_REQUIRED_ENTRIES:
        raise ValueError(f"{book_key} API returned only {len(all_rows)} rows (expected >= {MIN_REQUIRED_ENTRIES})")

    sha = digest.hexdigest()
    cur = conn.cursor()
    cur.execute("DELETE FROM tafsir_entries WHERE book_key = ?", (book_key,))
    cur.executemany(
        "INSERT INTO tafsir_entries (book_key, surah_id, ayah_number, text_content, footnotes) VALUES (?,?,?,?,?)",
        all_rows,
    )
    actual_count = cur.execute("SELECT COUNT(*) FROM tafsir_entries WHERE book_key = ?", (book_key,)).fetchone()[0]
    cur.execute(
        "UPDATE tafsir_books SET is_downloaded = 1, entry_count = ?, version = ? WHERE book_key = ?",
        (actual_count, version, book_key),
    )
    cur.execute(
        "UPDATE download_packages SET status = 'INSTALLED', progress_percent = 100, is_core = 1, version = ?, sha256_checksum = ? WHERE package_key = ?",
        (version, sha, book_key),
    )
    conn.commit()
    print(f"[OK] Imported {book_key} via API: {actual_count} entries (v{version}, SHA-256={sha[:16]}...)")
    return actual_count


def main() -> int:
    parser = argparse.ArgumentParser(description="Enrich dhikri_database.db with QuranEnc Arabic tafsirs")
    parser.add_argument(
        "--strict",
        action="store_true",
        help="Fail with non-zero exit code if required tafsirs cannot be downloaded or verified",
    )
    args = parser.parse_args()

    if not DB_PATH.exists():
        print(f"[FAIL] Database not found at {DB_PATH}")
        return 1

    backup_path = DB_PATH.with_suffix(".db.bak")
    backup_sqlite_safe(DB_PATH, backup_path)
    print(f"[INFO] Created backup: {backup_path}")

    try:
        catalog = fetch_json(API_LIST_URL).get("translations", [])
    except Exception as exc:
        print(f"[ERROR] QuranEnc API unreachable ({exc}).")
        if args.strict:
            print("[FAIL] --strict mode enabled; restoring backup and aborting build.")
            restore_sqlite_safe(backup_path, DB_PATH)
            return 1
        print("[WARN] Continuing with original bundled database.")
        return 0

    by_key = {item["key"]: item for item in catalog}
    imported_counts = {}
    conn = sqlite3.connect(str(DB_PATH))
    try:
        for key in TARGET_KEYS:
            meta = by_key.get(key)
            if not meta:
                print(f"[WARN] {key} not found in QuranEnc Arabic catalog.")
                continue
            version = str(meta.get("version", "1.0"))
            db_url = meta.get("database_url")
            if db_url:
                try:
                    raw_zip = download_bytes(db_url)
                    imported_counts[key] = import_from_sqlite_zip(conn, key, raw_zip, version)
                    continue
                except Exception as exc:
                    print(f"[WARN] SQLite zip import failed for {key} ({exc}); falling back to sura API...")
            try:
                imported_counts[key] = import_via_sura_api(conn, key, version)
            except Exception as exc:
                print(f"[ERROR] Sura API failed for {key} ({exc}).")

        integrity = conn.execute("PRAGMA integrity_check").fetchall()
        if integrity != [("ok",)]:
            raise RuntimeError(f"Post-import PRAGMA integrity_check failed: {integrity}")
        conn.execute("VACUUM;")
    except Exception as exc:
        conn.close()
        restore_sqlite_safe(backup_path, DB_PATH)
        print(f"[FAIL] Tafsir enrichment failed ({exc}); restored backup.")
        return 1
    finally:
        try:
            conn.close()
        except Exception:
            pass

    missing_required = [k for k in REQUIRED_KEYS if imported_counts.get(k, 0) < MIN_REQUIRED_ENTRIES]
    if missing_required:
        msg = f"Missing or incomplete required tafsirs: {missing_required} (counts={imported_counts})"
        if args.strict:
            restore_sqlite_safe(backup_path, DB_PATH)
            print(f"[FAIL] {msg}. Restored original backup.")
            return 1
        print(f"[WARN] {msg}")

    print(f"[DONE] QuranEnc offline tafsir enrichment finished. Imported counts: {imported_counts}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
