"""Parse HSK 1-9 word-list PDFs into data/hsk_words.csv (level,no,hanzi,pinyin,english)."""
import csv, re, sys, unicodedata, pypdf
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
FILES = [(1, 'source-materials/hsk-word-lists/New-HSK-1-Word-List.pdf'), (2, 'source-materials/hsk-word-lists/New-HSK-2-Word-List.pdf'),
         (3, 'source-materials/hsk-word-lists/New-HSK-3-Word-List.pdf'), (4, 'source-materials/hsk-word-lists/New-HSK-4-Word-List.pdf'),
         (5, 'source-materials/hsk-word-lists/New-HSK-5-Word-List.pdf'), (6, 'source-materials/hsk-word-lists/New-HSK-6-Word-List.pdf'),
         (7, 'source-materials/hsk-word-lists/New-HSK-7-9-word-list-OnlyChinese.pdf')]

INITIALS = ['zh','ch','sh','b','p','m','f','d','t','n','l','g','k','h','j','q','x','r','z','c','s','y','w','']
FINALS = """a ai an ang ao e ei en eng er i ia ian iang iao ie in ing iong iu o ong ou u ua uai uan uang ui un uo
ü üe üan ün v ve van vn ue""".split()
SYL = {i + f for i in INITIALS for f in FINALS} | {'m','n','ng','hm','hng','ê','lo','yo','io','nou','dei','den','kei','gei','nei','sei','zei','shei','fo','yai','weng','lia','cei','nia','dia','biang','diang'}
def strip_tone(s):
    s = unicodedata.normalize('NFD', s.lower())
    s = ''.join(c for c in s if unicodedata.category(c) != 'Mn' or c == '̈')  # keep diaeresis
    return unicodedata.normalize('NFC', s)
def nsyl(w):
    parts = re.split(r"['’·]", w)
    if len(parts) > 1:
        c = [nsyl1(x) for x in parts if x]
        return None if None in c or not c else sum(c)
    return nsyl1(w)

def nsyl1(w):
    """Minimum syllable count if w segments into pinyin syllables, else None."""
    w = strip_tone(w).replace("'", '').replace('·', '').replace('’', '')
    n = len(w); INF = 99; best = [INF]*(n+1); best[0] = 0
    for i in range(n):
        if best[i] < INF:
            for j in range(i+1, min(n, i+6)+1):
                if w[i:j] in SYL or (w[i:j] == 'r' and i > 0): best[j] = min(best[j], best[i]+(0 if w[i:j]=='r' else 1))
    return best[n] if n and best[n] < INF else None

PY_TOK = re.compile(r"[A-Za-zāáǎàēéěèīíǐìōóǒòūúǔùǖǘǚǜüê'’·]+")
def hcount(h): return len(re.findall(r'[\u3400-\u9fff]', re.sub(r'[（(][^）)]*[）)]', '', h)))

def hv_er(h): return h.count('儿')

def parse_entry(text):
    toks = text.replace('｜', ' ｜ ').split()
    i = 0; han = []
    while i < len(toks) and (re.search(r'[\u3400-\u9fff]', toks[i]) or toks[i] == '｜'):
        han.append(toks[i]); i += 1
    hv = ''.join(han).split('｜')
    py = []
    for vi, h in enumerate(hv):
        if vi: 
            if i < len(toks) and toks[i] == '｜': py.append('|'); i += 1
            else: return '|'.join(hv), ' '.join(py), ''
        need = hcount(h); got = 0
        while got < need and i < len(toks):
            core = toks[i].strip('()（）,;，；/')
            if not PY_TOK.fullmatch(core) or nsyl(core) is None: break
            c = nsyl(core)
            if got + c > need: break
            py.append(core); got += c; i += 1
        if got != need and got == need - hv_er(h) and got:
            need = got
        if got != need: return '|'.join(hv), ' '.join(py), ' '.join(toks[i:]) + ' ##MISMATCH'
        # optional parenthesised pinyin of POS tag e.g. "(fù)"
        if re.search('[（(]', h) and i < len(toks) and re.fullmatch(r'[(（][^)）]*[)）]', toks[i]) and nsyl(toks[i].strip('()（）')):
            i += 1
    return '|'.join(hv), ' '.join(py), ' '.join(toks[i:]).strip()

OVERRIDES = {
 (1,216): ('零|〇','líng | líng','zero'), (1,237): ('妹妹|妹','mèimei | mèi','younger sister'),
 (1,444): ('有时候|有时','yǒu shíhou | yǒu shí','sometimes'), (1,445): ('有（一）些','yǒu (yì) xiē','some'),
 (2,686): ('有（一）点儿','yǒu (yì) diǎnr','a little bit'), (3,61): ('不安','bù ān','uneasy'),
 (3,318): ('…极了','… jí le','extremely; exceedingly'), (4,169): ('倒车','dǎo chē','change trains or buses'),
 (4,170): ('倒车','dào chē','back a car; reverse'), (4,242): ('…分之…','… fēn zhī …','fractional number'),
 (4,449): ('矿泉水','kuàng quán shuǐ','mineral water'), (4,732): ('图案','tú àn','pattern'),
 (5,87): ('差（一）点儿','chà (yì) diǎnr','almost; nearly'), (5,1020): ('治安','zhì ān','public security'),
 (5,1066): ('阻碍','zǔ ài','hinder'), (6,735): ('时而','shí ér','from time to time; now … now …'),
 (7,75): ('半途而废','bàn tú ér fèi','give up halfway'), (7,270): ('不辞而别','bù cí ér bié','leave without saying goodbye'),
 (7,629): ('刺耳','cì ěr','harsh'), (7,944): ('独一无二','dú yī wú èr','unique'),
}
rows, issues = [], []
for level, rel in FILES:
    reader = pypdf.PdfReader(str(ROOT / rel))
    text = '\n'.join(p.extract_text() for p in reader.pages)
    lines = [l.strip() for l in text.split('\n')]
    entries, cur, last = [], None, 0
    for l in lines:
        if not l or l.startswith('www.facebook') or re.fullmatch(r'No Chinese Pinyin English', l): continue
        m = re.match(r'^(\d+)(?:\s+(.*))?$', l)
        if m and (int(m.group(1)) == last + 1 or re.match(r'[\u3400-\u9fff…]', m.group(2) or '')):
            cur = [int(m.group(1)), m.group(2) or '']; entries.append(cur); last = cur[0]
        elif cur is not None and not re.fullmatch(r'HSK.*|\d+', l):
            cur[1] += ' ' + l
    entries = [e for e in entries if e[1].strip()]
    for no, body in entries:
        han, py, en = OVERRIDES.get((level, no)) or parse_entry(body)
        if not han or not py or not en or '##MISMATCH' in en: issues.append((level, no, body))
        rows.append((level, no, han, py, en))
    print(f'level {level}: {len(entries)} entries', file=sys.stderr)

out = ROOT / 'data'; out.mkdir(exist_ok=True)
with open(out / 'hsk_words.csv', 'w', newline='', encoding='utf-8') as f:
    w = csv.writer(f); w.writerow(['level', 'no', 'hanzi', 'pinyin', 'english']); w.writerows(rows)
with open(out / 'hsk_parse_issues.txt', 'w', encoding='utf-8') as f:
    for i in issues: f.write('\t'.join(map(str, i)) + '\n')
print(len(rows), 'rows;', len(issues), 'issues', file=sys.stderr)
