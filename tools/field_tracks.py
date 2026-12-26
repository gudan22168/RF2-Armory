"""Individual rigid motion tracks. Times in seconds, aligned to isolated project foley."""
from copy import deepcopy
from field_rig import IDS, ASSETS, read, write, BONE
from field_pack import specs
from inspect_tracks import ZERO as Z,curve,clip,reach,foley

SUPPORT=[
    ([7.21,-18.59,-8.90],[-68,-165,-7]),
    ([7.19,-18.81,-5.78],[-72,-165,-9]),
    ([7.19,-18.79,-9.12],[-68,-164,-7]),
    ([9.64,-17.48,-7.74],[-63,-150,-34]),
    ([7.93,-18.84,-9.67],[-67,-162,-13]),
    ([9.14,-18.08,-5.29],[-59,-153,-29])]

def shot(i,idle,detail):
    # Small, quick cycle on the SMG; a slower recovery on shoulder weapons.
    deg=[2.37,1.56,6.86,2.94,4.74,6.3][i]
    push=[.58,.35,1.24,.63,.83,1.2][i]
    dt=[.148,.091,.37,.138,.319,.44][i]
    anim=clip([(0,Z,Z),(dt*.22,(-deg,.115,-.19*deg),(0,.07,push)),
        (dt*.46,(-deg*.55,-.09,-deg*.05),(0,-.03,push*.41)),
        (dt*.82,(deg*.049,0,.07),(0,-.044,-.017)),(dt,Z,Z)])
    if i==2:
        anim=clip([(0,Z,Z),(.054,(-7.3,.2,-1.4),(0,.124,1.36)),(.21,(-2.44,1.1,-.71),(.18,-.11,.35)),
            (.42,(-5.2,-7,-12),(.42,.56,-.55)),(.74,(-8.73,-12,-19.4),(.91,1.41,-1.91)),
            (1.05,(-7.11,-11,-17),(.96,1.24,-1.76)),(1.32,(-3.5,-5,-8),(.24,.29,-.91)),
            (1.56,(.6,0,.5),(.01,-.2,0)),(1.72,Z,Z)])
        anim['bones'][BONE]=dict(position=curve([(0,Z),(.47,Z),(.697,(0,0,2.01)),
              (.863,(0,0,2.01)),(1.015,(0,0,-.026)),(1.13,Z)]))
        # In the TaCZ default machine shoot is ADDITIVE. Supply deltas, not a
        # second copy of static_idle. Reload and inspect are absolute tracks.
        reach(anim,{'lefthand':dict(rotation=Z,position=Z,scale=[1,1,1])},
              [(.24,Z,Z),(.47,(17,3,8),(.86,2.05,8.53)),
               (.69,(24,0,11),(.81,1.91,10.49)),(.86,(23,-1,12),(.77,1.92,10.39)),
               (1.05,(19,1,8),(.78,2.08,8.63)),(1.33,(9,0,5),(.89,.84,3.46)),(1.51,Z,Z)])
        del anim['bones']['lefthand']['scale']
        if detail:foley(anim,(.5,'pistol/grip'),(1.0,'pistol/return'))
    else:
        travel=[1.24,1.08,0,.47,.92,.41][i]
        anim['bones'][BONE]={'position':curve([(0,Z),(dt*.29,(0,0,travel)),(dt*.48,(0,0,travel*.85)),
              (dt*.89,(0,0,-.025)),(dt,Z)],.012)}
        if i==3:
            anim['bones']['feed_belt']=dict(position=curve([(0,Z),(.027,(-.32,.18,-.025)),
                    (.057,(-.23,.08,.04)),(.087,(.04,-.116,.03)),(.132,Z)],.011))
        if i==4:
            anim['bones']['magazine']=dict(rotation=curve([(0,Z),(.088,(0,0,8)),
                    (.176,(0,0,10)),(.301,Z)],.022))
    if detail and i==2:
        anim['bones'][BONE]['rotation']=curve([(0,Z),(.383,Z),(.533,(0,0,-15)),
            (.889,(0,0,-15)),(1.057,Z),(1.72,Z)],.043)
    return anim

def reloading(i,idle,detail):
    cfg=specs[i]
    end=cfg.duration
    # Draw a different path for a rear feed, a curved magazine and the bottom cassettes.
    if i==3:
        return belt(idle,end,detail)
    out=[(.8,-8.45,-.7),(1.41,-7.81,1.99),(1.05,-7.4,-1.41),None,(3.53,-7.6,.33),(.79,-8.8,1.01)][i]
    at=[(.23,-1.27,5.15),(.67,-.99,10.03),(.29,-1.46,6.68),None,(.95,-.77,4.70),(.07,-1.64,2.79)][i]
    toss=[(.34,.59,.83,1.12,1.57,.87),(.52,.75,1.08,1.34,1.79,.79),(.36,.63,.92,1.23,1.64,.72),
        None,(.35,.64,.92,1.22,1.68,.85),(.48,.81,1.12,1.44,1.78,.91)][i]
    latch,off,low,fresh,slot,mid=toss
    feed=cfg.feed
    angles=[(-7,-9,-14),(-16,-13,-26),(-10,-14,-21),None,(-6,-16,-24),(13,16,37)][i]
    shift=[(.56,.91,-1.38),(1.13,1.09,-2.41),(.94,.92,-2.12),None,(1.52,1.32,-2.28),(-1.46,-1.54,-3.14)][i]
    def times(v,f):return [round(a*f,4) for a in v]
    root=clip([(0,Z,Z),(.15,(2,-1,2),(.12,-.33,-.44)),(latch,times(angles,.61),times(shift,.63)),
        (off,angles,shift),(low,times(angles,1.09),times(shift,.97)),(fresh,times(angles,.96),times(shift,1.05)),
        (slot,times(angles,.94),times(shift,1.06)),(feed-.056,times(angles,.81),times(shift,.94)),
        (feed+.049,times(angles,.97),times(shift,.86)),(end-.38,times(angles,.67),times(shift,.59)),
        (end-.127,(1.21,.47,.91),(.09,-.16,.14)),(end,Z,Z)])
    e1,e2=times(out,.36),times(out,.4)
    if i==4:e1,e2=(3.24,-1.44,0),(2.81,-1.24,.16)
    mag=[(latch,Z),(off,e1),(low,out),(fresh,times(out,.95)),(slot,e2),(feed-.065,(0,-.42,0)),(feed,Z)]
    root['bones']['magazine']=dict(position=curve([(0,Z),*mag,(end,Z)]))
    if i in (0,4,5):
        spin=[(7,-4,-6),None,None,None,(2,-9,-38),(-11,4,9)][i]
        root['bones']['magazine']['rotation']=curve([(0,Z),(latch,Z),(off,times(spin,.24)),(low,spin),
                    (fresh,times(spin,.85)),(slot,times(spin,.15)),(feed-.07,Z),(end,Z)])
    def add(a,b):return [round(x+y,4) for x,y in zip(a,b)]
    points=[(latch*.52,(-3,3,7),(2.04,-.72,at[2]*.45))]+[
          (t,(-9,9,14),add(at,p)) for t,p in mag]
    if i<=2:
        pull=feed+[.52,.52,.58][i]
        catch=[(1.13,2.25,5.46),(1.42,1.976,1.61),(.86,2.45,7.24)][i]
        length=[1.38,1.24,1.72][i]
        points+=[(pull-.19,(-12,7,8),catch),(pull,(-8,7,11),add(catch,(0,0,length))),
                (pull+.14,(-6,11,7),add(catch,(.32,-.15,.14)))]
        root['bones'][BONE]=dict(position=curve([(0,Z),(pull-.19,Z),(pull,(0,0,length)),
              (pull+.076,(0,0,-.05)),(pull+.15,Z),(end,Z)],.042))
    else:
        points+=[(feed+.14,(-6,10,8),add(at,(.35,.37,0)))]
    points.append((end-.109,Z,Z))
    reach(root,idle,points)
    if detail:
        if i==1:
            # Pull the rear magazine down, then reach *forward* to the long charging slide.
            lift=2.47
            reach(root,idle,[(.16,(-2,-5,9),(1.55,-.61,.16)),(.43,(-12,-12,11),(.64,-.67,8.37)),
                (.59,(-14,-13,7),(.63,-1.4,10)),(.89,(-12,4,10),(1.58,-5.53,11.19)),
                (1.14,(-8,6,11),(1.61,-7.12,11.77)),(1.49,(-9,-7,11),(1.7,-5.41,10.88)),
                (1.86,(-7,-21,9),(.85,-2.11,10.26)),(2.05,(-8,-9,7),(.74,-1.11,9.81)),
                (lift-.18,(-8,-8,11),(1.596,2.579,1.47)),(lift,(-7,-11,9),(1.624,2.464,2.611)),
                (lift+.162,(-5,-4,6),(.86,1.27,.96)),(2.861,Z,Z)])
        if i==2:
            root['bones'][BONE]['rotation']=curve([(0,Z),(2.077,Z),(2.271,(0,0,-12)),
               (2.505,(0,0,-12)),(2.681,Z),(end,Z)])
        if i==4:
            root['bones']['magazine']['rotation']=curve([(0,Z),(.318,Z),(.597,(0,0,-24)),
               (1.047,(8,-13,-57)),(1.44,(3,-6,-39)),(1.77,(0,0,-20)),(2.005,(0,0,1.32)),(2.13,Z),(end,Z)])
        if i==5:
            root['bones']['root']=clip([(0,Z,Z),(.19,(3,1,4),(.32,-.16,.25)),
               (.44,(15,6,23),(.91,-.84,-.67)),(.78,(28,9,49),(.67,-4.21,-1.12)),
               (1.12,(38,6,64),(-.87,-9.44,-2.44)),(1.59,(36,7,61),(-1.43,-10.23,-2.11)),
               (1.91,(32,6,59),(-1.07,-9.61,-2.19)),(2.152,(16,10,39),(.58,-4.19,-.91)),
               (2.531,(-2,1,5),(.167,.335,-.45)),(2.719,(1.1,0,-1),(.034,-.12,.29)),(end,Z,Z)])['bones']['root']
        if i==0:
            root['bones']['magazine']['rotation']=curve([(0,Z),(.31,Z),(.661,(-9,-2,-2)),
                 (1.02,(-16,3,-11)),(1.29,(-14,2,-4)),(1.75,(-3,0,0)),(1.856,Z),(end,Z)])
    return root

def belt(idle,end,detail):
    a=clip([(0,Z,Z),(.25,(4,-6,-9),(.31,-.58,-1.56)),(.61,(-7,-14,-14),(1.06,.29,-2.27)),
        (1.11,(-6,-18,-16),(1.41,.68,-2.46)),(1.83,(-5,-16,-14),(1.35,.81,-2.57)),
        (2.47,(-8,-14,-17),(1.44,1.10,-2.07)),(2.96,(-7,-11,-16),(1.24,.65,-2.39)),
        (3.34,(-6,-9,-14),(1.16,.68,-2.46)),(3.77,(-3,-8,-8),(.43,-.15,-1.16)),
        (4.17,(3,1,2),(.03,-.34,.11)),(end,Z,Z)])
    a['bones']['feed_cover']=dict(rotation=curve([(0,Z),(.3,Z),(.67,(-92,0,0)),(.81,(-86,0,0)),
        (3.29,(-86,0,0)),(3.63,Z),(3.688,(-2,0,0)),(3.76,Z),(end,Z)]))
    a['bones']['magazine']=dict(position=curve([(0,Z),(.82,Z),(1.08,(.64,-2.38,.23)),
        (1.49,(1.36,-7.52,1.14)),(2,(1.71,-7.55,.42)),(2.31,(.58,-2.74,.15)),(2.48,Z),(end,Z)]))
    a['bones']['feed_belt']=dict(rotation=curve([(0,Z),(.68,Z),(.94,(0,0,21)),(1.41,(0,0,34)),
         (2.53,(0,0,23)),(2.86,(0,0,-13)),(3.145,Z),(end,Z)]))
    a['bones'][BONE]=dict(position=curve([(0,Z),(3.81,Z),(4.01,(0,0,.45)),(4.12,Z),(end,Z)]))
    reach(a,idle,[(.26,(-7,13,12),(-1.47,1.81,7.3)),(.57,(27,-1,11),(-1.447,5.48,4.28)),
        (.79,(18,-2,9),(-1.79,2.33,4.86)),(1.1,(6,13,-8),(-1.25,-4.08,4.58)),
        (1.5,(6,15,-4),(-1.09,-9.03,5.11)),(1.98,(8,15,0),(-.88,-8.83,4.87)),
        (2.46,(4,9,3),(-1.35,-2,4.6)),(2.63,(11,-2,7),(-1.41,.45,5.34)),
        (2.91,(17,1,5),(-1.98,2.59,5.45)),(3.11,(15,6,11),(-2.58,1.62,6.39)),
        (3.34,(32,5,8),(-2.927,5.756,3.935)),(3.62,(21,-3,9),(-2.687,2.26,7.16)),
        (4.09,(-6,9,-8),(-.65,.27,.68)),(4.36,Z,Z)])
    if detail:
        a['bones']['feed_cover']['rotation']=curve([(0,Z),(.312,Z),(.647,(92,0,0)),(.786,(86,0,0)),
                 (3.313,(86,0,0)),(3.578,(7,0,0)),(3.646,Z),(3.706,(2.29,0,0)),(3.802,Z),(end,Z)])
    return a

def build(i,detail=False):
    k=IDS[i]
    base=read(ASSETS/'animations/shotgun.animation.json')['animations']
    a=dict(static_idle=deepcopy(base['static_idle']))
    hands=a['static_idle']['bones']
    pos,rot=SUPPORT[i]
    if detail:
        pos,rot=[
            ([7.54,-17.864,-9.74],[-66,-163,-7]),
            ([7.81,-18.45,-6.31],[-67,-161,-10]),
            ([7.46,-18.199,-9.63],[-66,-162,-11]),
            ([10.47,-16.73,-7.52],[-71,-146,-17]),
            ([7.78,-18.72,-10.37],[-66,-160,-13]),
            ([10.37,-17.28,-5.37],[-57,-148,-14])][i]
    hands['lefthand'].update(position=pos,rotation=rot)
    if i==1:hands['righthand']['position']=[-6.97,-18.31,.62]
    if i==2:hands['righthand'].update(position=[-6.88,-17.92,2.36],rotation=[-71,161,3])
    if i==4:hands['righthand'].update(position=[-6.641,-17.819,1.826],rotation=[-71,161,6])
    if i==5:hands['righthand']['position']=[-6.88,-18.17,2.42]
    t=specs[i].weight*.026+.264
    a['draw']=clip([(0,(23,-8,16),(.41,-3.47,1.47)),(t*.54,(3,-4,5),(.66,-1.12,.24)),
              (t*.81,(-1,.3,-.9),(.04,.17,-.07)),(round(t,3),Z,Z)])
    a['put_away']=clip([(0,Z,Z),(.12,(5,2,4),(.18,-.88,.24)),(.29,(23,-4,12),(.77,-3.67,1.14))])
    a['shoot']=shot(i,hands,detail)
    reload=reloading(i,hands,detail)
    foley(reload,(0,k+'/reload'))
    for state in ('reload_empty','reload_tactical'):a[state]=reload
    turn=[-47,-54,-37,-32,-43,-28][i]
    ln=[-3.56,-2.83,-4.17,-4.39,-3.31,-5.04][i]
    lean=[1.76,1.82,1.97,1.64,1.97,1.76][i]
    check=clip([(0,Z,Z),(.29,(-6,-11,-6),(.71,.27,-1.64)),
          (.69,(-8,turn,-16),(lean,1.38,ln)),(1.08,(-6,turn-2,-13),(lean+.28,1.58,ln-.19)),
          (1.41,(-3,turn+3,-9),(lean+.19,1.42,ln-.02)),(1.86,(3,3,27),(2.49,1.09,ln+.94)),
          (2.22,(2,10,31),(2.78,.93,ln+1.13)),(2.59,(-4,6,8),(1.41,.21,-1.53)),(2.89,Z,Z)])
    if detail:
        # Offset the body into view before taking the broadside. Keep the
        # support hand on the housing rather than obscuring the markings.
        if i==5:
            check=clip([(0,Z,Z),(.321,(6,-10,-9),(2.35,-1.1,-2.56)),
               (.79,(10,-34,-12),(6.83,-2.84,-6.92)),(1.39,(8,-39,-8),(7.57,-2.181,-6.83)),
               (1.98,(4,1,19),(4.67,-2.05,-5.381)),(2.36,(1,5,22),(3.411,-1.516,-4.73)),
               (2.631,(-2,1,3),(.96,.12,-.72)),(2.89,Z,Z)])
        reach(check,hands,[(.31,(-3,4,9),(.25,-.43,0)),(.74,(-2,10,12),(.31,-.021,-.48)),
                (1.398,(-6,11,9),(.22,-.093,-.43)),(1.93,(0,-4,4),(.29,-.11,.05)),(2.59,Z,Z)])
    foley(check,(.1,'pistol/grip'),(1.55,'pistol/ease'),(2.43,'pistol/grip'))
    for state in ('inspect','inspect_empty'):a[state]=check
    write(ASSETS/f'animations/{k}.animation.json',dict(format_version='1.8.0',animations=a))

if __name__=='__main__':
    import sys
    for i in range(6):build(i,'--detail' in sys.argv)

