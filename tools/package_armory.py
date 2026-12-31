"""Package a verified Forge release as the JAR and its installation notes.

The resource pack is embedded in the JAR. Never write a raw gun pack over
a versioned installer. Run the read-only checks before publishing.
"""
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo
import json

from check_armory import run as audit


def main():
    root = Path(__file__).resolve().parents[1]
    info=json.loads((root/'RF2_Armory/assets/rf2/gunpack_info.json').read_text(encoding='utf-8'))
    if info['version']=='1.2.0':
        from field_package import main as package_refits
        return package_refits()
    base='RF2-Armory-'+info['version']
    target=root/(base+'.zip')
    jar=root/(base+'.jar')
    guide=root/(base+'-说明.txt')
    report=root/(base+'-检查报告.md')
    lookup=root/(base+'-速查.html')
    with TemporaryDirectory(dir=root) as tmp:
        candidate=Path(tmp)/target.name
        if audit(Path(tmp)/'audit.json'):
            raise SystemExit('Source and JAR checks failed')
        members={jar.name:jar.read_bytes(),
                 '安装说明.txt':guide.read_text(encoding='utf-8-sig').replace('\n','\r\n').encode('utf-8-sig')}
        members['军械台速查.html']=lookup.read_bytes()
        members['整合包编辑器.html']=(root/(base+'-整合包编辑器.html')).read_bytes()
        members['整合包配置指南.md']=(root/(base+'-配置指南.md')).read_bytes()
        members['检查报告.md']=report.read_bytes()
        if info['version'] in ('1.1.0-beta.1','1.1.0-beta.2','1.1.0-beta.3','1.1.0-beta.5'):
            from field_combat import defaults_toml
            members['README.md']=(root/('README-'+info['version']+'.md')).read_bytes()
            members['rf2-combat.example.toml']=defaults_toml().encode('utf8')
        date=tuple(int(s) for s in info['date'].split('-'))+(0,0,0)
        with ZipFile(candidate,'w') as z:
            for name,content in members.items():
                entry=ZipInfo(name,date)
                entry.create_system=0
                entry.external_attr=0x20
                z.writestr(entry,content,compress_type=ZIP_DEFLATED,compresslevel=9)
        with ZipFile(candidate) as z:
            if z.testzip() or z.namelist()!=list(members) or any(z.read(k)!=v for k,v in members.items()):
                raise ValueError('Installer verification failed')
        candidate.replace(target)
    print(target)


if __name__ == '__main__':
    main()
