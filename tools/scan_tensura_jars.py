"""Read-only static inventory of staged JARs. Does not load classes or prove coverage."""
from pathlib import Path
import argparse
import csv
import json
import re
import tomllib
from zipfile import ZipFile, BadZipFile

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('jars', type=Path, nargs='+', help='JAR folders or exact JARs')
parser.add_argument('--out', type=Path, required=True)
args = parser.parse_args()
args.out.mkdir(parents=True, exist_ok=True)
tags = re.compile(r'data/([^/]+)/tags/manascore_(skill/skills|race/races)/(.+)\.json$')
references = {
    'skill': (b'manascore/skill/', b'tensura/ability/'),
    'race': (b'manascore/race/', b'tensura/race/', b'INameEvolution'),
}
inputs = sorted({jar for item in args.jars for jar in (item.glob('*.jar') if item.is_dir() else (item,))})
with (args.out/'staged-jars.tsv').open('w', encoding='utf8', newline='') as mods, (args.out/'jar-tag-references.tsv').open('w', encoding='utf8', newline='') as ids:
    modrows = csv.writer(mods, delimiter='\t', lineterminator='\n')
    idrows = csv.writer(ids, delimiter='\t', lineterminator='\n')
    modrows.writerow(('jar','declared_mod_ids','declared_versions','skill_reference_classes','race_reference_classes','skill_tags','race_tags','status'))
    idrows.writerow(('jar','tag_namespace','registry','tag','referenced_id','evidence'))
    for jar in inputs:
        mod_ids, versions = [], []
        counts = {'skill':0, 'race':0}
        tag_counts = {'skill':0,'race':0}
        try:
            with ZipFile(jar) as z:
                entries = z.namelist()
                for name in ('META-INF/neoforge.mods.toml','META-INF/mods.toml'):
                    if name in entries:
                        try:
                            blocks = tomllib.loads(z.read(name).decode('utf8')).get('mods', ())
                            for block in blocks:
                                mod_ids.append(block.get('modId', 'unknown'))
                                versions.append(block.get('version', 'unknown'))
                        except (UnicodeError, ValueError, TypeError):
                            mod_ids.append('metadata-unparsed')
                        break
                for name in entries:
                    m = tags.fullmatch(name)
                    if m:
                        ns, registry, tag = m.groups()
                        registry = registry.split('/')[0]
                        tag_counts[registry] += 1
                        try:
                            values = json.loads(z.read(name)).get('values',())
                            for value in values:
                                rid = value.get('id') if isinstance(value,dict) else value
                                if isinstance(rid,str):
                                    idrows.writerow((jar.name,ns,registry,tag,rid,'tag-reference-only'))
                        except (UnicodeError, ValueError, TypeError, AttributeError):
                            pass
                    if name.endswith('.class'):
                        b = z.read(name)
                        for kind, tokens in references.items():
                            counts[kind] += any(token in b for token in tokens)
            status = 'candidate' if any(counts.values()) or any(tag_counts.values()) else 'no-direct-markers'
        except (OSError, BadZipFile, RuntimeError, NotImplementedError):
            status = 'unreadable'
        modrows.writerow((jar.name,','.join(mod_ids),','.join(versions),counts['skill'],counts['race'],
                          tag_counts['skill'],tag_counts['race'],status))
