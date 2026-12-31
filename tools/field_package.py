"""Assemble the local player and source archives from a verified 1.2.0 tree.

Run package_armory.py from the project after building the JAR. Game fixtures,
developer installations, dependencies, credentials and recordings stay outside
the tree. No download, publishing or installation occurs here.
"""
from __future__ import annotations
import argparse
from datetime import date
from pathlib import Path
import re
import subprocess
import sys
from tempfile import TemporaryDirectory
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED

from field_refit_check import ROOT, load, need, sha, verify

FOLDERS = frozenset(('hud', 'RF2_Armory', 'RF2_Reticles', 'RF2_Workshop', 'media',
                     'tests', 'examples', 'tools'))
ROOT_FILES = frozenset(('.gitignore', '.gitattributes', 'LICENSE', 'CHANGELOG.md', 'README.md',
                        'requirements-1.0.0.txt'))
TYPES = frozenset(('.json', '.toml', '.mcmeta', '.bbmodel', '.lua', '.tsv', '.ogg',
                   '.java', '.mf', '.png', '.py', '.cjs', '.html', '.txt', '.md'))
SUMS = 'SHA256SUMS.txt'


def player_members(base, jar):
    files = {jar.name: jar.read_bytes(), 'LICENSE': (ROOT/'LICENSE').read_bytes()}
    def versioned(name):
        return ROOT / (base + '-' + name)
    files['安装说明.txt'] = (versioned('说明.txt').read_text('utf-8-sig')
                             .replace('\n','\r\n').encode('utf-8-sig'))
    notes = (ROOT/'CHANGELOG.md').read_text('utf-8-sig').split('\n# ', 1)[0].rstrip()
    need(notes.startswith('# ' + base.removeprefix('RF2-Armory-') + ' '), 'first release note')
    files['本次更新.md'] = (notes+'\n').encode('utf-8')
    for item in ('实机验收.html', '速查.html', '整合包编辑器.html', '武器设计与改装准则.html',
                 '配置指南.md', '检查报告.md', '异地联机复测单.md'):
        files[item] = versioned(item).read_bytes()
    for name in ('rf2-combat.toml', 'rf2-armory.json'):
        item = 'examples/refits/' + name
        files[item] = (ROOT/item).read_bytes()
    return files


def source_members():
    """Explicit tree boundaries. Skip local builds, cache folders and external files."""
    # Keep historical validation tables and the original comparison PNGs.
    # Generated pages and README snapshots from earlier alphas live with those
    # releases. Bundling them repeatedly adds a full gallery per release.
    active=load(ROOT/'RF2_Armory/assets/rf2/gunpack_info.json')['version']
    for path in sorted(ROOT.iterdir()):
        name = path.name
        if path.is_symlink():
            continue
        previous=re.fullmatch(r'(?:README-(1\.2\.0-alpha\.\d+)\.md|RF2-Armory-(1\.2\.0-alpha\.\d+)-.+\.html)',name)
        if re.fullmatch(r'RF2-Armory-1\.2\.0-alpha\.\d+-.+\.(?:txt|md)', name) and 'alpha' not in active:
            continue
        if previous and active not in previous.groups():
            continue
        if path.is_file() and (name in ROOT_FILES or re.fullmatch(
                r'(?:README-[0-9.\-a-z]+\.md|RF2-Armory-[0-9.\-a-z]+-[^/\\]+\.(?:md|txt|html))',name)):
            yield name, path.read_bytes()
            continue
        known = name in FOLDERS or re.fullmatch(r'validation-[0-9.\-a-z]+', name)
        if not known or not path.is_dir():
            continue
        need(path.resolve() == path, name)
        for child in sorted(path.rglob('*')):
            relative = child.relative_to(ROOT)
            if any(s.startswith('.') or s in ('node_modules','__pycache__','out','build','target')
                   for s in relative.parts):
                continue
            if not child.is_file():
                continue
            need(child.resolve()==child, relative)
            if child.suffix.lower() in TYPES or (name.startswith('validation-') and child.name == 'timings.csv.gz'):
                yield relative.as_posix(), child.read_bytes()


def archive(target, files, timestamp):
    paths = list(files)
    need(len({n.casefold() for n in paths})==len(paths) and SUMS not in paths,'archive aliases')
    for n in paths:
        need(n and not n.startswith('/') and not any(s in ('','.','..') for s in n.split('/'))
             and not re.search(r'[:\\\x00-\x1f]',n), n)
    manifest = ''.join(sha(files[n])+'  '+n+'\n' for n in sorted(paths))
    entries = {**files, SUMS: manifest.encode('utf8')}
    with TemporaryDirectory(dir=target.parent) as tmp:
        candidate = Path(tmp)/target.name
        with ZipFile(candidate,'w') as z:
            for name, content in entries.items():
                entry = ZipInfo(name,timestamp)
                entry.create_system = 0
                entry.external_attr = 0x20
                z.writestr(entry,content,compress_type=ZIP_DEFLATED,compresslevel=9)
        with ZipFile(candidate) as z:
            need(z.namelist()==list(entries),'archive paths')
            for name, content in entries.items():
                need(z.read(name)==content,'archive roundtrip '+name)
        candidate.replace(target)
    print(target.name, len(entries), 'entries', target.stat().st_size, 'bytes', sha(target.read_bytes()))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output', type=Path, default=ROOT, help='Destination folder for the ZIP files')
    parser.add_argument('--source', action='store_true', help='Also write a separate source archive')
    args = parser.parse_args()
    info = load(ROOT/'RF2_Armory/assets/rf2/gunpack_info.json')
    version = info['version']
    base = 'RF2-Armory-' + version
    records = verify(ROOT, version)
    for check in ('field_review.py','field_refit_report.py'):
        subprocess.run([sys.executable,'-B','-X','utf8',str(ROOT/'tools'/check),'--check'],cwd=ROOT,check=True)
    when = date.fromisoformat(info['date'])
    timestamp = when.year,when.month,when.day,0,0,0
    output = args.output.resolve()
    output.mkdir(parents=True, exist_ok=True)
    jar = ROOT/(base+'.jar')
    player = player_members(base,jar)
    need(sha(player[jar.name]) == records['sha256'], 'player JAR')
    archive(output/(base+'.zip'),player,timestamp)
    if args.source:
        source = dict(source_members())
        folder = 'validation-'+version
        for key, digest in load(ROOT/folder/'rebuild.json')['files'].items():
            need(sha(source[key])==digest,'missing checked source '+key)
        for name in ('README.md','tests/forge/README.md','tools/package_armory.py',
                     'tools/field_package.py',folder+'/changes.json',folder+'/stable.json',base+'-实机验收.html'):
            need(name in source,name)
        need(not any(n.lower().endswith(('.jar','.dll','.exe','.class','.zip')) for n in source),'binaries')
        archive(output/(base+'-source.zip'),source,timestamp)


if __name__ == '__main__':
    main()
