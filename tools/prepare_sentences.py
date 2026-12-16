"""Build data/sentences.json: Simplified Mandarin sentences (Tatoeba, CC BY 2.0 FR) with English
translations, filtered to coherent sentences without personal names.
Input : data/tatoeba/*.tsv (cmn_sentences, cmn-eng_links, eng_sentences), data/cedict_ts.u8
Output: data/sentences.json  [{id, zh, en}]"""
import json, re, sys
from pathlib import Path
ROOT = Path(__file__).resolve().parent.parent
T = ROOT / 'data/tatoeba'

# characters that exist only in Traditional script (trad != simp in CC-CEDICT)
trad_only, simp_chars = set(), set()
for l in open(ROOT / 'data/cedict_ts.u8', encoding='utf-8'):
    if l.startswith('#'): continue
    m = re.match(r'(\S+) (\S+) \[', l)
    if not m: continue
    t, s = m.groups()
    simp_chars.update(s)
    if len(t) == len(s):
        for a, b in zip(t, s):
            if a != b: trad_only.add(a)
trad_only -= simp_chars

NAMES = set('''Tom Mary John Jim Jack Bob Ann Anne Alice Ken Mike Tony Bill Paul Peter Susan Lucy Linda David Jane Betty Mark Sam Nancy
Emily Emma Fred Henry Judy Kate Lisa Maria Maki Taro Yumi Hiroshi Kenji Jiro Naoko Mr Mrs Ms Dr Smith Brown Jones Wang Li Zhang
Liu Chen Yang Zhao Huang Zhou Wu Xu Sun Ma Zhu Hu Guo He Lin Luo Gao Zheng Liang Xie Song Tang Han Feng Deng Cao Peng Zeng Xiao
Yamada Tanaka Suzuki Sato Ito Watanabe Takahashi Nakamura Kobayashi Obama Bush Trump Einstein Newton Shakespeare Beethoven'''.split())
OK_CAPS = set('''I I'm I'll I've I'd English Chinese Japanese French German Spanish Russian Korean Mandarin Cantonese China Japan America
American Europe Asia Africa Beijing Shanghai Tokyo Monday Tuesday Wednesday Thursday Friday Saturday Sunday January February March
April May June July August September October November December Christmas God Internet'''.split())
ZH_NAMES = re.compile('汤姆|玛丽|湯姆|瑪麗|约翰|約翰|吉姆|杰克|傑克|鮑勃|鲍勃|爱丽丝|愛麗絲|肯|迈克|邁克|托尼|比尔|比爾|彼得|苏珊|蘇珊|露西|大卫|大衛|简|珍|贝蒂|貝蒂|萨姆|薩姆|南希|艾米|玛丽亚|小明|小红|小王|小李|老王|老李|老张|先生$|^[A-Za-z]')

def english_ok(en):
    if len(en) < 8 or len(en) > 110: return False
    toks = re.findall(r"[A-Za-z']+", en)
    if not toks: return False
    if any(t in NAMES for t in toks): return False
    for i, t in enumerate(toks):
        if i > 0 and t[0].isupper() and t not in OK_CAPS: return False
    return True

def chinese_ok(zh):
    if not (4 <= len(zh) <= 40): return False
    if any(c in trad_only for c in zh): return False
    if re.search(r'[A-Za-z0-9]', zh): return False
    if ZH_NAMES.search(zh): return False
    return not re.search(r'[“”"]{2,}', zh)

zh = {}
for l in open(T / 'cmn_sentences.tsv', encoding='utf-8'):
    i, _, t = l.rstrip('\n').split('\t')
    zh[int(i)] = t
links = {}
for l in open(T / 'cmn-eng_links.tsv'):
    a, b = l.split()
    links.setdefault(int(a), []).append(int(b))
need = {b for v in links.values() for b in v}
en = {}
for l in open(T / 'eng_sentences.tsv', encoding='utf-8'):
    i, _, t = l.rstrip('\n').split('\t')
    if int(i) in need: en[int(i)] = t
out = []
for i, t in zh.items():
    if i not in links or not chinese_ok(t): continue
    cands = [en[b] for b in links[i] if b in en and english_ok(en[b])]
    if cands: out.append({'id': i, 'zh': t, 'en': min(cands, key=len) if False else cands[0]})
# pinyin per character (needs pypinyin: run with the venv python)
from pypinyin import pinyin, Style
for o in out:
    py = pinyin(o['zh'], style=Style.TONE, errors=lambda c: list(c))
    fur = []
    for ch, p in zip(o['zh'], py):
        fur.append({'t': ch, 'a': p[0]} if '\u4e00' <= ch <= '\u9fff' and p[0] != ch else {'t': ch})
    o['fur'] = fur
json.dump(out, open(ROOT / 'data/sentences.json', 'w', encoding='utf-8'), ensure_ascii=False, separators=(',', ':'))
print(len(zh), 'zh sentences ->', len(out), 'kept')
