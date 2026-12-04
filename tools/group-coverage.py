#!/usr/bin/env python3
"""Summarize an audit without interpreting unimplemented declared modes as safe casts."""
import argparse
import csv
from collections import Counter, defaultdict
from pathlib import Path

HEADERS = ['skill_id', 'implementation', 'declared_modes', 'known_aci_modes', 'category']
KNOWN = {'adapter', 'partial adapter', 'toggle adapter'}

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('audit', type=Path)
parser.add_argument('--limit', type=int, default=12)
opts = parser.parse_args()
if not 0 <= opts.limit <= 100:
    parser.error('--limit must be 0–100')

by_namespace = defaultdict(Counter)
candidates = Counter()
seen = set()
with opts.audit.open() as f:
    data = csv.DictReader(f, delimiter='\t')
    if data.fieldnames != HEADERS:
        parser.error('Unexpected audit header.')
    for entry in data:
        skill = entry['skill_id']
        if not skill or skill.count(':') != 1 or skill in seen:
            parser.error(f'Invalid or repeated skill ID: {skill}')
        seen.add(skill)
        category = entry['category']
        domain = skill.split(':', 1)[0]
        codes = by_namespace[domain]
        codes['all'] += 1
        if category in KNOWN:
            codes['known'] += 1
            if category == 'partial adapter':
                codes['partial'] += 1
        elif category == 'native resistance':
            codes['native resistance'] += 1
        elif category == 'no ACI adapter' and int(entry['declared_modes']) == 0:
            codes['no declared modes'] += 1
        elif category == 'no ACI adapter':
            codes['not mapped'] += 1
            candidates[(domain, entry['implementation'])] += 1
        else:
            parser.error(f'Unexpected category for {skill}: {category}')

print('namespace\tall\tknown\tpartial (included in known)\tnative resistance\tno declared modes\tunmapped with declared modes')
for domain, counts in sorted(by_namespace.items()):
    print(domain, *(counts[k] for k in ('all','known','partial','native resistance','no declared modes','not mapped')), sep='\t')
print('\nLargest unaudited implementation groups. A shared class does not imply common behavior:')
for (domain, cls), qty in sorted(candidates.items(), key=lambda p: (-p[1], p[0]))[:opts.limit]:
    print(qty, domain, cls, sep='\t')
