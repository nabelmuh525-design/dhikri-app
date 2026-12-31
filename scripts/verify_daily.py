"""Check every quoted tajweed example against the bundled Qur'an, without editing it."""
from pathlib import Path
import sqlite3
import re

root = Path(__file__).resolve().parents[1] / 'app/src/main'
lessons = (root / 'java/com/dhikri/islamic/ui/screens/DailyTools.kt').read_text()
db = sqlite3.connect((root / 'assets/databases/dhikri_database.db').as_uri()+'?mode=ro', uri=True)
pairs = re.findall(r'Lesson\("[^"]+", "[^"]*«([^»]+)»[^"]*", (\d+), (\d+)\)', lessons)
if len(pairs) != lessons.count('Lesson("') or len(pairs) < 8:
    raise SystemExit('Every lesson needs a verse and a quoted example')

def clean(s):
    return re.sub(r'[\u0640\u064b-\u065f\u0670\u06d6-\u06ed]', '',s).translate(str.maketrans('أإآٱ','اااا'))

for phrase, surah, verse in pairs:
    text, = db.execute('SELECT text_tanzil_uthmani FROM ayahs WHERE surah_id=? AND ayah_number=?',
                       (surah,verse)).fetchone()
    if clean(phrase) not in clean(text):
        raise SystemExit(f'Mismatch {surah}:{verse} {phrase} {text}')
    print(f'{surah}:{verse} {phrase} OK')
