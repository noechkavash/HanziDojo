"""Merge + validate the LLM-written character meanings into data/char_meanings.json.
Usage: python3 -I tools/merge_char_meanings.py <batches-dir>"""
import glob, json, re, sys
from pathlib import Path
ROOT = Path(__file__).resolve().parent.parent
d = Path(sys.argv[1])
POS = {'noun', 'verb', 'adjective', 'adverb', 'particle', 'measure word', 'pronoun', 'preposition', 'conjunction', 'numeral', 'interjection', 'affix'}
merged, problems, expected = {}, [], []
for i in range(1, 9):
    inp = json.load(open(d / f'batch{i}_in.json', encoding='utf-8')); expected += [x['c'] for x in inp]
    files = [d / f'batch{i}_out.json'] if (d / f'batch{i}_out.json').exists() else sorted(glob.glob(str(d / f'batch{i}_out_part*.json')))
    for f in files:
        try: data = json.load(open(f, encoding='utf-8'))
        except Exception as e: problems.append(f'{Path(f).name}: invalid JSON ({e})'); continue
        for e in data: merged[e['c']] = e
missing = [c for c in expected if c not in merged]
bad = []
for c, e in merged.items():
    ms = e.get('meanings', [])
    if e.get('name_only'): continue
    if not (1 <= len(ms) <= 4) or any(m.split(' · ')[0] not in POS or ' · ' not in m for m in ms) or not e.get('readings'):
        bad.append(c)
print('expected', len(expected), 'have', len(merged), 'missing', len(missing), 'bad format', len(bad), 'name_only', sum(1 for e in merged.values() if e.get('name_only')))
print('problems:', problems); print('bad:', ''.join(bad[:60])); print('missing sample:', ''.join(missing[:60]))
json.dump([merged[c] for c in expected if c in merged], open(ROOT / 'data/char_meanings.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=0)
