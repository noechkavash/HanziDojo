"""Export SUBTLEX-CH xlsx files to compact CSVs (needs openpyxl). Run once."""
import csv, openpyxl
from pathlib import Path
R = Path(__file__).resolve().parent.parent
def rows(f): return [r for r in list(openpyxl.load_workbook(R / f, read_only=True).active.iter_rows(values_only=True))[3:] if r[0]]
with open(R / 'data/subtlex_wf.csv', 'w', newline='', encoding='utf-8') as f:
    w = csv.writer(f); w.writerow(['word', 'count', 'contexts'])
    for r in rows('source-materials/subtlex-ch/SUBTLEX-CH-WF/SUBTLEX-CH-WF.xlsx'):
        if r[4] >= 20: w.writerow([r[0], r[1], r[4]])   # sorted by count in source
with open(R / 'data/subtlex_chr.csv', 'w', newline='', encoding='utf-8') as f:
    w = csv.writer(f); w.writerow(['char', 'count', 'contexts'])
    for r in rows('source-materials/subtlex-ch/SUBTLEX-CH-CHR/SUBTLEX-CH-CHR.xlsx'): w.writerow([r[0], r[1], r[4]])

# part-of-speech counts per word form
import collections
pos = collections.defaultdict(lambda: collections.Counter())
for r in list(openpyxl.load_workbook(R / 'source-materials/subtlex-ch/SUBTLEX-CH-WF_PoS/SUBTLEX-CH-WF_PoS.xlsx', read_only=True).active.iter_rows(values_only=True)):
    if r[0] == '@' and r[2] and r[3] and isinstance(r[4], (int, float)) and len(r[2]) <= 6:
        pos[r[2]][r[3]] += int(r[4])
with open(R / 'data/subtlex_pos.csv', 'w', newline='', encoding='utf-8') as f:
    w = csv.writer(f); w.writerow(['word', 'tags'])
    for word, c in pos.items():
        if sum(c.values()) >= 3: w.writerow([word, ' '.join(f'{t}:{n}' for t, n in c.most_common(4))])
