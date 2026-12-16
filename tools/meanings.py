"""Part-of-speech tagged meanings for characters and words.

Sources: Wiktionary (kaikki.org extract: data/wiktionary_zh.json), CC-CEDICT (simplified -> traditional
mapping, fallback glosses) and SUBTLEX-CH part-of-speech counts. Used by build_db.py.
"""
import csv, json, re
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

WIKT = json.load(open(ROOT / 'data/wiktionary_zh.json', encoding='utf-8'))

# simplified -> [(traditional, pinyin_numbered, defs)]
CED = defaultdict(list)
for l in open(ROOT / 'data/cedict_ts.u8', encoding='utf-8'):
    if l.startswith('#'): continue
    m = re.match(r'(\S+) (\S+) \[([^\]]+)\] /(.*)/', l.strip())
    if m: CED[m.group(2)].append((m.group(1), m.group(3), m.group(4)))

SUBPOS = {}
for r in csv.DictReader(open(ROOT / 'data/subtlex_pos.csv', encoding='utf-8')):
    SUBPOS[r['word']] = [(t.split(':')[0], int(t.split(':')[1])) for t in r['tags'].split()]

ICT = {}
for names, label in [('n nr ns nt nz ng ni nl s j', 'noun'), ('v vn vd vg vi vl', 'verb'), ('a ad an ag al b z', 'adjective'),
                     ('d dg', 'adverb'), ('m mq', 'numeral'), ('q qv qt', 'measure word'), ('r rg rr rz ry', 'pronoun'),
                     ('p', 'preposition'), ('c', 'conjunction'), ('u uj uz ul ud ug uv uy y', 'particle'), ('e', 'interjection'),
                     ('o', 'onomatopoeia'), ('f', 'noun'), ('t tg', 'noun'), ('i l', 'idiom'), ('h k', 'affix')]:
    for t in names.split(): ICT[t] = label

WPOS = {'noun': 'noun', 'verb': 'verb', 'adj': 'adjective', 'adv': 'adverb', 'particle': 'particle', 'classifier': 'measure word',
        'prep': 'preposition', 'conj': 'conjunction', 'pron': 'pronoun', 'intj': 'interjection', 'num': 'numeral',
        'det': 'determiner', 'phrase': 'phrase', 'proverb': 'proverb', 'idiom': 'idiom', 'chengyu': 'idiom',
        'prefix': 'affix', 'suffix': 'affix', 'infix': 'affix', 'prep_phrase': 'phrase', 'onomatopoeia': 'onomatopoeia',
        'adv_phrase': 'phrase', 'verb_phrase': 'phrase', 'noun_phrase': 'phrase'}

SKIP_TAGS = {'Cantonese', 'Hokkien', 'Min-Nan', 'Teochew', 'Hakka', 'Wu', 'Gan', 'Xiang', 'Min-Dong', 'Taiwanese-Hokkien', 'Hong-Kong',
             'obsolete', 'archaic', 'historical', 'dialectal', 'Classical-Chinese', 'Min', 'Jin', 'Sichuanese', 'Shanghainese',
             'Suzhounese', 'Hainanese', 'Philippine-Hokkien', 'Singapore', 'Malaysia', 'Jyutping', 'Taiwan-Hokkien',
             'Hokkien-Zhangzhou', 'Changsha', 'Northeastern-Mandarin', 'Teochew-Hokkien', 'Eastern-Min', 'Hong-Kong-Cantonese',
             'literary'}
BAD = re.compile(r'(?i)^\(?(surname|a surname|variant of|alternative|alternate|simplified|traditional|archaic|obsolete|used in transliterat|'
                 r'transliteration|used in names|only used|used only|abbreviation of|short for|ellipsis|erhua|eye dialect|'
                 r'a (male|female) given name|given name|a (county|district|town|village|city|province|river|mountain)\b|'
                 r'kangxi radical|used in )', )
TRANSLIT = re.compile(r'(?i)transliterat|used in names|surname|given name')


def clean_pinyin_list(py):
    out = []
    for p in py:
        p = re.sub(r'\s*\(.*?\)', '', p).strip()
        if p and any(ch in 'āáǎàēéěèīíǐìōóǒòūúǔùǖǘǚǜ' for ch in p) and p not in out: out.append(p)
        elif p and re.fullmatch(r'[a-zü]+', p) and p not in out: out.append(p)
    return out


def tradforms(word):
    forms = []
    for t, _, _ in CED.get(word, []):
        if t not in forms: forms.append(t)
    return [word] + [t for t in forms if t != word]


def gloss_ok(g, tags):
    if set(tags) & SKIP_TAGS: return False
    if BAD.match(g.strip()): return False
    if len(g) > 140: return False
    return True


def guess_pos(gloss):
    g = gloss.strip().lower()
    if re.search(r'measure word|classifier', g): return 'measure word'
    if re.search(r'\bparticle\b|used (after|to indicate|at the end)|placed after', g): return 'particle'
    if re.search(r'^(used as )?(an )?interjection|^(used )?(to express|to indicate) (surprise|agreement|doubt)|exclamation', g): return 'interjection'
    if g.startswith('to ') or g.startswith('(verb)'): return 'verb'
    if re.match(r'^(very|quite|more|rather)\b|^[a-z]+ly\b', g): return 'adverb'
    return None


def sub_rank(word):
    """Normalised POS -> weight from SUBTLEX counts."""
    c = Counter()
    for t, n in SUBPOS.get(word, []):
        if t in ICT: c[ICT[t]] += n
    return c


def entries_for(word):
    res = []
    for h in tradforms(word):
        res += WIKT.get(h, [])
    return res


def char_meanings(ch, fallback_defs=()):
    """Return (meanings: list[str] like 'verb · to love; to be fond of', transliteration_only: bool)."""
    ranks = sub_rank(ch)
    groups = defaultdict(list)           # pos -> glosses (ordered, deduped)
    seen_any = False; translit = False
    for e in entries_for(ch):
        pos = WPOS.get(e['pos'])
        for s in e['s']:
            g = s['g'].strip()
            seen_any = True
            if TRANSLIT.search(g): translit = True
            if not gloss_ok(g, s.get('t', [])) or s.get('f'): continue
            p = pos or guess_pos(g)
            if p is None:
                top = ranks.most_common(1)
                p = top[0][0] if top else 'noun'
                if p in ('particle', 'measure word', 'pronoun', 'preposition', 'conjunction') and not guess_pos(g): p = 'noun'
            if g not in groups[p]: groups[p].append(g)
    for d in fallback_defs:
        if d and not groups:
            p = guess_pos(d) or (ranks.most_common(1)[0][0] if ranks else 'noun')
            groups[p].append(d)
    if not groups: return [], translit or seen_any
    order = sorted(groups, key=lambda p: (-ranks.get(p, 0), p))
    lines = []
    # one line per POS (up to 2 glosses), then split multi-gloss POS groups to reach 2 meanings
    for p in order:
        lines.append((p, groups[p][:2]))
    if len(lines) == 1 and len(groups[order[0]]) >= 3:
        g = groups[order[0]]
        lines = [(order[0], g[:1]), (order[0], g[1:3])]
    elif len(lines) == 1 and len(groups[order[0]]) == 2:
        g = groups[order[0]]
        lines = [(order[0], g[:1]), (order[0], g[1:2])]
    lines = lines[:4]
    return [f"{p} · {'; '.join(gl)}" for p, gl in lines], False


def word_senses(word, py_marked, hsk_gloss):
    """Return list of (pos, [glosses]) for a word (1-4 senses)."""
    ranks = sub_rank(word)
    groups = defaultdict(list)
    for e in entries_for(word):
        pos = WPOS.get(e['pos'])
        if pos is None: continue
        # prefer entries whose pinyin matches
        if e['py'] and py_marked:
            norm = lambda x: re.sub(r"[\s'’·-]", '', x).lower()
            if norm(py_marked) not in {norm(p) for p in clean_pinyin_list(e['py'])} and len(WIKT.get(word, [])) > 1:
                pass
        for s in e['s']:
            g = s['g'].strip()
            if not gloss_ok(g, s.get('t', [])) or s.get('f'): continue
            if g not in groups[pos]: groups[pos].append(g)
    if not groups:
        # fall back: HSK-list gloss + CEDICT, POS from SUBTLEX or guess
        defs = [hsk_gloss] if hsk_gloss else []
        for t, p, d in CED.get(word, [])[:1]:
            for x in d.split('/'):
                x = re.sub(r'\[[^\]]*\]', '', x).strip()
                if x and not x.startswith('CL:') and not BAD.match(x) and x not in defs: defs.append(x)
        for d in defs[:3]:
            p = guess_pos(d) or (ranks.most_common(1)[0][0] if ranks else 'noun')
            if d not in groups[p]: groups[p].append(d)
    order = sorted(groups, key=lambda p: (-ranks.get(p, 0), p))
    out = [(p, groups[p][:3]) for p in order][:4]
    return out
