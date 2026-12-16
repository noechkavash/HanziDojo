"""Build the Chinese app-data SQLite DB (same schema as Kanji Dojo's app data DB).

Inputs : data/hsk_words.csv, data/graphics.txt, data/dictionary.txt (Make Me a Hanzi)
Output : data/hanzi-dojo-data-v1.sqlite
Run    : python3 -I tools/build_db.py
"""
import csv, hashlib, json, math, re, sqlite3, sys, unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(Path(__file__).resolve().parent))
import meanings as M
from hsk_clean import clean_hanzi
SQ = ROOT / 'Kanji-Dojo/core/src/commonMain/sqldelight_app_data/ua/syt0r/kanji/core/app_data/db'
OUT = ROOT / 'data/hanzi-dojo-data-v1.sqlite'
DB_VERSION = 101  # keep in sync with AppAssets.AppDataDatabaseVersion

CJK = lambda c: '㐀' <= c <= '鿿'

# ---------- pinyin syllable segmentation ----------
INITIALS = ['zh','ch','sh','b','p','m','f','d','t','n','l','g','k','h','j','q','x','r','z','c','s','y','w','']
FINALS = ("a ai an ang ao e ei en eng er i ia ian iang iao ie in ing iong iu o ong ou u ua uai uan uang ui un uo "
          "ü üe üan ün v ve van vn ue").split()
SYL = {i + f for i in INITIALS for f in FINALS} | {'m','n','ng','hm','hng','ê','lo','yo','nou','dei','den','kei','gei','nei','sei','zei','shei','fo','yai','weng','lia','cei','nia','dia'}
def plain(s):
    s = unicodedata.normalize('NFD', s.lower())
    s = ''.join(c for c in s if unicodedata.category(c) != 'Mn' or c == '̈')
    return unicodedata.normalize('NFC', s)

def segment(token):
    """Split a joined pinyin token (tones kept) into syllables; None if impossible."""
    p = plain(token); n = len(p)
    best = [None] * (n + 1); best[0] = []
    for i in range(n):
        if best[i] is None: continue
        for j in range(i + 1, min(n, i + 6) + 1):
            if p[i:j] in SYL or (p[i:j] == 'r' and i > 0):
                cand = best[i] + [(i, j)]
                if best[j] is None or len(cand) < len(best[j]): best[j] = cand
    if best[n] is None: return None
    # map back to the toned original (same length: NFD tone marks are single combining chars,
    # so rebuild by index over NFC-composed chars)
    orig = unicodedata.normalize('NFC', token.lower())
    if len(orig) != n: return None
    return [orig[a:b] for a, b in best[n]]

def pinyin_syllables(py):
    out = []
    for tok in re.split(r"[\s'’·|]+", py):
        tok = tok.strip('()（）,;，；')
        if not tok or tok == '…': continue
        seg = segment(tok)
        if seg is None: return None
        out += seg
    return out

def plain_pinyin(r):
    """Toneless pinyin for search: 'ài hǎo' -> 'aihao', ü -> v."""
    return plain(re.sub(r"[\s'’·-]", '', r)).replace('ü', 'v')

def join_syllables(syls):
    out = ''
    for s in syls:
        if out and s[0] in 'aeiouāáǎàēéěèōóǒòaīíǐìūúǔù' and not out.endswith('r') or (out and s[0] in 'āáǎàēéěèōóǒò'):
            out += "'"
        out += s
    return out

_used_ids = set()
def stable_id(*parts):
    """Deterministic 44-bit id from the text of an entry, so ids survive database rebuilds
    (user decks and review history are keyed by these ids)."""
    key = '|'.join(parts)
    n = 0
    while True:
        v = int(hashlib.sha1((key + (str(n) if n else '')).encode('utf-8')).hexdigest()[:11], 16)
        if v not in _used_ids: _used_ids.add(v); return v
        n += 1

FRAME_ID_BASE = 1 << 50   # frames live above this; word searches exclude them

# ---------- load words ----------
TAGS = re.compile(r'[（(][形副量叹连动名代介助数拟助连词]{1,2}[）)]')
words = []                      # dict(hanzi, pinyin, english, level)
seen = {}
for r in csv.DictReader(open(ROOT / 'data/hsk_words.csv', encoding='utf-8')):
    level = int(r['level'])
    hv = clean_hanzi(r['hanzi']).split('|')
    pv = [p.strip() for p in r['pinyin'].replace('(', '').replace(')', '').split(' | ')]
    en = r['english'].strip()
    en = en[:1].lower() + en[1:] if en[:2].isalpha() and not en[:2].isupper() and not en.startswith('I ') else en
    for i, h in enumerate(hv):
        h = h.strip()
        if not h: continue
        p = pv[i] if i < len(pv) else pv[0]
        key = (h, p)
        if key in seen: continue
        seen[key] = True
        words.append(dict(hanzi=h, pinyin=p, english=en, level=level, order=len(words)))
print(len(words), 'words')

# ---------- load Make Me a Hanzi ----------
graphics = {}
for l in open(ROOT / 'data/graphics.txt', encoding='utf-8'):
    j = json.loads(l); graphics[j['character']] = j
dictionary = {}
for l in open(ROOT / 'data/dictionary.txt', encoding='utf-8'):
    j = json.loads(l); dictionary[j['character']] = j


# ---------- SUBTLEX-CH frequency + extra common words (CC-CEDICT glosses) ----------
EXTRA_MIN_CONTEXTS = 150          # word appears in >= 150 of 6,243 films/episodes (~2.4%)
wf_rank, wf_ctx = {}, {}
for i, r in enumerate(csv.DictReader(open(ROOT / 'data/subtlex_wf.csv', encoding='utf-8')), 1):
    wf_rank[r['word']] = i; wf_ctx[r['word']] = int(r['contexts'])
chr_rank = {r['char']: i for i, r in enumerate(csv.DictReader(open(ROOT / 'data/subtlex_chr.csv', encoding='utf-8')), 1)}

TONES = {'a': 'āáǎà', 'e': 'ēéěè', 'i': 'īíǐì', 'o': 'ōóǒò', 'u': 'ūúǔù', 'ü': 'ǖǘǚǜ'}
def num_to_mark(syl):
    m = re.fullmatch(r'([a-zA-Z:]+?)([1-5])?', syl)
    if not m: return None
    base, t = m.group(1).replace('u:', 'ü').replace('v', 'ü'), int(m.group(2) or 5)
    if t == 5: return base
    low = base.lower()
    for key in ('a', 'e'):
        if key in low: i = low.index(key); break
    else:
        if 'ou' in low: i = low.index('o')
        else:
            idx = [k for k, c in enumerate(low) if c in TONES]
            if not idx: return None
            i = idx[-1]
    return base[:i] + TONES[low[i]][t - 1] + base[i + 1:]

def cedict_pinyin(p):
    out = []
    for syl in p.split():
        if syl.lower() == 'r5': out.append('r'); continue
        v = num_to_mark(syl)
        if v is None: return None
        out.append(v)
    return ' '.join(out)

BAD_GLOSS = re.compile(r'^(CL:|also pr\.|variant of|old variant|erhua variant|Taiwan pr\.|see |abbr\. for|surname|used in|\(slang\) see)', re.I)
def clean_gloss(defs):
    res = []
    for d in defs.split('/'):
        d = re.sub(r'\[[^\]]*\]', '', d); d = re.sub(r'\|\S+', '', d).strip()
        d = re.sub(r'^\((Tw|dialect|slang|coll\.|literary|old|Cantonese|derog\.|vulgar)\)\s*', '', d).strip()
        if not d or BAD_GLOSS.match(d): continue
        res.append(d)
    return res[:3]

ced = {}
for l in open(ROOT / 'data/cedict_ts.u8', encoding='utf-8'):
    if l.startswith('#'): continue
    m = re.match(r'(\S+) (\S+) \[([^\]]+)\] /(.*)/', l.strip())
    if m and m.group(3)[0].islower(): ced.setdefault(m.group(2), []).append((m.group(3), m.group(4)))

have_words = {w['hanzi'] for w in words}
extras = []
for word, ctx in wf_ctx.items():
    if ctx < EXTRA_MIN_CONTEXTS: continue
    if word in have_words or not all(CJK(c) and c in graphics for c in word) or word not in ced: continue
    for pin, defs in ced[word]:
        py, gl = cedict_pinyin(pin), clean_gloss(defs)
        if py and gl: extras.append(dict(hanzi=word, pinyin=py, english='; '.join(gl), level=8, order=wf_rank[word])); break
extras.sort(key=lambda w: w['order'])
for w in extras: w['order'] = len(words); words.append(w)
print(len(extras), 'extra common words added (level 8)')

def toneless(syl):
    return unicodedata.normalize('NFC', ''.join(c for c in unicodedata.normalize('NFD', syl) if unicodedata.category(c) != 'Mn' or c == '̈'))

# extra words that CC-CEDICT lacks but Wiktionary has (e.g. 很多)
have_words = {w['hanzi'] for w in words}
wk_added = 0
for word, ctx in wf_ctx.items():
    if ctx < EXTRA_MIN_CONTEXTS or word in have_words or not all(CJK(c) and c in graphics for c in word): continue
    ents = [e for e in M.WIKT.get(word, []) if M.WPOS.get(e['pos'])]
    pys = [p for e in ents for p in M.clean_pinyin_list(e['py'])]
    if ents and pys:
        words.append(dict(hanzi=word, pinyin=pys[0].replace('-', ' '), english='', level=8, order=len(words))); have_words.add(word); wk_added += 1
print(wk_added, 'extra words added from Wiktionary')

# reduplicated verbs: 看看, 听听, 想想 ...
sp_top = lambda ch: (M.SUBPOS.get(ch) or [('', 0)])[0][0]
aa_added = 0
for w in list(words):
    h = w['hanzi']
    if len(h) == 1 and sp_top(h).startswith('v') and h + h not in have_words and wf_ctx.get(h + h, 0) >= 60 and h in graphics:
        syl = pinyin_syllables(w['pinyin'])
        if syl and len(syl) == 1:
            words.append(dict(hanzi=h + h, pinyin=syl[0] + ' ' + toneless(syl[0]), english='', level=8, order=len(words), redup=h)); have_words.add(h + h); aa_added += 1
print(aa_added, 'reduplicated verb phrases added')

# interjections: kept out of the writing decks, listed separately (deck 'i')
def is_interj(word):
    if len(word) > 3: return False
    poss = {M.WPOS.get(e['pos'], e['pos']) for e in M.entries_for(word)}
    top = sp_top(word)
    return top == 'e' or ('interjection' in poss and poss <= {'interjection', None, 'character'} and top in ('', 'e', 'o'))
CUR = {e['w']: e for e in json.load(open(ROOT / 'data/interjections.json', encoding='utf-8'))}
have_now = {w['hanzi'] for w in words}
for word, e in CUR.items():
    if word not in have_now and all(CJK(c) and c in graphics for c in word):
        words.append(dict(hanzi=word, pinyin=e['py'], english=e['en'], level=9, order=len(words)))
for w in words:
    w['interj'] = w['hanzi'] in CUR
    if w['interj']:
        w['curated'] = CUR[w['hanzi']]
        if w['level'] == 8: w['level'] = 9
print(sum(1 for w in words if w['interj']), 'interjections (curated list)')

# character meanings written in the LLM pass (data/char_meanings.json), if present
CM = {}
cm_path = ROOT / 'data/char_meanings.json'
if cm_path.exists():
    for e in json.load(open(cm_path, encoding='utf-8')): CM[e['c']] = e

# character -> level, char order
char_level, char_order = {}, {}
hsk_chars = {c for w in words if w['level'] <= 7 for c in w['hanzi'] if CJK(c)}
name_only = {c for c, e in CM.items() if e.get('name_only') and c not in hsk_chars}
for w in words:
    if w['level'] > 8: continue
    for c in w['hanzi']:
        if CJK(c) and c not in char_level and c not in name_only:
            char_level[c] = w['level']
# words containing a name-only character are dropped
words = [w for w in words if not (set(w['hanzi']) & name_only)]
for c in char_level: char_order[c] = chr_rank.get(c, 10000 + ord(c) % 1000)
print(len(char_level), 'characters')

# ---------- stroke path conversion (medians -> smooth cubic path, 109-unit box) ----------
SCALE = 109 / 1024
def pt(p): return (p[0] * SCALE, (900 - p[1]) * SCALE)
def fmt(v): return f'{v:.2f}'.rstrip('0').rstrip('.')
def median_to_path(m):
    pts = [pt(p) for p in m]
    if len(pts) == 1: pts = [pts[0], (pts[0][0] + .01, pts[0][1])]
    d = f'M{fmt(pts[0][0])},{fmt(pts[0][1])}'
    for i in range(len(pts) - 1):
        p0 = pts[i - 1] if i > 0 else pts[i]; p1 = pts[i]; p2 = pts[i + 1]
        p3 = pts[i + 2] if i + 2 < len(pts) else pts[i + 1]
        c1 = (p1[0] + (p2[0] - p0[0]) / 6, p1[1] + (p2[1] - p0[1]) / 6)
        c2 = (p2[0] - (p3[0] - p1[0]) / 6, p2[1] - (p3[1] - p1[1]) / 6)
        d += f'C{fmt(c1[0])},{fmt(c1[1])} {fmt(c2[0])},{fmt(c2[1])} {fmt(p2[0])},{fmt(p2[1])}'
    return d

# ---------- IDS parsing for components ----------
ARITY = {'⿰': 2, '⿱': 2, '⿲': 3, '⿳': 3, '⿴': 2, '⿵': 2, '⿶': 2, '⿷': 2, '⿸': 2, '⿹': 2, '⿺': 2, '⿻': 2, '⿼': 2, '⿽': 2, '⿾': 2, '⿿': 2}
def parse_ids(s, i=0):
    c = s[i]
    if c in ARITY:
        kids = []; i += 1
        for _ in range(ARITY[c]):
            k, i = parse_ids(s, i); kids.append(k)
        return ('op', kids), i
    return ('leaf', c), i + 1
def top_components(ch):
    d = dictionary.get(ch, {}).get('decomposition')
    m = dictionary.get(ch, {}).get('matches')
    if not d or not m: return []
    try: tree, _ = parse_ids(d)
    except Exception: return []
    if tree[0] != 'op': return []
    res = []
    for idx, kid in enumerate(tree[1]):
        if kid[0] != 'leaf' or kid[1] == '？' or kid[1] == ch: continue
        strokes = [s for s, mm in enumerate(m) if mm and mm[0] == idx]
        if not strokes or strokes != list(range(strokes[0], strokes[0] + len(strokes))): continue
        res.append((kid[1], strokes[0] + 1, len(strokes)))
    return res

# ---------- create DB ----------
if OUT.exists(): OUT.unlink()
con = sqlite3.connect(OUT)
for sq in (SQ / 'Letters.sq', SQ / 'Vocab.sq'):
    text = re.sub(r'--.*', '', sq.read_text(encoding='utf-8'))
    for stmt in re.findall(r'CREATE TABLE.*?\);', text, flags=re.S): con.execute(stmt)
con.execute(f'PRAGMA user_version = {DB_VERSION}')
cur = con.cursor()

# characters
radicals = set()
for ch in sorted(char_level, key=lambda c: char_order[c]):
    g = graphics[ch]
    for n, m in enumerate(g['medians'], 1):
        cur.execute('INSERT INTO character_stroke VALUES (?,?,?)', (ch, n, median_to_path(m)))
    cur.execute('INSERT INTO kanji_data VALUES (?,?,?)', (ch, char_order[ch], None))
    # handwriting-recognition template: 8 resampled points per stroke, 'x,y x,y ...;' per stroke
    tpl = []
    for m in g['medians']:
        pts = [(x / 1024, (900 - y) / 1024) for x, y in m]
        segs = [math.dist(pts[i], pts[i + 1]) for i in range(len(pts) - 1)]
        total = sum(segs) or 1e-9
        out = []
        for k in range(8):
            target = total * k / 7; acc = 0.0; i = 0
            while i < len(segs) - 1 and acc + segs[i] < target: acc += segs[i]; i += 1
            f = 0 if not segs or segs[i] == 0 else min(1.0, max(0.0, (target - acc) / segs[i]))
            a = pts[i]; b = pts[min(i + 1, len(pts) - 1)]
            out.append(f'{a[0] + (b[0] - a[0]) * f:.3f},{a[1] + (b[1] - a[1]) * f:.3f}')
        tpl.append(' '.join(out))
    cur.execute('INSERT INTO character_template VALUES (?,?,?)', (ch, len(g['medians']), ';'.join(tpl)))
    cur.execute('INSERT INTO kanji_classification VALUES (?,?)', (ch, f'h{char_level[ch]}'))
    d = dictionary.get(ch, {})
    cm = CM.get(ch)
    reads = list(dict.fromkeys(cm['readings'])) if cm and cm.get('readings') else list(dict.fromkeys(d.get('pinyin', [])))
    for py in reads:
        cur.execute('INSERT OR IGNORE INTO kanji_reading VALUES (?,?,?)', (ch, 'PINYIN', py))
    if cm and cm.get('meanings'): defs = cm['meanings']
    else:
        defs, _ = M.char_meanings(ch, [x.strip() for x in d.get('definition', '').split(';') if x.strip()])
        if not defs:
            single = next((w['english'] for w in words if w['hanzi'] == ch and w['english']), '')
            defs = [f'noun · {single}'] if single else []
    for p, m in enumerate(defs): cur.execute('INSERT OR IGNORE INTO kanji_meaning VALUES (?,?,?)', (ch, m, p))
    for comp, start, count in top_components(ch):
        cur.execute('INSERT OR IGNORE INTO kanji_radical VALUES (?,?,?,?)', (ch, comp, start, count))
        radicals.add((comp, count))
for r, c in sorted(radicals): cur.execute('INSERT OR IGNORE INTO radical VALUES (?,?)', (r, c))

# vocab
bad_seg = 0
examples = {}
for idx, w in enumerate(words, 1):
    eid = stable_id(w['hanzi'], w['pinyin'])
    h, py = w['hanzi'], w['pinyin']
    syls = pinyin_syllables(py)
    chars = [c for c in h]
    hz = [c for c in chars if CJK(c)]
    ann = None
    if syls is not None:
        sy = list(syls)
        if len(sy) == len(hz) + 1 and sy[-1] == 'r' and hz[-1] == '儿' or (len(sy) == len(hz) and False): pass
        if len(sy) != len(hz) and sy and sy[-1].endswith('r') is False and hz and hz[-1] == '儿' and len(sy) == len(hz) - 1:
            sy.append('')  # erhua folded into previous syllable
        if len(sy) == len(hz):
            it = iter(sy); ann = [{'t': c, 'a': next(it)} if CJK(c) else {'t': c} for c in chars]
            ann = [a for a in ann]
    reading = join_syllables(syls) if syls else py.replace(' ', '')
    if ann is None:
        bad_seg += 1
        ann = [{'t': h, 'a': reading}]
    cur.execute('INSERT INTO vocab_entry VALUES (?)', (eid,))
    cur.execute('INSERT INTO vocab_kanji_element (entry_id, reading, priority) VALUES (?,?,?)', (eid, h, wf_rank.get(h, 30000)))
    cur.execute('INSERT INTO vocab_kana_element (entry_id, reading, no_kanji, priority, plain) VALUES (?,?,?,?,?)', (eid, reading, 0, wf_rank.get(h, 30000), plain_pinyin(reading)))
    senses = M.word_senses(h, py, w['english'])
    if w.get('curated'): senses = [('interjection', [g.strip() for g in w['curated']['en'].split(';') if g.strip()])]
    if w.get('redup'):
        vm = next((m.split(' · ', 1)[1].split(';')[0] for m in (CM.get(w['redup'], {}).get('meanings') or []) if m.startswith('verb · ')), None)
        if vm is None:
            vm = next((g for p, gl in M.word_senses(w['redup'], '', '') if p == 'verb' for g in gl), 'do it')
        vm = vm.strip()
        senses = [('verb', [f"{vm} a bit; give it a try (casual, tentative form)"])]
    if not senses and w['english']: senses = [('noun', [g.strip() for g in w['english'].split(';') if g.strip()][:3])]
    for pos, gls in senses:
        cur.execute('INSERT INTO vocab_sense (entry_id) VALUES (?)', (eid,))
        sid = cur.lastrowid
        cur.execute('INSERT OR IGNORE INTO vocab_sense_part_of_speech VALUES (?,?)', (sid, pos))
        cur.execute('INSERT OR IGNORE INTO vocab_entity VALUES (?,?)', (pos, pos))
        for gl in gls: cur.execute('INSERT OR IGNORE INTO vocab_sense_gloss (sense_id, gloss_text) VALUES (?,?)', (sid, gl))
    definition = '; '.join(g for _, gl in senses[:2] for g in gl[:2]) or w['english']
    w['english'] = definition
    cur.execute('INSERT OR IGNORE INTO vocab_furigana VALUES (?,?,?)', (h, reading, json.dumps(ann, ensure_ascii=False, separators=(',', ':'))))
    if w['level'] <= 8: cur.execute('INSERT INTO vocab_deck_card VALUES (?,?,?,?,?,?)', (eid, h, reading, definition, w['level'], f"h{w['level']}"))
    if w['interj']: cur.execute('INSERT INTO vocab_deck_card VALUES (?,?,?,?,?,?)', (eid, h, reading, definition, w['level'], 'i'))
    for c in dict.fromkeys(hz):
        if w['level'] > 8: continue
        examples.setdefault(c, []).append((eid, h, reading, w['level'], len(h)))
# sentence frames (是……的 ...): practised as 2+ character "words"; prompt = sentences with gaps
frames_path = ROOT / 'data/frames.json'
n_frames = 0
if frames_path.exists():
    cur.execute("INSERT OR IGNORE INTO vocab_entity VALUES ('pattern', 'sentence pattern')")
    sent_id = 200000
    for fi, fr in enumerate(json.load(open(frames_path, encoding='utf-8')), 1):
        chars_s = fr['chars']; reading = ''.join(fr['pinyin'])
        vid = FRAME_ID_BASE + stable_id('frame', chars_s)
        cur.execute('INSERT INTO vocab_entry VALUES (?)', (vid,))
        cur.execute('INSERT INTO vocab_kanji_element (entry_id, reading, priority) VALUES (?,?,?)', (vid, chars_s, fi))
        cur.execute('INSERT INTO vocab_kana_element (entry_id, reading, no_kanji, priority, plain) VALUES (?,?,?,?,?)', (vid, reading, 0, fi, plain_pinyin(reading)))
        marks = '①②③④⑤'
        # sense 1 = what the learner sees before writing: sentences with blanks only
        cur.execute('INSERT INTO vocab_sense (entry_id) VALUES (?)', (vid,)); sid = cur.lastrowid
        cur.execute("INSERT OR IGNORE INTO vocab_sense_part_of_speech VALUES (?, 'pattern')", (sid,))
        for k, sent in enumerate(fr['sentences']):
            cur.execute('INSERT OR IGNORE INTO vocab_sense_gloss (sense_id, gloss_text) VALUES (?,?)', (sid, f"{marks[k]} {sent['gapped']}"))
        # sense 2 = revealed in the word details: full sentences, pinyin and English
        cur.execute('INSERT INTO vocab_sense (entry_id) VALUES (?)', (vid,)); sid2 = cur.lastrowid
        cur.execute("INSERT OR IGNORE INTO vocab_sense_part_of_speech VALUES (?, 'pattern')", (sid2,))
        for k, sent in enumerate(fr['sentences']):
            py = ' '.join(x.get('a', x['t']) for x in sent['furigana'])
            cur.execute('INSERT OR IGNORE INTO vocab_sense_gloss (sense_id, gloss_text) VALUES (?,?)', (sid2, f"{sent['full']} ({py}) - {sent['english']}"))
            sent_id += 1
            cur.execute('INSERT INTO sentence VALUES (?,?,?,?,?)', (sent_id, sent['full'], sent['english'], 15.0, json.dumps(sent['furigana'], ensure_ascii=False, separators=(',', ':'))))
        ann = [{'t': c, 'a': a} for c, a in zip(chars_s, fr['pinyin'])]
        cur.execute('INSERT OR IGNORE INTO vocab_furigana VALUES (?,?,?)', (chars_s, reading, json.dumps(ann, ensure_ascii=False, separators=(',', ':'))))
        definition = ' '.join(f"{marks[k]} {x['gapped']}" for k, x in enumerate(fr['sentences']))
        cur.execute('INSERT INTO vocab_deck_card VALUES (?,?,?,?,?,?)', (vid, chars_s, reading, definition, fi, 'f'))
        n_frames += 1
print(n_frames, 'sentence frames added')
NAME_PAT = re.compile('小明|小红|小王(?!国)|小李|小张|小刘|张三|李四|老王|老李|老张|汤姆|玛丽|约翰|大卫|李华|小华|小芳|[王李张刘陈赵杨黄周吴徐孙马朱胡郭何林罗高](先生|老师|女士|同学|医生|经理|教授)')
# real example sentences (Tatoeba, CC BY 2.0 FR) - see tools/prepare_sentences.py
sent_path = ROOT / 'data/sentences.json'
n_sent = 0
if sent_path.exists():
    for o in json.load(open(sent_path, encoding='utf-8')):
        if NAME_PAT.search(o['zh']): continue
        cur.execute('INSERT OR IGNORE INTO sentence VALUES (?,?,?,?,?)', (o['id'], o['zh'], o['en'], float(len(o['zh'])), json.dumps(o['fur'], ensure_ascii=False, separators=(',', ':'))))
        n_sent += 1
ai_path = ROOT / 'data/ai_sentences.json'
n_ai = 0
if ai_path.exists():
    known = {w['hanzi'] for w in words}
    for o in json.load(open(ai_path, encoding='utf-8')):
        if o.get('w') not in known or NAME_PAT.search(o['zh']): continue   # garbled list entry or personal name
        cur.execute('INSERT OR IGNORE INTO sentence VALUES (?,?,?,?,?)', (o['id'], o['zh'], o['en'], float(o['score']), json.dumps(o['fur'], ensure_ascii=False, separators=(',', ':'))))
        n_ai += 1
print(n_sent, 'Tatoeba sentences and', n_ai, 'AI-written word sentences added')

# example words per character: short + low-level first, max 12
for c, lst in examples.items():
    lst.sort(key=lambda x: (x[3], x[4]))
    for vid, h, r, _, _ in lst[:24]:
        cur.execute('INSERT OR IGNORE INTO letter_vocab_example VALUES (?,?,?,?)', (c, vid, h, r))
con.commit()
for t in ['character_stroke', 'kanji_data', 'kanji_meaning', 'kanji_reading', 'kanji_radical', 'radical', 'vocab_entry', 'vocab_furigana', 'letter_vocab_example', 'vocab_deck_card', 'character_template', 'sentence', 'vocab_sense_gloss', 'vocab_sense_part_of_speech']:
    print(t, con.execute(f'SELECT COUNT(*) FROM {t}').fetchone()[0])
print('words with fallback (whole-word) pinyin annotation:', bad_seg)
con.execute('VACUUM'); con.close()
print('wrote', OUT, OUT.stat().st_size // 1024, 'KB')
