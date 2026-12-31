"""Attach the original, unedited Forge framebuffer snapshots to an offline review.
Use --collect with the private test root. With no arguments, reuse the published
assets embedded in this version's page. Only the verified build may supply images.
"""
import argparse
import base64
import json
import re
import struct
from pathlib import Path
from field_refit_check import ROOT, load, write, digest, sha, need, evidence, verify, LOCALES

VERSION=load(ROOT/'RF2_Armory/assets/rf2/gunpack_info.json')['version']
NAME=f'RF2-Armory-{VERSION}'
PAGE=ROOT/(NAME+'-实机验收.html')
REPORT=ROOT/('validation-'+VERSION)
PATTERN='<script id="record" type="application/json">'
SLOTS=(
    ('ward+film','stock short sight third creative install inspect installed second conversion craft switch switched missing'),
    ('compact','install conversion switch'),
    ('handover+jei','same identical half keep'),
    ('loadout+bot+locales','loadout folded remap depleted contact-held'),
    ('panels','angled devices distant dusk far near'),
    ('sightline','mp-hip mp-aim mp-return'),
    ('kit','mp-paired'),
    ('ward+jei','install conversion creative'),
    ('lanes','0116 0138 0166'),
    ('crowd','layout1 layout2 layout3 layout4 layout5'),
)
def shots(smith):
    if VERSION=='1.2.0':
        from field_station_review import shots as ui_shots
        yield from ui_shots()
        return
    for scenario,names in SLOTS:
        for source in names.split():
            key={'compact':'small-','ward+jei':'jei-','lanes':'lane-'}.get(scenario,'')+source
            local=('lanes/' if scenario=='lanes' else '')+source+'.png'
            yield key,scenario,local
    yield 'smith','ward+film',smith
    for locale in sorted(LOCALES):
        for tag in ('install','convert','handover','list'):
            key=tag+'-'+locale
            yield key,'loadout+bot+locales' if tag=='list' else 'pocket+locales',key+'.png'

def frompage(html):
    content=html.split(PATTERN,1)[1].split('</script>',1)[0]
    return json.loads(content)

def inspect(data):
    need(set(data['images'])=={a for a,*b in shots(data['smith'])},'capture coverage')
    photos={}
    for name,scenario,leaf in shots(data['smith']):
        entry=data['images'][name]
        content=base64.b64decode(entry[2],validate=True)
        need(content.startswith(b'\x89PNG\r\n\x1a\n'),'source PNG')
        w,h=struct.unpack('>II',content[16:24])
        dimensions=(w,h)==(800,480) if scenario.startswith('network+') else (w in (960,1280,1600) and h in (720,900))
        need(entry[:2]==[w,h] and dimensions,'size '+name)
        photos[name]=dict(scenario=scenario,frame=leaf,width=w,height=h,sha256=sha(content))
        if name in ('hand-side','observer-stow'):
            alias='observer' if name=='observer-stow' else name
            need(digest(ROOT/'media'/'refits'/(alias+'.png'))==sha(content),'player capture '+name)
        if name in ('rack-bag','exchange'):
            alias='rack' if name=='rack-bag' else 'exchange'
            need(digest(ROOT/'media'/'refits'/(alias+'.png'))==sha(content),'readme capture '+alias)
        if name in ('wall-module','wall-both'):
            alias='guided' if name=='wall-module' else 'stacked'
            need(digest(ROOT/'media'/'refits'/(alias+'.png'))==sha(content),'sight source '+alias)
        if name in ('smith','install','conversion','stock','short','sight','devices'):
            need(digest(ROOT/'media'/'refits'/(name+'.png'))==sha(content),'design source '+name)
    return photos

def interface(data):
    """Compare layout-critical regions in release captures. Keep the original PNG bytes intact."""
    from io import BytesIO
    from PIL import Image
    tests=[]
    def match(left,right,dy,boxes):
        with Image.open(BytesIO(base64.b64decode(data['images'][left][2]))) as a, \
             Image.open(BytesIO(base64.b64decode(data['images'][right][2]))) as b:
            need(a.size==b.size==(1600,900),'common screen size')
            p,q=a.load(),b.load()
            for key,x,y,w,h in boxes:
                diff=sum(p[i,j][:3]!=q[i,j+dy][:3] for j in range(y,y+h) for i in range(x,x+w))
                need(diff==0,(left,right,key,diff))
                tests.append(dict(first=left,other=right,area=key,xywh=[x,y,w,h],offsetY=dy,changedPixels=diff))
    # Native TaCZ rounds the centred Y coordinate one GUI unit differently.
    match('install','smith',3,[
        ('preview-edge',285,168,9,552),('preview-base',285,720,402,9),
        ('preview-controls',300,183,99,30),('scroll-arrow',713,336,288,18),
        ('list-edge',695,312,6,412),('material-edge',1029,306,288,9),
        ('action-edge',1029,633,288,9),('confirm-top',1152,657,144,6)])
    for item in (('install','conversion','installed','switch') if VERSION=='1.2.0' else ('install','conversion')):
        match(item,'jei-'+item,0,[('choices',693,306,330,423),('ingredients',1029,306,288,321),
                                  ('action',1029,633,288,96)])
    return tests

def collect(folder,records,smith):
    runs=records['runs']
    wanted={case for _,case,_ in shots(smith)}
    roots={}
    for directory in sorted(folder.glob('RF2-forge-????????'),key=lambda p:p.stat().st_mtime):
        if not (directory/'solo').is_dir() and not (directory/'viewerB').is_dir():continue
        result=evidence(directory,records['sha256'])
        if result is None:continue
        key,valid,record=result
        if valid and key in wanted and record['phases']==runs[key]['phases']:
            roots[key]=directory/('viewerB' if key.startswith('network+') else 'solo')
    need(set(roots)==wanted,sorted(wanted-set(roots)))
    images={}
    for name,key,leaf in shots(smith):
        file=roots[key]/leaf
        need(file.is_file() and file.resolve().is_relative_to(roots[key].resolve()),name)
        raw=file.read_bytes()
        w,h=struct.unpack('>II',raw[16:24])
        images[name]=[w,h,base64.b64encode(raw).decode('ascii')]
    return images

def summary(result):
    runs=result['runs']
    logs=[t for run in runs.values() for t in run['phases'].values()]
    rows=result['performance']
    link=runs['network+delay80']['phases']
    lag=[]
    for phase in ['dedicated','viewer-bravo']:
        line=next(m for m in link[phase]['log'] if 'DELAYED count=' in m)
        lag.append(float(re.search(r'medianMs=([\d.]+)',line)[1]))
    return dict(version=VERSION,jar=result['sha256'],forge=result['forge'],
        tacz=result['dependencies']['tacz']['version'],logCount=len(logs),
        cases=sorted(runs),local=len([k for k in runs if k.startswith('network')]),
        retries=sum(t.get('timeoutRetries',0) for t in logs),
        reconnect=sum(t.get('extraAttempts',0) for t in logs),
        warnings=sum(t.get('jeiTableWarnings',0) for t in logs),
        earlier=len(result['earlier']),lag=lag,performance=rows,
        csv=base64.b64encode((REPORT/'timings.csv.gz').read_bytes()).decode('ascii'),
        device=next(l[7:] for l in runs['crowd']['phases']['crowd']['log'] if l.startswith('DEVICE ')))

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--collect',type=Path)
    parser.add_argument("--impact-film",type=Path,help="Matched local alpha.7 / 1.2.0 MP4 for --collect")
    parser.add_argument('--smith-frame',help='Optional 0000_02 furniture preview frame in the ward film')
    parser.add_argument('--check',action='store_true')
    args=parser.parse_args()
    records=verify(resources=False)
    if VERSION=='1.2.0':
        from field_station_review import build
        build(args,records)
        return
    data=summary(records)
    if args.collect:
        if args.smith_frame:
            need(re.fullmatch(r'\d{4}_02',args.smith_frame),'preview frame')
        smith='workbench/'+args.smith_frame+'.png' if args.smith_frame else 'smith.png'
        images=collect(args.collect,records,smith)
    else:
        prior=frompage(PAGE.read_text('utf8'))
        need(prior['jar']==data['jar'],'old captures')
        smith,images=prior['smith'],prior['images']
    # Keep the serialization order identical during collection and offline rebuilds.
    data.update(smith=smith,images=images)
    photos=inspect(data)
    template=Path(__file__).with_suffix('.html').read_text('utf8')
    blob=json.dumps(data,ensure_ascii=False,separators=(',',':')).replace('<','\\u003c')
    page=template.replace('@@DATA@@',blob).encode('utf8')
    check=dict(sha256=records['sha256'],html=sha(page),images=photos,interface=interface(data))
    path=REPORT/'screens.json'
    if args.check:
        need(load(path)==check and PAGE.read_bytes()==page,'changed review or evidence')
    else:
        PAGE.write_bytes(page)
        write(path,check)
    print('Validated',len(photos),'frames',len(page),'bytes',PAGE.name)

if __name__=='__main__':
    main()
