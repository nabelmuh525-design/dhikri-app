#!/usr/bin/env python3
"""
Automated integrity & completeness verifier for dhikri_database.db.
Run before building Debug/Release APKs.
Pass --require-tafsir to strictly verify required tafsirs (arabic_moyassar, arabic_seraj, arabic_mokhtasar):
  - exact 1-to-1 match with all 6,236 (surah_id, ayah_number) pairs in ayahs
  - all 114 surahs present
  - zero duplicates
  - zero missing ayahs masked by duplicates
  - nonempty commentary and exact source match for the sparse Seraj glossary
"""

import argparse
import hashlib
import json
import re
import sqlite3
import sys
from pathlib import Path

DB_PATH = Path("app/src/main/assets/databases/dhikri_database.db")
REQUIRED_TAFSIR_KEYS = ["arabic_moyassar", "arabic_seraj", "arabic_mokhtasar"]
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
    if key in REQUIRED_TAFSIR_KEYS:
        # The original glossary has no note for 2,582 verses. Check every
        # verse, note and footnote against QuranEnc downloads/sqlite/arabic_seraj.zip.
        # Revalidate the source manually before accepting any new edition.
        rows = [tuple(row) for row in cur.execute(
            "SELECT surah_id, ayah_number, text_content, footnotes FROM tafsir_entries "
            "WHERE book_key = ? ORDER BY surah_id, ayah_number", (key,)
        )]
        payload = json.dumps(rows, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
        expected = {
            "arabic_mokhtasar": "ae3dff804c4da6c9c2af20b6a0e107ae956cb30e3332de82b92dd2abd830a641",
            "arabic_moyassar": "2f53750f01ca1c23c052fabb5fb3ae2b4537fed4f9539349450875cd697edb8d",
            "arabic_seraj": "975d01117fc0791e262f86b733ee48fc732c4446453dffe27749286af70d9565",
        }
        if hashlib.sha256(payload).hexdigest() != expected[key]:
            errs.append(f"{key} differs from the audited QuranEnc edition")
    if key != "arabic_seraj" and empties:
        errs.append(f"tafsir[{key}]: found {empties} empty/NULL text_content rows")
    if missing:
        errs.append(f"tafsir[{key}]: missing {missing} ayahs compared to ayahs table")
    if extras:
        errs.append(f"tafsir[{key}]: found {extras} entries that do not match any ayah")
    return errs


def verify_quotations(cur: sqlite3.Cursor) -> list[str]:
    errors = []
    verses = {(s, v): t for s, v, t in cur.execute(
        "SELECT surah_id, ayah_number, text_hafs_v20 FROM ayahs"
    )}
    names = {name: i for i, name in cur.execute("SELECT id, name_arabic FROM surahs")}
    # Normalize only the title in the reference. Never normalize the verse.
    if "ابراهيم" in names:
        names["إبراهيم"] = names["ابراهيم"]
    rows = cur.execute("SELECT id, category_id, text_arabic, repeat_count FROM adhkar_items ORDER BY id").fetchall()
    digest = hashlib.sha256(json.dumps(rows, ensure_ascii=False, separators=(",", ":")).encode()).hexdigest()
    if digest != "bbd70e11ac91d8a2834af212f759ed7e1428a8122a072e0506f4008a9856fe9e":
        errors.append("Adhkar order, source text, or raw repetition counts changed. Re-audit before updating.")
    for number, text, ref in cur.execute(
        "SELECT id, text_arabic, source_reference FROM adhkar_items WHERE category_id IN (201,202)"
    ):
        m = re.search(r"سورة (.+?)(?: — الآية |: )(\d+)$", ref)
        if not m or verses.get((names.get(m[1]), int(m[2]))) != text.removeprefix("﴿").removesuffix("﴾"):
            errors.append(f"Prayer {number} mismatches its verse reference")
    checked = 0
    for number, text in cur.execute("SELECT id, quranic_verses FROM stories"):
        refs = re.findall(r"﴿([^﴾]+)﴾\s*\[(\d+):(\d+)\]", text)
        if not refs or len(refs) != text.count("﴿"):
            errors.append(f"Missing verse reference in story {number}")
        for verse, surah, ayah in refs:
            checked += 1
            if verses.get((int(surah), int(ayah))) != verse:
                errors.append(f"Story {number} mismatches {surah}:{ayah}")
    if checked != 16:
        errors.append("Unexpected number of story citations")
    tools = Path("app/src/main/java/com/dhikri/islamic/data/local/IslamicToolsData.kt").read_text("utf-8")
    for surah, start, end in [(1,1,7),(2,255,255),(112,1,4),(113,1,5),(114,1,6)]:
        expected = " ۝ ".join(verses.get((surah, i), "") for i in range(start, end+1))
        if not expected or "﴿" + expected + "﴾" not in tools:
            errors.append(f"Ruqyah quotation differs from Hafs, surah {surah}")
    screens = Path("app/src/main/java/com/dhikri/islamic/ui/screens")
    excerpt = verses.get((13,28), "").split("ۗ ")[-1]
    if not excerpt or excerpt not in (screens / "HomeScreen.kt").read_text("utf-8"):
        errors.append("Home quotation differs from 13:28")
    if verses.get((1,1), "") not in (screens / "MushafReaderScreen.kt").read_text("utf-8"):
        errors.append("Basmala differs from 1:1")
    # Confirm the chapter, start and end of each displayed Quran passage.
    # This checks the references, not the interpretation in the summaries.
    catalog = (screens / "ProphetTales.kt").read_text("utf-8")
    tales = re.findall(r'Tale\("([^"]+)","([^"]+)",(\d+),(\d+)\.\.(\d+),', catalog)
    if len(tales) < 36 or len(tales) != catalog.count('Tale("'):
        errors.append("Incomplete or unreadable Quran story catalog")
    seen = set()
    for title, name, chapter, first, last in tales:
        sid, a, b = int(chapter), int(first), int(last)
        key = (sid, a, b)
        if key in seen or names.get(name) != sid or not 1 <= a <= b <= 286 or any(
            not verses.get((sid, n)) for n in range(a, b+1)
        ):
            errors.append(f"Invalid or duplicate Quran passage for {title}: {key}")
        seen.add(key)
    study = (screens / "Study.kt").read_text("utf-8")
    if verses.get((1,1), "") not in study or "line.textHafsV20" not in study:
        errors.append("Review study text and basmala against Hafs")
    print(f"[INFO] Checked {len(tales)} story references")
    return errors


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
    errors = verify_quotations(cur)
    # Verified against QuranEnc Hafs_20.zip and Tanzil quran-data.xml.
    # Only change after comparing every row with both upstream distributions.
    rows = cur.execute("SELECT id, surah_id, ayah_number, text_hafs_v20, page_number, juz_number, hizb_number, rub_number, is_sajdah FROM ayahs ORDER BY id").fetchall()
    payload = json.dumps([tuple(row) for row in rows], ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    if hashlib.sha256(payload).hexdigest() != "0430019a169ab1b5c0827b5a1cc24b67c7bdca36530a1cb77cdc6e95e8a0fe71":
        errors.append("Hafs text or verse layout differs from the audited edition")
    font = Path("app/src/main/res/font/hafs_20.ttf")
    if not font.exists() or hashlib.sha256(font.read_bytes()).hexdigest() != "27a0727ef2f644da13b5b254befb85a7f3539d095a94caaceea2079cf5d7be5a":
        errors.append("Hafs font missing or different from the audited Hafs_20.ttf")
    if cur.execute("""SELECT s.id FROM surahs s LEFT JOIN ayahs a ON s.id=a.surah_id
        GROUP BY s.id HAVING COUNT(a.id) != s.ayah_count OR MIN(a.page_number) != s.start_page
        OR MIN(a.id) != s.start_ayah_index+1""").fetchall():
        errors.append("Surah index or page boundaries inconsistent with ayahs")
    if cur.execute("SELECT 1 FROM adhkar_items WHERE trim(text_arabic)='' OR repeat_count<1 LIMIT 1").fetchone():
        errors.append("Empty supplication or invalid repetition count")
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
