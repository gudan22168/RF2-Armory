"""Assemble a silent 20 fps walkthrough from station --film. No generated frames."""
import argparse
import json
from hashlib import sha256
from pathlib import Path
import sys
import av
from PIL import Image

ROOT=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(ROOT/'tools'))
from field_refit_check import digest, evidence, need, write

# Inclusive tick windows. Cut only between camera positions / operations.
CUTS=[
    ('original',1,31,66),
    ('stock-menu',3,23,55),
    ('recipe',5,11,56),
    ('core',7,134,160),
    ('click',9,1,20),
    ('upgrade',10,1,55),
    ('detail',12,23,60),
    ('unlocked',16,138,170),
    ('refit',31,2,22),
    ('fuse',32,7,46),
    ('module',33,7,46),
    ('crafted',34,7,32),
    ('fit',35,7,32),
    ('installed',36,7,32),
    ('pair',14,24,64)
]

def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument('session',type=Path)
    ap.add_argument('movie',type=Path)
    ap.add_argument('--proof',required=True,type=Path)
    args=ap.parse_args()
    version=json.loads((ROOT/'RF2_Armory/assets/rf2/gunpack_info.json').read_text('utf8'))['version']
    jar=digest(ROOT/f'RF2-Armory-{version}.jar')
    result=evidence(args.session,jar)
    need(result and result[0]=='station+film' and result[1],'station --film, same JAR')
    logs=result[2]['phases']['station']['log']
    need('recorded guide installed on selected launcher' in logs and 'recorded guide paid once and fitted on server' in logs,'actual output fitted')
    frames={}
    for item in sorted((args.session/'solo/workbench').glob('*.png')):
        index,part,age=map(int,item.stem.split('_'))
        need((part,age) not in frames and index==len(frames),'capture sequence')
        frames[part,age]=item
    need('recorded '+str(len(frames))+' game frames' in logs,'all writes completed')
    rate=20
    need(any(x.startswith('PHOTO station-open ') for x in logs),'photographed refit entry')
    proof=dict(version=version,jar=jar,fps=rate,audio=False,sourceFrames=len(frames),cuts=[],
               installation=[s for s in logs if s.startswith(("recorded ","STATION client use","owning a core","live use charged"))],
               restart=next(s for s in result[2]['phases']['restation']['log'] if 'core survived server restart' in s))
    proof['openCapture']=digest(args.session/'solo/station-open.png')
    frameID=0
    with av.open(str(args.movie),'w',options={'movflags':'+faststart'}) as file:
        stream=file.add_stream('libx264',rate=rate,options={'preset':'fast','crf':'15'})
        stream.width=1600
        stream.height=900
        stream.pix_fmt='yuv420p'
        file.metadata['title']='RF2 Armory '+version+' · 改装核心'
        for label,phase,lo,hi in CUTS:
            take=[p for (s,t),p in frames.items() if s==phase and lo<=t<=hi]
            if label=='click' and not take:continue
            need(len(take)>0 and (label=='click' or len(take)==hi-lo+1),label)
            hashes=sha256()
            begin=frameID
            for p in take:
                hashes.update(bytes.fromhex(digest(p)))
                with Image.open(p) as image:
                    need(image.size==(1600,900),p.name)
                    video=av.VideoFrame.from_image(image)
                video.pts=frameID
                for packet in stream.encode(video):file.mux(packet)
                frameID+=1
            proof['cuts'].append(dict(scene=label,first=begin,frames=len(take),
                                      startImage=take[0].name,endImage=take[-1].name,digest=hashes.hexdigest()))
        for packet in stream.encode():file.mux(packet)
    with av.open(str(args.movie)) as check:
        need(not check.streams.audio and len(check.streams.video)==1,'silent stream')
        need(check.streams.video[0].average_rate==rate,'capture frame rate')
        count=0
        for frame in check.decode(video=0):
            need((frame.width,frame.height)==(1600,900) and abs(frame.time-count/rate)<.0005,'timestamps or resolution')
            count+=1
        need(count==frameID,'frame total')
    proof.update(sha256=digest(args.movie),frames=frameID,seconds=frameID/rate)
    write(args.proof,proof)
    print('Verified',frameID,'frames,',frameID/rate,'seconds,',args.movie.stat().st_size,'bytes')
if __name__=='__main__':main()
