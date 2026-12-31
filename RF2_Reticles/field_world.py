"""Bake only moving hardware tracks for held third-person rendering.

TaCZ evaluates the pack's full animation only in first person. Reuse the
actual keyframes here, including the HMG cover and the sniper bolt. The
world view uses TaCZ player animations for the body and hands.
"""
import json,math
from pathlib import Path

NODES={0:'rf2_action',1:'magazine',2:'feed_cover',3:'feed_belt',7:'additional_magazine',8:'rf2_drum_gate'}
GUNS=('assault_rifle','silenced_smg','sniper_rifle','hmg','nano_gl','wasp')

def compile_track(src):
    rows=[]
    for i,name in NODES.items():
        node=src['bones'].get(name,{})
        # Match TaCZ's ModelTranslateListener and writeBedrockRotation.
        # A positive pitch lifts the lid's rear edge at its front pivot.
        for channel,factors in [('position',(1/16,-1/16,1/16)),('rotation',(math.pi/180,)*3)]:
            if channel not in node:continue
            keys=node[channel]
            points=[]
            for time,val in keys.items():
                point=[round(float(time)*1000)]+[round(a*b,6) for a,b in zip(val,factors)]
                if points and point[0]<=points[-1][0]:raise ValueError((time,name,channel))
                if len(points)>=2 and points[-2][1:]==points[-1][1:]==point[1:]:points.pop()
                points.append(point)
            if any(points[0][1:]+points[-1][1:]):raise ValueError('Unbalanced track '+name)
            coords=','.join(str(t)+'f' for point in points for t in point)
            rows.append('new FieldPose.Curve(%d,%s,new float[]{%s})'%(i,str(channel=='rotation').lower(),coords))
    return 'new FieldPose.Curve[]{'+','.join(rows)+'}'

def bake(root:Path,dest:Path):
    parts=['package rf2.reticles;','final class FieldTracks {']
    for gun in GUNS:
        data=json.loads((root/f'RF2_Armory/data/rf2/data/guns/{gun}.json').read_text('utf8'))
        src=json.loads((root/f'RF2_Armory/assets/rf2/animations/{gun}.animation.json').read_text('utf8'))['animations']
        reload=src['reload_tactical']
        empty=src['reload_empty']
        extra=compile_track(empty) if reload!=empty else 'null'
        feed=round(data['reload']['feed']['tactical']*1000)
        duration=round(reload['animation_length']*1000)
        shot=round(src['shoot']['animation_length']*1000)
        parts.append('static FieldPose.Tracks %s(){return new FieldPose.Tracks(%s,%s,%s,%s,%s,%s);}'%(
                     gun,feed,duration,shot,compile_track(reload),compile_track(src['shoot']),extra))
    parts.append('static FieldPose.Tracks lookup(String name){return switch(name){')
    for gun in GUNS:parts.append('case "'+gun+'" -> '+gun+'();')
    parts.append('default -> null;};}}')
    dest.write_text('\n'.join(parts),encoding='utf8')

