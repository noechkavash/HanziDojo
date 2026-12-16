"""Create input batches for the LLM meaning-writing pass (one JSON file per batch)."""
import json, sqlite3, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
import meanings as M

ROOT = Path(__file__).resolve().parent.parent
out = Path(sys.argv[1]); out.mkdir(parents=True, exist_ok=True)
con = sqlite3.connect(ROOT / 'data/hanzi-dojo-data-v1.sqlite')
chars = [r[0] for r in con.execute('SELECT kanji FROM kanji_data ORDER BY frequency')]
items = []
for c in chars:
    cands = []
    for e in M.entries_for(c):
        for s in e['s'][:6]:
            if M.gloss_ok(s['g'], s.get('t', [])): cands.append(f"{e['pos']}: {s['g'][:110]}")
    ced = [d[:110] for _, _, d in M.CED.get(c, [])[:3]]
    readings = [r[0] for r in con.execute('SELECT reading FROM kanji_reading WHERE kanji=? ORDER BY rowid', (c,))]
    words = [r[0] + ' ' + r[1] for r in con.execute('SELECT kanji,kana FROM letter_vocab_example WHERE letter=? LIMIT 4', (c,))]
    items.append({'c': c, 'readings': readings, 'subtlex_pos': M.SUBPOS.get(c, [])[:3], 'wiktionary': cands[:10], 'cedict': ced, 'words': words})
N = 8; size = -(-len(items) // N)
for i in range(N):
    json.dump(items[i * size:(i + 1) * size], open(out / f'batch{i+1}_in.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=0)
print(len(items), 'chars in', N, 'batches')
