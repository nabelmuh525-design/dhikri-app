#!/usr/bin/env python3
"""
Automated integrity & completeness verifier for dhikri_database.db.
Run before building Debug/Release APKs.
Pass --require-tafsir to strictly verify required tafsirs (arabic_moyassar & arabic_seraj):
  - exact 1-to-1 match with all 6,236 (surah_id, ayah_number) pairs in ayahs
  - all 114 surahs present
  - zero duplicates
  - zero missing ayahs masked by duplicates
  - nonempty commentary and exact source match for the sparse Seraj glossary
"""

import argparse
import hashlib
import json
import sqlite3
import sys
from pathlib import Path

DB_PATH = Path("app/src/main/assets/databases/dhikri_database.db")
REQUIRED_TAFSIR_KEYS = ["arabic_moyassar", "arabic_seraj"]
MIN_TAFSIR_ROWS = 6236


def verify_tafsir_book(cur: sqlite3.Cursor, key: str) -> list[str]:
    errs = []
    total = cur.execute("SELECT COUNT(*) FROM tafsir_entries WHERE book_key = ?", (key,)).fetchone()[0]
    distinct_surahs = cur.execute(
        "SELECT COUNT(DISTINCT surah_id) FROM tafsir_entries WHERE book_key = ?", (key,)
    ).fetchone()[0]
    dups = cur.execute(
        """
        SELECT COUNT(*) FROM (
            SELECT surah_id, ayah_number FROM tafsir_entries
            WHERE book_key = ?
            GROUP BY surah_id, ayah_number
            HAVING COUNT(*) > 1
        )
        """,
        (key,),
    ).fetchone()[0]
    empties = cur.execute(
        """
        SELECT COUNT(*) FROM tafsir_entries
        WHERE book_key = ? AND (text_content IS NULL OR trim(text_content) = '')
        """,
        (key,),
    ).fetchone()[0]
    missing = cur.execute(
        """
        SELECT COUNT(*) FROM ayahs a
        LEFT JOIN tafsir_entries t
          ON t.book_key = ? AND t.surah_id = a.surah_id AND t.ayah_number = a.ayah_number
        WHERE t.surah_id IS NULL
        """,
        (key,),
    ).fetchone()[0]
    extras = cur.execute(
        """
        SELECT COUNT(*) FROM tafsir_entries t
        LEFT JOIN ayahs a
          ON a.surah_id = t.surah_id AND a.ayah_number = t.ayah_number
        WHERE t.book_key = ? AND a.id IS NULL
        """,
        (key,),
    ).fetchone()[0]

    print(
        f"[INFO] tafsir[{key}]: total={total}, surahs={distinct_surahs}, "
        f"dups={dups}, empties={empties}, missing_vs_ayahs={missing}, extras={extras}"
    )

    if total != MIN_TAFSIR_ROWS:
        errs.append(f"tafsir[{key}]: expected {MIN_TAFSIR_ROWS} rows, got {total}")
    if distinct_surahs != 114:
        errs.append(f"tafsir[{key}]: expected 114 distinct surahs, got {distinct_surahs}")
    if dups:
        errs.append(f"tafsir[{key}]: found {dups} duplicate (surah_id, ayah_number) entries")
    if key == "arabic_seraj":
        # The original glossary has no note for 2,582 verses. Check every
        # verse, note and footnote against QuranEnc downloads/sqlite/arabic_seraj.zip.
        # Revalidate the source manually before accepting any new edition.
        rows = [tuple(row) for row in cur.execute(
            "SELECT surah_id, ayah_number, text_content, footnotes FROM tafsir_entries "
            "WHERE book_key = ? ORDER BY surah_id, ayah_number", (key,)
        )]
        payload = json.dumps(rows, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
        if hashlib.sha256(payload).hexdigest() != "975d01117fc0791e262f86b733ee48fc732c4446453dffe27749286af70d9565":
            errs.append("Seraj glossary differs from the verified QuranEnc source")
    elif empties:
        errs.append(f"tafsir[{key}]: found {empties} empty/NULL text_content rows")
    if missing:
        errs.append(f"tafsir[{key}]: missing {missing} ayahs compared to ayahs table")
    if extras:
        errs.append(f"tafsir[{key}]: found {extras} entries that do not match any ayah")
    return errs


def main() -> int:
    parser = argparse.ArgumentParser(description="Verify DHIKRI SQLite database")
    parser.add_argument(
        "--require-tafsir",
        action="store_true",
        help="Fail if required tafsir books are missing, duplicated, empty, or mismatched against ayahs",
    )
    args = parser.parse_args()

    if not DB_PATH.exists():
        print(f"[FAIL] Database not found: {DB_PATH}")
        return 1

    conn = sqlite3.connect(str(DB_PATH))
    cur = conn.cursor()
    errors = []
    warnings = []

    integrity = cur.execute("PRAGMA integrity_check").fetchall()
    if integrity != [("ok",)]:
        errors.append(f"SQLite integrity_check failed: {integrity}")

    fk = cur.execute("PRAGMA foreign_key_check").fetchall()
    if fk:
        errors.append(f"Foreign key violations: {fk}")

    checks = [
        ("surahs", 114),
        ("ayahs", 6236),
        ("juz_metadata", 30),
        ("hizb_quarters", 240),
        ("adhkar_categories", 134),
        ("adhkar_items", 285),
    ]
    for table, expected in checks:
        actual = cur.execute(f"SELECT COUNT(*) FROM {table}").fetchone()[0]
        if actual != expected:
            errors.append(f"{table}: expected {expected} rows, got {actual}")

    distinct_pages = cur.execute("SELECT COUNT(DISTINCT page_number) FROM ayahs").fetchone()[0]
    if distinct_pages != 604:
        errors.append(f"ayahs distinct pages: expected 604, got {distinct_pages}")

    sajdahs = cur.execute("SELECT COUNT(*) FROM ayahs WHERE is_sajdah = 1").fetchone()[0]
    if sajdahs != 15:
        errors.append(f"ayahs sajdah count: expected 15, got {sajdahs}")

    empty_ayahs = cur.execute(
        "SELECT COUNT(*) FROM ayahs WHERE text_hafs_v20 IS NULL OR trim(text_hafs_v20) = ''"
    ).fetchone()[0]
    if empty_ayahs:
        errors.append(f"Found {empty_ayahs} empty ayahs")

    dup_ayahs = cur.execute(
        "SELECT COUNT(*) FROM (SELECT surah_id, ayah_number FROM ayahs GROUP BY surah_id, ayah_number HAVING COUNT(*) > 1)"
    ).fetchone()[0]
    if dup_ayahs:
        errors.append(f"Found {dup_ayahs} duplicate (surah_id, ayah_number) rows")

    orphan_adhkar = cur.execute(
        "SELECT COUNT(*) FROM adhkar_items WHERE category_id NOT IN (SELECT id FROM adhkar_categories)"
    ).fetchone()[0]
    if orphan_adhkar:
        errors.append(f"Found {orphan_adhkar} orphan adhkar_items")

    tafsir_total = cur.execute("SELECT COUNT(*) FROM tafsir_entries").fetchone()[0]
    tafsir_books = cur.execute("SELECT book_key, entry_count, is_downloaded FROM tafsir_books").fetchall()
    print(f"[INFO] tafsir_entries={tafsir_total}, books={tafsir_books}")

    for key in REQUIRED_TAFSIR_KEYS:
        book_errs = verify_tafsir_book(cur, key)
        if book_errs:
            if args.require_tafsir:
                errors.extend(book_errs)
            else:
                warnings.extend(book_errs)

    conn.close()

    for w in warnings:
        print(f"[WARN] {w}")
    if errors:
        for e in errors:
            print(f"[FAIL] {e}")
        return 1

    print("[PASS] DHIKRI database verification succeeded.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
