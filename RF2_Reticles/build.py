"""Compile the Forge extension and embed its matching TaCZ pack. Java 17."""
import argparse
import sys
import json
import io
from PIL import Image
import subprocess
import shutil
import tempfile
from pathlib import Path
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED
from field_world import bake
from spider_mesh import bake as bake_spider
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"tools"))
from field_sights import sprites

def profile_libraries(mc, name):
    """Accept the original split launcher and merged PCL 1.20.1 profiles."""
    if not name or Path(name).name != name:
        raise ValueError("Use a Forge profile name from versions/")
    names=[]
    rows=[]
    version=None
    while name:
        if name in names or Path(name).name != name:
            raise ValueError("Invalid inherited profile "+name)
        names.append(name)
        spec=json.loads((mc/f'versions/{name}/{name}.json').read_text('utf-8-sig'))
        args=spec.get('arguments',{}).get('game',[])
        if version is None and '--fml.forgeVersion' in args:
            version=args[args.index('--fml.forgeVersion')+1]
        rows.extend(spec.get('libraries',[]))
        name=spec.get('inheritsFrom')
    if version is None or not version.startswith('47.'):
        raise ValueError('Select a 1.20.1 Forge 47.x profile')
    # The legacy launcher may store Forge without an explicit inheritsFrom.
    if not any(row['name'].startswith('org.lwjgl:lwjgl:') for row in rows):
        base=mc/'versions/1.20.1/1.20.1.json'
        if base.is_file():
            rows.extend(json.loads(base.read_text('utf-8-sig'))['libraries'])
    return '1.20.1-'+version, rows

def normalize(candidate, dest, date):
    """Make a rebuild independent of file mtimes and directory listing order."""
    stamp=tuple(int(x) for x in date.split('-'))+(0,0,0)
    with ZipFile(candidate) as src, ZipFile(dest,'w') as out:
        for name in sorted(src.namelist()):
            timestamp=stamp
            if name.startswith('packs/rf2_armory/') and not name.endswith('/'):
                # TaCZ 1.2's path-backed exporter compares name, length and mtime.
                # Equal-length same-day edits (e.g. 0.6.0 -> 0.6.1) would be missed
                # with a single midnight stamp. ZIP stores even seconds only.
                slot=1+src.getinfo(name).CRC % 43199
                hour,rem=divmod(2*slot,3600)
                minute,second=divmod(rem,60)
                timestamp=stamp[:3]+(hour,minute,second)
            info=ZipInfo(name,timestamp)
            info.create_system=0
            info.external_attr=0x10 if name.endswith('/') else 0x20
            out.writestr(info,src.read(name),compress_type=ZIP_DEFLATED,compresslevel=9)

def build(mc, tacz, javac, ysm=None, profile='1.20.1-forge-47.4.16', lint=False, jei=None):
    here = Path(__file__).resolve().parent
    root = here.parent
    metadata = json.loads((root/'RF2_Armory/assets/rf2/gunpack_info.json').read_text(encoding='utf8'))
    version = metadata['version']
    lib = mc/'libraries'
    forge, rows = profile_libraries(mc, profile)
    cp = [next((lib/'net/minecraft/client').rglob('client-1.20.1-*-srg.jar')), tacz,
          lib/f'net/minecraftforge/forge/{forge}/forge-{forge}-universal.jar']
    for module in ('fmlcore','javafmllanguage','fmlloader'):
        cp.append(lib/f'net/minecraftforge/{module}/{forge}/{module}-{forge}.jar')
    for row in rows:
        artifact = row.get('downloads', {}).get('artifact', {})
        if artifact and (lib/artifact['path']).is_file():
            cp.append(lib/artifact['path'])
    with tempfile.TemporaryDirectory(dir=root) as temp:
        out = Path(temp)
        # Use a canonical path for the dependency even if TEMP contains a DOS alias.
        local_tacz = out/'tacz.jar'
        shutil.copyfile(tacz, local_tacz)
        cp[1] = local_tacz
        # GunRecoil exposes the spline type from TaCZ's embedded Commons Math.
        # Only put it on javac's path. Forge loads it from TaCZ at runtime.
        with ZipFile(local_tacz) as core:
            math_jar = next(name for name in core.namelist()
                            if name.startswith('META-INF/jarjar/commons-math3-') and name.endswith('.jar'))
            math_path = out/'commons-math3.jar'
            math_path.write_bytes(core.read(math_jar))
            cp.append(math_path)
        if ysm is None:
            ysm = next((p for p in (mc/'versions').glob('*/mods/*.jar') if 'ysm-2.5.2' in p.name.lower()), None)
        if ysm is None:
            raise SystemExit('Pass --ysm with the Yes Steve Model 2.5.2 jar to compile the optional model integration.')
        shutil.copyfile(ysm, out/'ysm.jar')
        cp.append(out/'ysm.jar')
        # The plugin entry point is discovered only when JEI is present at runtime.
        if jei is None:
            jei=next((p for p in (tacz.parent/'jei.jar',*(mc/'versions').glob('*/mods/*jei-1.20.1-forge-15*.jar'))
                      if p.is_file()),None)
        if jei is None:
            raise SystemExit('Pass --jei with the JEI 15.x Forge 1.20.1 jar to compile recipe lookup support.')
        shutil.copyfile(jei,out/'jei.jar')
        cp.append(out/'jei.jar')
        generated=out/'FieldTracks.java'
        bake(root,generated)
        spider=out/"SpiderMesh.java"
        bake_spider(root,spider)
        opts = ['-proc:none','--release','17','-encoding','UTF-8','-classpath',
                ';'.join(p.as_posix() for p in cp),'-d',out.as_posix(),
                generated.as_posix(), spider.as_posix(), *(p.as_posix() for p in sorted((here/'src').rglob('*.java')))]
        if lint:
            opts[:0]=['-Xlint:all,-classfile,-path']
        argfile = out/'args'
        argfile.write_text('\n'.join('"'+v+'"' for v in opts), encoding='utf-8')
        subprocess.run([javac,'-J-Duser.language=en','-J-Dfile.encoding=UTF-8','@'+str(argfile)],check=True)
        # Rasterize lens geometry at build time. No Java2D work in the game loop.
        optics=out/'optics'
        java=Path(shutil.which(javac) or javac).with_name('java.exe')
        rail_zoom=json.loads((root/'RF2_Armory/assets/rf2/display/guns/railgun.json').read_text(encoding='utf8'))['iron_zoom']
        subprocess.run([java,'-Djava.awt.headless=true','-Dfile.encoding=UTF-8',
                        here/'PrecisionArt.java',optics,str(rail_zoom)],check=True)
        mod = root/f'RF2-Armory-{version}.jar'
        candidate=out/'candidate.jar'
        with ZipFile(candidate,'w',ZIP_DEFLATED) as z:
            for path in (here/'resources').rglob('*'):
                if path.is_file(): z.write(path,path.relative_to(here/'resources'))
            for path in out.rglob('*.class'): z.write(path,path.relative_to(out))
            for path,key,height,_ in sprites():
                dest = 'assets/rf2_reticles/textures/reticle/'+path.name
                with Image.open(path) as art:
                    if art.size!=(64,height):
                        raise ValueError(f'Unexpected reticle dimensions: {path.name}')
                    if key=='rail':
                        src=art.convert('RGBA').resize((34,34),Image.Resampling.LANCZOS)
                        sprite=Image.new('RGBA',(64,64))
                        sprite.paste(src,(15,15))
                        buf=io.BytesIO()
                        sprite.save(buf,format='PNG')
                        z.writestr(dest,buf.getvalue())
                    else:
                        z.write(path,dest)
            for path in sorted(optics.rglob('*')):
                if path.is_file():
                    z.write(path,'assets/rf2_reticles/textures/'+path.relative_to(optics).as_posix())
            # Forge and TaCZ now load the HUD and the matching data from one installation.
            z.writestr('packs/rf2_armory/', '')
            pack = root/'RF2_Armory'
            for path in sorted(pack.rglob('*')):
                if path.is_file():
                    z.write(path, 'packs/rf2_armory/'+path.relative_to(pack).as_posix())
            # Authoring projects ship in the source archive only.

        with ZipFile(candidate) as check:
            if check.testzip() or len(check.namelist())!=len(set(check.namelist())):
                raise ValueError('Bad or duplicate JAR entries')
        result=out/'verified.jar'
        normalize(candidate,result,metadata['date'])
        with ZipFile(result) as final:
            if final.testzip() is not None:
                raise ValueError('Normalized JAR failed CRC')
        result.replace(mod)
        print(mod)

if __name__=='__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument('minecraft',type=Path)
    parser.add_argument('tacz',type=Path)
    parser.add_argument('--javac',default='javac')
    parser.add_argument('--ysm',type=Path)
    parser.add_argument('--jei',type=Path)
    parser.add_argument('--profile',default='1.20.1-forge-47.4.16',help='Folder name in .minecraft/versions')
    parser.add_argument('--lint',action='store_true',help='Check source warnings with javac')
    args=parser.parse_args()
    build(args.minecraft,args.tacz,args.javac,args.ysm,args.profile,args.lint,args.jei)
