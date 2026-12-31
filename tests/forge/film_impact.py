"""Cut matched, silent gameplay from the isolated impact7 and impact witnesses."""
import argparse
import functools
import os
from pathlib import Path
import re
import sys

import av
from PIL import Image, ImageDraw, ImageFont

ROOT=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(ROOT/'tools'))
from field_refit_check import digest, evidence, load, need, write
from field_ui_check import VERSION,PARENT

RES=(1920,1080)
VIEW=(340,92,1260,764)
FONT=Path(os.environ.get("WINDIR","C:/Windows"))/"Fonts"
OLD="#ff9250"
NEW="#5ee4d6"
LIGHT="#f2f4f6"
MUTED="#afbfc6"

@functools.lru_cache(None)
def font(size,heavy,mono):
    return ImageFont.truetype(str(FONT/(("consolab.ttf" if heavy else "consola.ttf") if mono else
                              ("msyhbd.ttc" if heavy else "msyh.ttc"))),size)

def capture(session,old):
    key="impact7" if old else "impact"
    jar=(load(ROOT/("validation-"+PARENT)/"refits.json")["sha256"] if old else
         digest(ROOT/("RF2-Armory-"+VERSION+".jar")))
    match=evidence(session,jar)
    need(match and match[0]==key+"+film" and match[1],key)
    rows=match[2]["phases"][key]["log"]
    paths=sorted((session/"solo/impacts").glob("*.png"),key=lambda f:int(f.stem.split("_")[1]))
    need(f"recorded {len(paths)} game frames" in rows and 156<=len(paths)<=164,"captures")
    impacts=[r for r in rows if r.startswith("IMPACT scene=")]
    need(len(impacts)==2,"two scenes")
    by_no={}
    for i,row in enumerate(impacts):
        hit=re.fullmatch(r"IMPACT scene=(\d) flight=(\d+) bank=(-?\d+) at=\((.+)\) damage=([\d.]+)",row)
        need(hit and int(hit[1])==i and int(hit[2])==((45,44) if old else (7,11))[i] and
             int(hit[3])==((7,6) if old else (-1,6))[i],"flight")
        need(float(hit[5])==0 if old else 18<float(hit[5])<22,"damage")
        # Match each shot on its release tick. Preserve actual client frame order,
        # including duplicate samples, without interpolating world positions.
        zero=min(range(len(paths)),key=lambda n:abs(int(paths[n].stem.split("_")[0])-80*i-17))
        for t in range(12,70):
            f=paths[zero-17+t]
            need(abs(int(f.stem.split("_")[0])-(80*i+t))<=2,"capture drift")
            by_no[80*i+t]=f
    return by_no,dict(sha256=jar,case=key,measurements=impacts,frames={p.name:digest(p) for p in by_no.values()})

def plate(scene,slow,result,damage):
    frame=Image.new("RGB",RES,"#0e1315")
    draw=ImageDraw.Draw(frame)
    def put(x,y,title,size,color=LIGHT,b=True,mono=False,anchor="lm"):
        draw.text((x,y),title,font=font(size,b,mono),fill=color,anchor=anchor)
    for x in (32,50):
        draw.polygon([(x,41),(x+12,41),(x+1,76),(x-11,76)],fill="#ff6938")
    put(83,55,"RF2  ARMORY",34,LIGHT,True,True)
    put(355,55,"/",32,"#718089",False,True)
    put(403,54,"Nano GL   弹跳模式",39)
    put(969,55,"0"+str(scene+1)+"  /  02",28,MUTED,True,True)
    put(1163,54,("正面命中","借墙命中")[scene],41)
    put(1887,56,"0.25× 慢放" if slow else "1× 原速",28,MUTED,False,False,"rm")
    for i,(x,accent) in enumerate(((30,OLD),(970,NEW))):
        draw.rectangle((x,112,x+919,201),fill="#20282b")
        draw.rectangle((x,112,x+919,116),fill=accent)
        put(x+22,155,("旧版","新版")[i],34,accent)
        put(x+896,159,(PARENT,VERSION)[i],29,MUTED,True,True,"rm")
        draw.rectangle((x,874,x+919,983),fill="#1b2326")
        put(x+23,927,("命中后弹开","弹丸穿过目标")[scene] if not i else "命中立即起爆",38,LIGHT)
        put(x+679,925,"目标失血",25,MUTED,False,False,"rm")
        put(x+896,931,(f"{damage[i]:.2f}" if result else "–"),49,accent,True,True,"rm")
    put(32,1028,"原装引信    /    固定射角与初速    /    同一靶位",26,MUTED,False)
    put(1887,1028,"MINECRAFT 1.20.1    +    TaCZ 1.2.0-hotfix",25,MUTED,False,True,"rm")
    return frame

def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument("before",type=Path)
    ap.add_argument("after",type=Path)
    ap.add_argument("movie",type=Path)
    args=ap.parse_args()
    left,a=capture(args.before,True)
    right,b=capture(args.after,False)
    encoded=0
    with av.open(str(args.movie),"w",options={"movflags":"+faststart"}) as output:
        stream=output.add_stream("libx264",rate=30,options={"preset":"fast","crf":"16","threads":"3"})
        stream.width,stream.height=RES
        stream.pix_fmt="yuv420p"
        output.metadata["title"]="RF2 Armory  ·  Nano GL 弹跳模式实测"
        for s in range(2):
            losses=[float(side["measurements"][s].split("damage=")[-1]) for side in (a,b)]
            for t in range(12,70):
                frame=plate(s,t<34,t>=(26,30)[s],losses)
                for x,source in [(30,left),(970,right)]:
                    with Image.open(source[80*s+t]) as im:
                        need(im.size==(1600,900),"game resolution")
                        frame.paste(im.crop(VIEW).convert("RGB"),(x,202))
                repeats=6 if t<34 else 1+(t%2)
                for _ in range(repeats):
                    for packet in stream.encode(av.VideoFrame.from_image(frame)):output.mux(packet)
                    encoded+=1
        for packet in stream.encode():output.mux(packet)
    with av.open(str(args.movie)) as video:
        need(len(video.streams.video)==1 and not video.streams.audio,"one silent track")
        need(sum(1 for f in video.decode(video=0))==encoded==372,"decode")
    proof=dict(version=VERSION,jar=b["sha256"],parent=a["sha256"],frames=encoded,fps=30,seconds=encoded/30,
               viewport=VIEW,old=a,new=b,sha256=digest(args.movie))
    write(ROOT/("validation-"+VERSION)/"impact-film.json",proof)
    print(args.movie.name,encoded,proof["seconds"],proof["sha256"])

if __name__=="__main__":main()
