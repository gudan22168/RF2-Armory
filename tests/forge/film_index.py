"""Cut native 30 Hz RF2 captures with their own timestamps. Requires PyAV, Pillow, numpy, soundfile."""
import argparse, hashlib, json, re
from pathlib import Path
from fractions import Fraction
import av, soundfile
import numpy as np
from PIL import Image, ImageDraw, ImageFont
ROOT=Path(__file__).resolve().parents[2]
SIZE=(1600,900)
RATE=30
SR=48000
SAMPLES=SR//RATE
CYAN='#54f1dc'
AMBER='#ffb863'
INK='#111619'
WHITE='#f4f5f3'
GRAY='#b1c1c3'
def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

class Source:
    def __init__(self,where,key,build):
        self.root=where/'solo'
        self.key=key
        self.build=build
        self.log=(where/(key+'.log')).read_text('utf8',errors='ignore')
        hashes=json.loads((ROOT/'validation-1.2.0-alpha.6/changes.json').read_text('utf8'))
        fp=hashes['sha256' if build==6 else 'previous']
        assert self.log.startswith('BUILD '+fp) and 'RFTEST PASS' in self.log and 'RFTEST FAIL' not in self.log
        self.shots=[int(t) for t in re.findall(r'RFTEST TRIGGER \d+ ms=(\d+) loaded=',self.log)]
        self.times={}
        if key=='hands':
            for mode in ['empty','limited']:
                self.times[mode]=[(int(t),self.root/'drums'/(mode+'-'+k+'.png')) for k,t in
                                  re.findall('RFTEST FRAME '+mode+r' (\d+) (\d+) ',self.log)]
        if key=='rotor':
            self.times['spin']=[(int(t),self.root/'rotor'/('frame-'+k+'.png')) for k,t in
                                re.findall(r'RFTEST SPIN (\d+) (\d+) ',self.log)]
            self.reload=int(re.search(r'RFTEST RELOAD rotor (\d+)',self.log)[1])
        if key=='rack':
            for m in ['hotbar','bag']:self.times[m]=[(0,self.root/('rack-'+m+'.png'))]
    def get(self,mode,ms,refs):
        t,f=min(self.times[mode],key=lambda pair:abs(pair[0]-ms))
        assert abs(ms-t)<83,(mode,t,ms)
        with Image.open(f) as src:
            assert src.size==SIZE
            im=src.convert('RGB')
        refs.append((self.build,t,f.name))
        return im

def build(args):
    old=Source(args.oldhands,'hands',5)
    hand=Source(args.hands,'hands',6)
    ysm=Source(args.ysm,'hands',6)
    prev=Source(args.oldspin,'rotor',5)
    cur=Source(args.spin,'rotor',6)
    rack=Source(args.rack,'rack',6)
    font=lambda family,px:ImageFont.truetype(str(args.fonts/family),px)
    title=font('msyhbd.ttc',38)
    bold=font('msyhbd.ttc',30)
    note=font('msyh.ttc',24)
    mono=font('consolab.ttf',25)
    sm=font('consolab.ttf',21)
    segments=[('compare',93),('left',93),('ysm',93),('slow',141),('six',264),('refill',99),('rack',102)]
    count=sum(n for _,n in segments)
    folder=ROOT/'RF2_Armory/assets/rf2/tacz_sounds/nano_gl'
    sounds={};ogg={}
    for name in ['fire','reload']:
        path=folder/(name+'.ogg')
        wave,sr=soundfile.read(str(path),dtype='float32')
        assert sr==SR and wave.ndim==1
        sounds[name]=wave
        ogg[name]=digest(path)
    track=np.zeros(count*SAMPLES,np.float32)
    events=[];proof=[];pos=0
    def sync(name,ms,volume=1.0):
        off=pos*SAMPLES+round(ms*SR/1000)
        a=sounds[name]
        track[off:off+len(a)]+=a*volume
        events.append([name,off])
    out=av.open(str(args.output),mode='w',options={'movflags':'+faststart'})
    out.metadata['title']='RF2 Armory 1.2.0-alpha.6  |  Nano GL 弹鼓实机对照'
    video=out.add_stream('libx264',rate=RATE)
    video.width,video.height=SIZE
    video.pix_fmt='yuv420p'
    video.options={'crf':'16','preset':'fast','threads':'3'}
    sound=out.add_stream('aac',rate=SR);sound.layout='mono';sound.bit_rate=144000
    # One continuous firing interval on each side. Align on the fourth trigger, no invented frames.
    for scene,total in segments:
        proof.append({'scene':scene,'start':pos,'frames':[]})
        if scene in ('compare','left','ysm'):sync('reload',0)
        if scene=='slow':
            for t in prev.shots[3:5]:sync('fire',(t-prev.shots[3]+405)*2,.73)
        if scene=='six':
            for t in cur.shots[:6]:sync('fire',t)
        if scene=='refill':sync('reload',180)
        for n in range(total):
            ms=(n+.5)*1000/RATE
            refs=[]
            if scene in ('compare','slow'):
                first=scene=='compare'
                picture=Image.new('RGB',SIZE,INK)
                draw=ImageDraw.Draw(picture)
                draw.text((35,25),'RF2  /  NANO GL',font=mono,fill=CYAN)
                draw.text((35,62),'第三人称换弹' if first else '弹鼓内部 · 第四发至第五发',font=title,fill=WHITE)
                draw.text((1565,67),'实速  /  同一机位' if first else '半速  /  局部放大',anchor='ra',font=note,fill=GRAY)
                for side,source in enumerate((old,hand) if first else (prev,cur)):
                    x=34+778*side
                    col=CYAN if side else AMBER
                    if first:
                        tile=source.get('empty',ms,refs).crop((108,0,1323,900))
                        desc=('双手停在握枪姿势','左手接住弹鼓，换好后推回锁紧')[side]
                    else:
                        tile=source.get('spin',source.shots[3]-405+ms*.5,refs).crop((1121,571,1565,900))
                        desc=('原位逐颗消失','内鼓每发转动 60°，外壳不转')[side]
                    picture.paste(tile.resize((754,558),Image.Resampling.LANCZOS),(x,166))
                    draw.rectangle((x,161,x+753,165),fill=col)
                    draw.text((x,745),'1.2.0-ALPHA.'+str(source.build),font=mono,fill=col)
                    draw.text((x,777),desc,font=bold,fill=WHITE)
                draw.text((34,847),'Forge 47.4.29    /    TaCZ 1.2.0-hotfix',fill=GRAY,font=sm)
                draw.text((1566,839),'模组原音效后期同步',font=note,fill=GRAY,anchor='ra')
            else:
                if scene in ('left','ysm'):
                    picture=(ysm if scene=='ysm' else hand).get('limited',ms,refs)
                    label,desc=('原版角色','左手取放弹鼓') if scene=='left' else ('YSM  2.5.2','使用模型的左手挂点')
                if scene=='six':
                    picture=cur.get('spin',ms,refs)
                    label,desc='六发实射','左下角放大内鼓'
                    tile=picture.crop((1111,571,1555,900)).resize((590,437),Image.Resampling.LANCZOS)
                    d=ImageDraw.Draw(picture)
                    d.rectangle((30,425,625,867),outline=CYAN,width=3)
                    picture.paste(tile,(33,428))
                if scene=='refill':
                    picture=cur.get('spin',cur.reload-180+ms,refs)
                    label,desc='只剩三发备弹','空仓换弹'
                if scene=='rack':
                    picture=rack.get('hotbar' if n<51 else 'bag',0,refs)
                    label,desc='选择同名枪','快捷栏' if n<51 else '背包'
                panel=Image.new('RGBA',(372,111),(0,0,0,0))
                d=ImageDraw.Draw(panel)
                d.polygon([(0,0),(370,0),(370,87),(348,109),(0,109)],fill=(12,18,20,215))
                d.rectangle((0,0,5,109),fill=CYAN)
                d.text((22,10),label,font=bold,fill=WHITE)
                d.text((23,58),desc,font=note,fill=CYAN)
                picture.paste(panel,(29,27),panel)
            proof[-1]['frames'].append(refs)
            vf=av.VideoFrame.from_image(picture);vf.pts=pos+n;vf.time_base=Fraction(1,RATE)
            for pkt in video.encode(vf):out.mux(pkt)
        pos+=total
    track*=min(1.,.81/max(.001,float(np.max(abs(track)))))
    for off in range(0,len(track),SAMPLES):
        af=av.AudioFrame.from_ndarray(track[None,off:off+SAMPLES].copy(),format='fltp',layout='mono')
        af.sample_rate=SR;af.pts=off;af.time_base=Fraction(1,SR)
        for pkt in sound.encode(af):out.mux(pkt)
    for s in [video,sound]:
        for pkt in s.encode():out.mux(pkt)
    out.close()
    with av.open(str(args.output)) as check:
        assert check.streams.video[0].codec_context.name=='h264'
        assert check.streams.audio[0].codec_context.name=='aac'
        times=[float(vf.time) for vf in check.decode(video=0)]
        assert len(times)==count and all(abs(t-i/RATE)<.0001 for i,t in enumerate(times))
    with av.open(str(args.output)) as check:
        arr=np.concatenate([af.to_ndarray().ravel() for af in check.decode(audio=0)])
        peak=float(np.max(np.abs(arr)))
        corr=float(np.corrcoef(arr[:len(track)],track)[0,1])
        assert len(arr)>=len(track)-1024 and peak<.97 and corr>.95,(len(arr),peak,corr)
    print('Verified',count,'frames,',count/RATE,'seconds;',len(events),'synced clips, peak',peak,'correlation',corr)
    args.proof.write_text(json.dumps(dict(clips=proof,sha256=digest(args.output),ogg=ogg,events=events,
                          width=SIZE[0],height=SIZE[1],fps=RATE,seconds=count/RATE,peak=peak,corr=corr),
                          ensure_ascii=False,indent=1),encoding='utf8')
if __name__=='__main__':
    cli=argparse.ArgumentParser()
    for name in ['oldhands','hands','ysm','oldspin','spin','rack','output']:cli.add_argument(name,type=Path)
    cli.add_argument('--proof',type=Path,required=True)
    cli.add_argument('--fonts',type=Path,default=Path('C:/Windows/Fonts'))
    build(cli.parse_args())
