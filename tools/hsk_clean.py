"""Clean the parenthetical notes in the HSK list hanzi column (shared by build_db.py and merge scripts)."""
import re

TAG_CHARS = '形副量叹连动名代介助数拟词、'
KEEP_INSIDE = {'一', '不', '酒'}          # optional characters that really are part of the word: 有（一）些, 好（不）容易, 茅台（酒）

def clean_hanzi(h: str) -> str:
    def repl(m):
        inner = m.group(1)
        if all(c in TAG_CHARS for c in inner): return ''          # part-of-speech tag, e.g. （名、量）
        if inner in KEEP_INSIDE: return inner
        return ''                                                    # example compound shown for an affix, e.g. 们（朋友们）
    return re.sub(r'[（(]([^）)]*)[）)]', repl, h)
