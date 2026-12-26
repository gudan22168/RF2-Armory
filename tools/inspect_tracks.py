"""First-person inspection tracks for RF2. Coordinates use the TaCZ/Bedrock axes.
Author the physical beats below, then bake the transitions so no custom state
machine or interpolation extension is required. Run from the project root.
"""
from pathlib import Path
import json, math, uuid
from scipy.interpolate import PchipInterpolator

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT/'RF2_Armory/assets/rf2'
WORKSHOP = ROOT/'RF2_Workshop'
ZERO = (0,0,0)

def time(t):
    return f'{t:.4f}'.rstrip('0').rstrip('.') or '0'

def handling():
    """Short edits of the pack's own foley. No shot, empty or feed events."""
    import numpy as np
    import soundfile as sf
    from scipy.signal import butter, sosfilt
    folder=ASSETS/'tacz_sounds'
    # Start, stop, low-pass, peak. Skin and hardware stay well below a reload.
    sounds={
        'pistol/grip':('pistol/holster',0,.294,1900,.067),
        'pistol/ease':('pistol/draw',.008,.171,3050,.105),
        'pistol/return':('pistol/reload',1.66,1.935,3800,.185),
        'nicw/check':('nicw/reload',1.317,1.57,2100,.143),
        'nicw/check_gl':('nicw/alt_reload',1.272,1.555,1640,.151),
        'railgun/lift':('railgun/draw',.015,.505,1720,.113),
        'railgun/brace':('railgun/withdraw',.015,.504,1080,.079)
    }
    for name,(src,a,b,top,peak) in sounds.items():
        x,sr=sf.read(folder/(src+'.ogg'))
        x=sosfilt(butter(2,[72,top],fs=sr,btype='bandpass',output='sos'),x[round(sr*a):round(sr*b)])
        for y,seconds in ((x,.009),(x[::-1],.038)):
            n=round(sr*seconds)
            y[:n]*=np.sin(np.linspace(0,np.pi/2,n))**2
        x*=peak/max(1e-5,np.max(np.abs(x)))
        sf.write(folder/(name+'.ogg'),x,sr,format='OGG',subtype='VORBIS')

def foley(a,*sounds):
    a['sound_effects']={time(t):{'effect':'rf2:'+name} for t,name in sounds}

def curve(frames, step=.058):
    ts=[f[0] for f in frames]
    anim=PchipInterpolator(ts,[v for _,v in frames])
    out={}
    for a,b in zip(ts,ts[1:]):
        n=max(1,math.ceil((b-a)/step))
        for i in range(n):
            t=a+(b-a)*i/n
            out[time(t)]=[round(float(x),4) for x in anim(t)]
    out[time(ts[-1])]=list(frames[-1][1])
    return out

def pose(frames):
    return {axis:curve([(t,parts[i]) for t,*parts in frames])
            for i,axis in enumerate(('rotation','position'))}

def clip(frames):
    return dict(animation_length=frames[-1][0],bones={'root':pose(frames)})

def reach(data,idle,points,arm='lefthand'):
    """Offsets in the gun frame. Start and finish on the existing support grip."""
    hand=idle[arm]
    moments=[(0,ZERO,ZERO),*points,(data['animation_length'],ZERO,ZERO)]
    def add(a,b):return [round(x+y,4) for x,y in zip(a,b)]
    track=pose([(t,add(hand['rotation'],rot),add(hand['position'],pos)) for t,rot,pos in moments])
    track['scale']=hand['scale']
    data['bones'][arm]=track

def pistol(idle,empty):
    # Break the support grip, show the marked side, check the slide, then
    # roll past the top plane to the opposite side before re-gripping.
    travel=1.04 if empty else .63
    wait=.14 if empty else 0
    a=clip([
        (0,ZERO,ZERO),(.13,(4,-4,4),(.35,-.43,-.45)),
        (.42,(-12,-49,-8),(2.48,1.92,-1.18)),
        (.63,(-9,-63,-11),(2.8,2.3,-1.5)),
        (.99,(-6,-58,-9),(2.63,2.58,-1.25)),
        (1.28,(-3,-29,9),(3.05,2.95,-1.31)),
        (1.45,(-5,-26,12),(2.88,3.14,-1.22)),
        (1.62+wait,(-4,-25,11),(2.86,3.11,-1.29)),
        (1.70+wait,(-8,-29,9),(3.01,3.26,-1.41)),
        (1.82+wait,(-4,-30,12),(3.09,1.97,-.54)),
        (2.22+wait,(-15,37,23),(5.05,2.38,-1.59)),
        (2.52+wait,(-11,44,16),(5.46,2.11,-1.83)),
        (2.84+wait,(2,9,-3),(.61,.15,-.68)),
        (2.96+wait,(-1,-2,1),(-.1,.08,.04)),(3.1+wait,ZERO,ZERO)])
    reach(a,idle,[
        (.14,ZERO,ZERO),(.62,(-7,12,-9),(2.38,-3.35,-.86)),
        (.94,(-9,9,-12),(2.64,-3.12,-.52)),
        (1.27,(22,40,4),(1.32,2.38,-2.13)),
        (1.45,(22,40,4),(1.32,2.38,-2.13+travel)),
        (1.62+wait,(22,40,4),(1.32,2.38,-2.13+travel)),
        (1.75+wait,(19,37,5),(1.68,2.38,-2.49)),
        (2.1+wait,(-8,8,-8),(2.8,-3.3,-1.15)),
        (2.5+wait,(-6,10,-6),(1.8,-3,-1.06)),(2.92+wait,ZERO,ZERO)])
    a['bones']['slide']={'position':curve([(0,ZERO),(1.27,ZERO),(1.45,(0,0,travel)),
        (1.62+wait,(0,0,travel)),(1.69+wait,ZERO),(1.725+wait,(0,0,.055)),
        (1.78+wait,ZERO),(a['animation_length'],ZERO)])}
    # Recenter the side views from the wider first-person carry position.
    for time,pt in a['bones']['root']['position'].items():
        u=max(0,min(1,(float(time)-.12)/.44,(a['animation_length']-.16-float(time))/.46))
        blend=u*u*(3-2*u)
        for axis,delta in enumerate((1.95,.91,-1.95)):
            pt[axis]=round(pt[axis]+delta*blend,4)
    foley(a,(.13,'pistol/grip'),(1.265,'pistol/ease'),(1.625+wait,'pistol/return'),(2.71+wait,'pistol/grip'))
    return a

def nicw(idle,empty,gl):
    # The rear display is on the upper receiver. Roll the top toward the
    # operator for the launcher, the underside for the rifle. Both counters
    # keep running on TaCZ's parallel tracks throughout.
    angle=17 if gl else -16
    extra=.22 if empty else 0
    a=clip([
        (0,ZERO,ZERO),(.16,(3,-3,3),(.26,-.52,-.63)),
        (.49,(-6,-42,-9),(2.58,1.58,-4.36)),
        (.76,(-6,-58,-5),(3.57,2.07,-5.35)),
        (1.19,(-3,-55,-2),(3.64,2.36,-4.95)),
        (1.52,(-2,-52,angle*.5),(3.41,2.12,-4.47)),
        (1.78+extra,(-1,-50,angle*.64),(3.28,2.26,-4.49)),
        (1.89+extra,(-3,-51,angle*.54),(3.43,2.42,-4.68)),
        (2.06+extra,(-1,-49,angle*.44),(3.42,2.18,-4.84)),
        (2.46+extra,(-8,-31,angle*1.95),(2.23,1.91,-4.96)),
        (2.8+extra,(-7,-24,angle*1.66),(1.8,1.66,-4.7)),
        (3.13+extra,(2,-3,-2),(.22,-.22,-.61)),
        (3.28+extra,(-.9,1,1),(-.06,.09,.03)),(3.44+extra,ZERO,ZERO)])
    # The support hand checks the corresponding magazine base without
    # disturbing the live ammunition or hammer state.
    dz=14.75 if gl else 4.78
    angle=(31,53,-6) if gl else (14,34,-6)
    contact=(25,57,-4) if gl else (12,32,-4)
    height=-1.37 if gl else -.47
    reach(a,idle,[
        (.13,ZERO,ZERO),(.85,(9,24,-3),(.24,-.25,.12)),
        (1.19,(18,36,-5),(1.51,-2.39,dz*.45)),
        (1.48,angle,(1.29,-2.56,dz)),(1.71+extra,angle,(1.22,-2.47,dz)),
        (1.86+extra,contact,(.58,height,dz)),(1.94+extra,contact,(.61,height-.13,dz)),
        (2.09+extra,(16,36,-5),(1.1,-2.41,dz*.78)),(2.46+extra,ZERO,ZERO)])
    reach(a,idle,[(.24,ZERO,ZERO),(.76,(14,8,0),ZERO),
        (1.82+extra,(21,12,-2),ZERO),(2.59+extra,(8,4,0),ZERO),(3.21+extra,ZERO,ZERO)],'righthand')
    foley(a,(.145,'pistol/grip'),(1.77+extra,'nicw/check_gl' if gl else 'nicw/check'),(2.27+extra,'pistol/grip'))
    return a

def rotor_name(side,idx):
    return 'turbine_'+('l' if side>0 else 'r')+str(idx+1)

def rail(idle,empty):
    # First expose the coil, then bring the cell and turbine bank across
    # the centre. Keep the forward hand on the underslung brace.
    a=clip([
        (0,ZERO,ZERO),(.22,(3,-5,3),(.48,-.44,-1.68)),
        (.62,(-8,-39,12),(1.63,1.47,-7.85)),
        (.99,(-6,-68,1),(2.62,2.89,-12.42)),
        (1.26,(-4,-76,-4),(2.59,3.12,-12.91)),
        (1.69,(-1,-77,-3),(2.95,3.49,-12.63)),
        (2.3,(3,-75,1),(3.14,3.63,-12.32)),
        (2.69,(2,-73,5),(3.24,3.52,-12.45)),
        (3.09,(-6,-57,17),(2.79,3.08,-11.18)),
        (3.46,(-8,-34,21),(1.64,2.1,-7.44)),
        (3.87,(2.2,-6,2),(.19,-.21,-1.58)),
        (4.04,(1,1,-1),(-.05,-.13,-.09)),(4.24,ZERO,ZERO)])
    reach(a,idle,[(.19,ZERO,ZERO),(.91,(10,29,-3),(-1.12,-.65,-3.54)),
        (1.8,(16,43,-3),(-1.36,-.69,-4.1)),(2.76,(15,40,-3),(-1.31,-.69,-3.96)),
        (3.46,(6,15,0),(-.67,-.28,-1.45)),(4.03,ZERO,ZERO)])
    reach(a,idle,[(.22,ZERO,ZERO),(.95,(22,3,-1),(-.68,.08,-.15)),
        (2.32,(27,2,-1),(-.84,.09,-.18)),(3.12,(23,4,-1),(-.68,.08,-.15)),
        (3.96,ZERO,ZERO)],'righthand')
    # Each rotor completes one whole turn. A depleted cell only coasts.
    for idx in range(3):
        delay=.13*idx
        spin=[(0,ZERO),(.77+delay,ZERO)]
        for i in range(1,49):
            f=i/48
            # Uniformly sample the speed ramp to keep successive keys well
            # under 180 degrees, including when played via quaternion SLERP.
            degrees=360*(f*f*(3-2*f)) if not empty else 360*(f*f*(3-2*f))**1.65
            spin.append((.77+delay+f*(2.37 if not empty else 3.02),(degrees,0,0)))
        spin.append((a['animation_length'],(360,0,0)))
        for side in (-1,1):
            a['bones'][rotor_name(side,idx)]={'rotation':{time(t):[round(v[0],4),0,0] for t,v in spin}}
    foley(a,(.19,'railgun/lift'),(1.03,'railgun/brace'),(3.43,'pistol/grip'))
    return a

def apply(key,data):
    anim=data['animations']
    idle=anim['static_idle']['bones']
    for empty in (False,True):
        if key=='pistol':track=pistol(idle,empty)
        elif key in ('nicw','nicw_gl'):track=nicw(idle,empty,key=='nicw_gl')
        elif key=='railgun':track=rail(idle,empty)
        else:raise ValueError(key)
        anim['inspect_empty' if empty else 'inspect']=track
    return data

def update_rotors():
    # Split only the six existing rotor decals. Preserve the shrouds and
    # all current UVs and keep the Blockbench hierarchy in sync.
    geo=ASSETS/'geo_models/gun/railgun.json'
    doc=json.loads(geo.read_bytes())
    bones=doc['minecraft:geometry'][0]['bones']
    frame=next(b for b in bones if b['name']=='frame')
    editor=WORKSHOP/'railgun.bbmodel'
    bb=json.loads(editor.read_bytes())
    parent=next(b for b in bb['outliner'][0]['children'] if isinstance(b,dict) and b['name']=='frame')
    for i,z in enumerate((6.468,8.046,9.624)):
        for side in (-1,1):
            name=rotor_name(side,i)
            origin=[side*1.397,5.088,z]
            if not any(b['name']==name for b in bones):
                cube,=[c for c in frame['cubes'] if c.get('pivot')==origin and c['size']==[1.254,1.254,0]]
                frame['cubes'].remove(cube)
                bones.append(dict(name=name,parent='frame',pivot=origin,cubes=[cube]))
            if not any(isinstance(g,dict) and g['name']==name for g in parent['children']):
                pivot=[-origin[0],*origin[1:]]
                obj,=[o for o in bb['elements'] if o['name']=='Turbine | rotor' and o['origin']==pivot]
                parent['children'].remove(obj['uuid'])
                uid=str(uuid.uuid5(uuid.NAMESPACE_URL,'rf2/railgun/'+name))
                parent['children'].append(dict(name=name,origin=pivot,uuid=uid,rotation=[0,0,0],isOpen=False,children=[obj['uuid']]))
    for f,d in ((geo,doc),(editor,bb)):f.write_text(json.dumps(d,ensure_ascii=False,separators=(',',':')),encoding='utf-8')

if __name__=='__main__':
    handling()
    update_rotors()
    for key in ('pistol','nicw','nicw_gl','railgun'):
        path=ASSETS/f'animations/{key}.animation.json'
        data=apply(key,json.loads(path.read_bytes()))
        path.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')

