"""Turn locally captured Forge game frames into one short, silent UI walkthrough. PyAV 12."""
import argparse
from fractions import Fraction
from pathlib import Path
import hashlib
import json

import av
from PIL import Image

ROOT=Path(__file__).resolve().parents[2]
VERSION=json.loads((ROOT/'RF2_Armory/assets/rf2/gunpack_info.json').read_text('utf8'))['version']
BASE='RF2-Armory-'+VERSION

def require(value,why):
    if not value:raise ValueError(why)
def proof(d,name):
    test=(d/(name+'.log')).read_text('utf8',errors='replace')
    digest=hashlib.sha256((ROOT/(BASE+'.jar')).read_bytes()).hexdigest()
    require(test.startswith('BUILD '+digest+'\n') and 'RFTEST PASS' in test and 'RFTEST FAIL' not in test,'incomplete '+name)
    return d/'solo'
def timecode(i):
    sec,ms=divmod(i*50,1000)
    m,s=divmod(sec,60)
    return f'00:{m:02d}:{s:02d},{ms:03d}'
def movie(ward,lanes,out):
    w=proof(ward,'ward')/'workbench'
    b=proof(lanes,'lanes')/'lanes'
    grouped={i:[] for i in range(1,17)}
    for path in sorted(w.glob('*.png')):
        num,step=map(int,path.stem.split('_'))
        grouped[step].append(path)
    require(all(grouped.values()),'missing game phases')
    print('stage frame counts',[(k,len(v)) for k,v in grouped.items()])
    # Each recorded client tick corresponds to 1/20 s. If a renderer was late,
    # hold the previous real frame. Do not interpolate the trajectories.
    take={int(p.stem):p for p in b.glob('*.png')}
    require(len(take)>=109 and min(take)<=85 and max(take)>=199,'too many missing lane frames')
    match=[]
    for tick in range(90,200):
        if tick in take or not match:match.append(take[max(t for t in take if t<=tick)])
        else:match.append(match[-1])
    def group(x,y=None):
        return [f for k in range(x,(y or x)+1) for f in grouped[k]]
    scenes=[
        ('RF2 军械库　｜　独立创造标签页',group(1)),
        ('原装 Nano GL　｜　从军械台进入改装',group(2,3)),
        ('制作一只可拆卸的短延时引信',group(4,5)),
        ('拖动预览检查枪背小窗，确认安装',group(6,8)),
        ('批量改造定时型炸药包，按需换挂',group(9,13)),
        ('短延时提示与举枪视野',group(14,16)),
        ('同一初速向下 45°　｜　上方原装，下方短延时',match),
    ]
    path=out/(BASE+'-改装实机.mp4')
    out.mkdir(exist_ok=True,parents=True)
    i=0;sub=[]
    with av.open(str(path),'w',options={'movflags':'+faststart'}) as container:
        track=container.add_stream('libx264',rate=20)
        track.width=1600;track.height=900;track.pix_fmt='yuv420p'
        track.options={'crf':'15','preset':'fast','threads':'4'}
        for idx,(title,frames) in enumerate(scenes,1):
            sub.extend([str(idx),timecode(i)+' --> '+timecode(i+len(frames)),title,''])
            for f in frames:
                with Image.open(f) as im:
                    require(im.size==(1600,900),f)
                    frame=av.VideoFrame.from_image(im.convert('RGB'))
                frame.pts=i;frame.time_base=Fraction(1,20);i+=1
                for packet in track.encode(frame):container.mux(packet)
        for packet in track.encode():container.mux(packet)
    path.with_suffix('.srt').write_text('\n'.join(sub),encoding='utf-8-sig')
    with av.open(str(path)) as check:
        require(len(check.streams)==1 and len(check.streams.video)==1,'silent demonstration expected')
        for n,frame in enumerate(check.decode(video=0)):
            require(frame.pts*frame.time_base==Fraction(n,20),'timestamp')
        require(n+1==i,'frame count')
    print('Verified',path.name,i,'frames',i/20,'seconds',path.stat().st_size,'bytes')

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    for key in ('ward','lanes','out'):parser.add_argument(key,type=Path)
    movie(**vars(parser.parse_args()))
