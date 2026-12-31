"""Assemble the native 30 Hz launcher's comparison capture. No invented frames."""
import argparse, hashlib, re, json
from pathlib import Path
from fractions import Fraction
import av, soundfile
import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT=Path(__file__).resolve().parents[2]
RATE=30
SIZE=(1600,900)
SR=48000
SAMPLES=SR//RATE
SHOTS=[
  (4,'empty','旧版空仓','原弹鼓退出后沿原路返回'),
  (5,'empty','空仓换弹','空鼓落下，左手送入满鼓'),
  (5,'tactical','保留余弹','收起剩下 3 发的旧鼓，只补 3 发'),
  (5,'limited','备弹不足','只剩 2 发备弹，新鼓装入 2 发'),
  (5,'interrupted','切枪打断','换弹中途切走，切回后仍有 2 发'),
]
def digest(file):
    return hashlib.sha256(file.read_bytes()).hexdigest()
def stamp(path,build):
    log=(path/'drums.log').read_text('utf8',errors='ignore')
    expected='1.2.0-alpha.'+str(build)
    fingerprint=json.loads((ROOT/'validation-1.2.0-alpha.5/changes.json').read_text('utf8'))['sha256' if build==5 else 'previous']
    if not (log.startswith('BUILD '+fingerprint) and 'RFTEST PASS' in log and 'RFTEST FAIL' not in log):
        raise ValueError('Unverified capture for '+expected)
    return log

def sources(root,mode,log):
    times=[(int(ms),root/'solo/drums'/(mode+'-'+key+'.png'))
           for key,ms in re.findall(r'RFTEST FRAME '+mode+r' (\d+) (\d+) ',log)]
    if len(times)<75 or not all(f.is_file() for ms,f in times) or max(b[0]-a[0] for a,b in zip(times,times[1:]))>110:
        raise ValueError('Insufficient live captures for '+mode)
    return times

def build(args):
    log4=stamp(args.earlier,4)
    log5=stamp(args.current,5)
    fps=Fraction(1,RATE)
    font=lambda family,px:ImageFont.truetype(str(args.fonts/family),px)
    face=font('msyhbd.ttc',31)
    note=font('msyh.ttc',25)
    mono=font('consolab.ttf',23)
    teal='#48f3e4'
    audio=ROOT/'RF2_Armory/assets/rf2/tacz_sounds/nano_gl/reload.ogg'
    clip,sr=soundfile.read(str(audio),dtype='float32')
    assert sr==SR and len(clip.shape)==1
    track=np.zeros(len(SHOTS)*93*SAMPLES,np.float32)
    proof=[]
    for i,(_,mode,*_) in enumerate(SHOTS):
        wave=clip.copy()
        if mode=='interrupted':
            wave=wave[:round(SR*.78)];wave[-960:]*=np.linspace(1,0,960)
        off=93*SAMPLES*i
        track[off:off+len(wave)]=wave
    output=av.open(str(args.output),mode='w',options={'movflags':'+faststart'})
    output.metadata['title']='RF2 Armory 1.2.0-alpha.5  |  Nano GL 换弹实机对照'
    stream=output.add_stream('libx264',rate=RATE)
    stream.width,stream.height=SIZE
    stream.pix_fmt='yuv420p'
    stream.options={'crf':'16','preset':'fast','threads':'3'}
    audio_stream=output.add_stream('aac',rate=SR)
    audio_stream.layout='mono'
    audio_stream.bit_rate=144000
    for i,(version,mode,title,subtitle) in enumerate(SHOTS):
        frames=sources(args.earlier if version==4 else args.current,mode,log4 if version==4 else log5)
        proof.append({'build':version,'mode':mode,'frames':[]})
        color='#ffaf5b' if version==4 else teal
        tag=f'RF2   /   NANO GL     '+f'1.2.0-ALPHA.{version}'
        banner=Image.new('RGBA',(523,158),(0,0,0,0))
        pen=ImageDraw.Draw(banner)
        pen.polygon([(0,0),(520,0),(520,123),(491,152),(0,152)],fill=(6,13,17,208))
        pen.rectangle((0,0,5,151),fill=color)
        pen.text((25,13),tag,fill=color,font=mono)
        pen.text((24,40),title,fill='white',font=face)
        pen.text((24,93),subtitle,fill='#e1e8e9',font=note)
        for j in range(93):
            ms,f=min(frames,key=lambda pair:abs(pair[0]-(j+.5)*1000/RATE))
            proof[-1]['frames'].append((ms,f.name))
            with Image.open(f) as source:
                assert source.size==SIZE
                picture=source.convert('RGB')
            picture.paste(banner,(28,28),banner)
            d=ImageDraw.Draw(picture)
            for k in range(len(SHOTS)):
                x=54+90*k
                d.rectangle((x,165,x+82,168),fill='#3c5158')
                if k<i:d.rectangle((x,165,x+82,168),fill='#c6d8da')
                if k==i:d.rectangle((x,165,x+round(j*82/92),168),fill=color)
            vf=av.VideoFrame.from_image(picture);vf.pts=i*93+j;vf.time_base=fps
            for packet in stream.encode(vf):output.mux(packet)
            off=(i*93+j)*SAMPLES
            af=av.AudioFrame.from_ndarray(track[None,off:off+SAMPLES].copy(),format='fltp',layout='mono')
            af.sample_rate=SR;af.pts=off;af.time_base=Fraction(1,SR)
            for packet in audio_stream.encode(af):output.mux(packet)
    for s in [stream,audio_stream]:
        for packet in s.encode():output.mux(packet)
    output.close()
    with av.open(str(args.output)) as check:
        assert check.streams.video[0].codec_context.name=='h264'
        assert check.streams.audio[0].codec_context.name=='aac'
        pictures=sum(1 for vf in check.decode(video=0))
        assert pictures==len(SHOTS)*93
    with av.open(str(args.output)) as check:
        arr=np.concatenate([af.to_ndarray().ravel() for af in check.decode(audio=0)])
        assert len(arr)>=len(track)-1024 and np.max(np.abs(arr))<.97
        assert np.corrcoef(arr[:len(track)],track)[0,1]>.95
    print('Verified',pictures,'frames',pictures/RATE,'seconds, including five synced foley excerpts.')
    if args.proof:
        args.proof.write_text(json.dumps(dict(clips=proof,sha256=digest(args.output),ogg=digest(audio),
                               width=SIZE[0],height=SIZE[1],fps=RATE,seconds=pictures/RATE),indent=2),encoding='utf8')
if __name__=='__main__':
    cli=argparse.ArgumentParser()
    for name in ['earlier','current','output']:cli.add_argument(name,type=Path)
    cli.add_argument('--proof',type=Path)
    cli.add_argument('--fonts',type=Path,default=Path('C:/Windows/Fonts'))
    build(cli.parse_args())
