"""Extract only the comparison frames and the sanitized legacy probes."""
import argparse
import base64
import struct
from pathlib import Path
from field_refit_check import evidence,sha,need,load,write,ROOT
from field_ui_check import PARENT,spin_data
from field_ui_review import COMPARISONS,FOLDER
from field_review import frompage

def collect(page,rotor,hands):
    old=ROOT/('validation-'+PARENT)
    checks=load(old/'screens.json')
    fingerprint=load(old/'refits.json')['sha256']
    need(sha(page.read_bytes())==checks['html'],'old comparison page')
    sources=frompage(page.read_text('utf8'))['images']
    folder=ROOT/'media/refits'/PARENT
    folder.mkdir(parents=True,exist_ok=True)
    note=dict(sha256=fingerprint,runs={},images={})
    for name,path in [('rotor',rotor),('hands',hands)]:
        key,valid,record=evidence(path,fingerprint)
        need(valid and key==name,'prior '+name)
        note['runs'][name]=record
    frames,triggers=spin_data(note['runs']['rotor']['phases']['rotor']['log'])
    clips={}
    for name,index,delta in [('mid',1,160),('after',1,700),('half',3,700),('last',6,160)]:
        t=triggers[index][0]+delta
        k=min(frames,key=lambda k:abs(frames[k][0]-t))
        need(abs(frames[k][0]-t)<85 and frames[k][1]==index,'old shot '+name)
        clips['rotor-'+name]=('rotor',rotor,'rotor/frame-'+str(k)+'.png')
    view=note['runs']['hands']['phases']['hands']['log']
    hand={int(l.split()[2]):int(l.split()[3]) for l in view if l.startswith('FRAME empty ')}
    for key,ms in [('stow',700),('lift',1300)]:
        k=min(hand,key=lambda k:abs(hand[k]-ms))
        need(abs(hand[k]-ms)<85,'old grip '+key)
        clips['hand-'+key]=('hands',hands,'drums/empty-'+str(k)+'.png')
    for name in COMPARISONS:
        if name in clips:
            run,source,file=clips[name]
            data=(source/'solo'/file).read_bytes()
            w,h=struct.unpack('>II',data[16:24])
            note['images'][name]=dict(scenario=run,frame=file,width=w,height=h,sha256=sha(data))
        else:
            data=base64.b64decode(sources[name][2],validate=True)
            need(sha(data)==checks['images'][name]['sha256'],'legacy image '+name)
        (folder/(name+'.png')).write_bytes(data)
    write(FOLDER/'previous-motion.json',note)
    print('Previous frames',len(COMPARISONS),'including',len(clips),'from legacy replays')

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    for key in ('page','rotor','hands'):parser.add_argument(key,type=Path)
    collect(**vars(parser.parse_args()))
