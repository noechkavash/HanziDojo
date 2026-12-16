"""Extract compact Chinese entries (Mandarin pinyin, POS, glosses) from the kaikki.org
Wiktionary JSONL dump into data/wiktionary_zh.json.

Usage: python3 -I tools/extract_wiktionary.py <path-to-kaikki-jsonl>
Keeps entries whose headword is 1-6 CJK characters.
"""
import json, re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
src = Path(sys.argv[1])
CJK = re.compile(r'^[㐀-鿿]{1,6}$')
SKIP_TAGS = {'Cantonese', 'Hokkien', 'Min-Nan', 'Teochew', 'Hakka', 'Wu', 'Gan', 'Xiang', 'Min-Dong', 'Taiwanese-Hokkien',
             'Hong-Kong', 'Hong-Kong-Cantonese', 'obsolete', 'archaic', 'historical', 'rare', 'dialectal', 'Classical-Chinese',
             'literary', 'Hokkien-Zhangzhou', 'Min', 'Jin', 'Sichuanese', 'Northeastern-Mandarin', 'Taiwan-Hokkien', 'Singapore',
             'Malaysia', 'Philippine-Hokkien', 'Shanghainese', 'Suzhounese', 'Changsha', 'Hainanese'}
OUT = {}
n = 0
with open(src, encoding='utf-8') as f:
    for line in f:
        try:
            if '"word": "' not in line: continue
            e = json.loads(line)
        except Exception:
            continue
        w = e.get('word', '')
        if not CJK.match(w) or e.get('lang_code') != 'zh': continue
        pin = []
        for s in e.get('sounds', []):
            t = s.get('tags', [])
            if 'Mandarin' in t and 'Pinyin' in t and 'zh_pron' in s and s['zh_pron'] not in pin:
                pin.append(s['zh_pron'])
        senses = []
        for s in e.get('senses', []):
            tags = set(s.get('tags', [])) | set(s.get('raw_tags', []) and [])
            gl = s.get('glosses') or []
            if not gl: continue
            rec = {'g': gl[-1], 't': sorted(tags)}
            fo = s.get('form_of') or s.get('alt_of')
            if fo: rec['f'] = [x.get('word') for x in fo if x.get('word')]
            if len(gl) > 1: rec['p'] = gl[0]
            senses.append(rec)
        if not senses: continue
        OUT.setdefault(w, []).append({'pos': e.get('pos', ''), 'py': pin[:4], 's': senses[:10]})
        n += 1
json.dump(OUT, open(ROOT / 'data/wiktionary_zh.json', 'w', encoding='utf-8'), ensure_ascii=False, separators=(',', ':'))
print(n, 'entries,', len(OUT), 'headwords')
