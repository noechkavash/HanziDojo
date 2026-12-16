"""Merge + validate AI-written example sentences (3 per word) into data/ai_sentences.json.
Usage (venv python with pypinyin): python tools/merge_word_sentences.py <sent-dir>"""
import glob, json, re, sys
from pathlib import Path
from pypinyin import pinyin, Style
sys.path.insert(0, str(Path(__file__).resolve().parent))
from hsk_clean import clean_hanzi
ROOT = Path(__file__).resolve().parent.parent
d = Path(sys.argv[1])
expected, got = [], {}
for i in range(1, 17):
    f_in = d / f's{i}_in.json'
    if not f_in.exists(): continue
    expected += [(x['id'], x['w']) for x in json.load(open(f_in, encoding='utf-8'))]
    files = [d / f's{i}_out.json'] if (d / f's{i}_out.json').exists() else sorted(glob.glob(str(d / f's{i}_out_part*.json')))
    for f in files:
        try: data = json.load(open(f, encoding='utf-8'))
        except Exception as e: print('bad json', Path(f).name, e); continue
        for e in data: got[e['id']] = e
out, nid, dropped, short = [], 300000, 0, 0
for order, (eid, w) in enumerate(expected):
    e = got.get(eid)
    cw = clean_hanzi(w)
    if cw != w:           # garbled list entry (e.g. '分名、量'): sentences were written for the broken string, skip
        short += 1; continue
    if not e: short += 1; continue
    seen = set()
    for kind, s in enumerate(e.get('s', [])[:3], 1):
        zh, en = s.get('zh', '').strip(), s.get('en', '').strip()
        zh = zh.replace(',', '，').replace('?', '？').replace('!', '！').replace(';', '；').replace(':', '：')
        if w not in zh or not en or re.search(r'[A-Za-z0-9]', zh) or zh in seen or not (4 <= len(zh) <= 45):
            dropped += 1; continue
        seen.add(zh)
        py = pinyin(zh, style=Style.TONE, errors=lambda c: list(c))
        fur = [{'t': ch, 'a': p[0]} if '一' <= ch <= '鿿' and p[0] != ch else {'t': ch} for ch, p in zip(zh, py)]
        nid += 1
        out.append({'id': nid, 'w': w, 'zh': zh, 'en': en, 'fur': fur, 'score': 1000 + order * 3 + kind})
json.dump(out, open(ROOT / 'data/ai_sentences.json', 'w', encoding='utf-8'), ensure_ascii=False, separators=(',', ':'))
print('words expected', len(expected), 'missing', short, '| sentences kept', len(out), 'dropped', dropped)
