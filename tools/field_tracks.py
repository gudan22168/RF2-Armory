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
        # The Nano GL's indexed rotor follows live ammo in FieldPose. Leave
        # the casing on its original recoil parent, with no roll or rewind.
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

def drum(idle, end, empty):
    # The latch, release, collar and action coincide with the four existing
    # Nano GL foley accents (0.39, 0.808, 1.61, 2.154). Time is in seconds.
    root=clip([(0,Z,Z),(.115,(1.5,.4,1.3),(.08,-.23,-.31)),
        (.292,(-5.2,-11,-17),(1.16,.99,-1.68)),
        (.39,(-7,-15,-24),(1.67,1.47,-2.53)),
        (.457,(-6.2,-15.5,-22.3),(1.52,1.29,-2.36)),
        (.67,(-7.4,-17.6,-25.7),(1.57,1.47,-2.38)),
        (.813,(-6.4,-18.6,-27.4),(1.79,1.72,-2.49)),
        (1.09,(-5.6,-19.3,-28.6),(1.71,1.79,-2.55)),
        (1.36,(-6.2,-17.3,-26.5),(1.66,1.56,-2.35)),
        (1.55,(-7.6,-16.5,-24.2),(1.36,1.31,-2.14)),
        (1.621,(-6,-14.8,-21.8),(1.13,1.66,-2.39)),
        (1.736,(-6.4,-15.5,-23),(1.29,1.42,-2.21)),
        (1.93,(-5.1,-13.8,-19),(1.21,1.12,-2.02)),
        (2.046,(-4.8,-13,-16.7),(1.14,1.35,-2.07)),
        (2.147,(-5.8,-11.6,-18.5),(1.11,1.12,-1.98)),
        (2.212,(-4.4,-10.4,-15.7),(.94,.94,-1.78)),
        (2.403,(-2.3,-5.1,-6.2),(.55,.32,-.81)),
        (2.524,(.76,.43,.8),(.005,-.085,.078)),(end,Z,Z)])
    def pose(frames):
        return dict(position=curve([(t,v) for t,v,_ in frames],.036),
                    rotation=curve([(t,r) for t,_,r in frames],.036))
    # Match the original drum pivot. Hide it only once it has left the view.
    old=[(0,Z,Z),(.345,Z,Z),(.393,(.26,-.043,0),(0,0,-12)),
         (.462,(1.28,-.386,0),(0,0,-23)),(.59,(3.16,-1.38,0),(0,-6,-31))]
    if empty:
        # A released empty shell falls free as the support hand presents the spare.
        old += [(.688,(3.51,-2.05,.044),(4,-9,-36)),(.816,(3.38,-4.17,-.18),(12,-21,-52)),
                (.98,(2.75,-8.39,-.51),(28,-39,-89)),(1.15,(1.57,-15.05,-.94),(51,-54,-135))]
        reveal,retire=.658,1.106
    else:
        # With rounds remaining, carry the partial drum down to the pouch.
        old += [(.721,(4.41,-2.51,.35),(-3,-6,-43)),(.812,(5.67,-5.31,.87),(-8,-13,-56)),
                (.967,(5.9,-11.39,1.76),(-17,-19,-72)),(1.067,(5.54,-14.95,2.07),(-21,-19,-80))]
        reveal,retire=1.074,1.016
    lock=[(1.61,(.89,-.33,.01),(0,-1,-24)),(1.69,(1.01,-.409,0),(0,-1,-23)),
          (1.891,(.27,-.124,0),(0,0,-22)),(2.045,Z,(0,0,2.4)),(2.106,Z,(0,0,-.79)),
          (2.17,Z,Z),(end,Z,Z)]
    fresh=[(0,Z,Z),(.28,Z,Z),(.66,(12.14,-16.8,.45),(-12,14,-4))]
    if empty:
        fresh += [(.825,(10.62,-8.6,1.05),(-11,18,2)),(.985,(8.83,-4.34,1.32),(-8,17,9)),
                  (1.137,(7.13,-2.85,1.25),(-6,14,5))]
    else:
        fresh += [(1.054,(10.13,-14.3,.39),(-14,17,21)),(1.205,(8.34,-6.59,1.39),(-8,13,9))]
    fresh += [(1.341,(5.56,-2.06,.716),(-3,7,-8)),(1.48,(3.49,-1.36,.173),(0,0,-21)),*lock]
    bones=root['bones']
    bones['magazine']=pose([*old,*lock])
    bones['additional_magazine']=pose(fresh)
    # Two binary channels switch at the identical seated pose. They are sampled
    # with the same playhead as the transforms in first and third person.
    gates={0:Z,end:Z}
    show=hide=0
    for t,op in sorted([(reveal,'new'),(retire,'old'),(2.052,'seat')]):
        gates[t-.002]=(show,hide,0)
        if op=='new':show=1
        elif op=='old':hide=1
        else:show=hide=0
        gates[t+.002]=(show,hide,0)
    bones['rf2_drum_gate']=dict(position={str(round(t,4)):value for t,value in sorted(gates.items())})
    bones[BONE]=dict(position=curve([(0,Z),(.294,Z),(.395,(0,0,.694)),(.463,(0,0,.548)),
        (1.48,(0,0,.55)),(1.618,(0,0,.772)),(1.768,(0,0,.63)),
        (2.017,(0,0,.66)),(2.105,(0,0,1.13)),(2.156,(0,0,-.062)),(2.215,Z),(end,Z)],.026))
    # Keep the support hand on the drum during translation, roll the wrist
    # independently and settle against the front saddle after the lock clicks.
    hand=[(.187,(-3,3,8),(1.27,-.52,2.16))]
    def grip(frames):
        for t,(x,y,z),(a,b,r) in frames:
            hand.append((t,(-9+a*.31,9+b*.46,14+r*.35),(.95+x,-.77+y,4.7+z)))
    grip(old[1:5] if empty else old[1:])
    if empty:
        hand += [(.688,(-14,15,9),(7.63,-7.34,4.31)),(.758,(-18,16,12),(11.97,-12.72,5.36))]
        grip(fresh[3:])
    else:
        grip(fresh[4:])
    hand=hand[:-2]
    hand += [(2.189,(-6,10,9),(1.3,-.45,4.7)),(2.314,(-3,6,7),(1.93,-1.19,2.97)),(2.526,Z,Z)]
    reach(root,idle,hand)
    foley(root,(0,'nano_gl/reload'))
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
    if i==4 and detail:
        a['reload_empty']=drum(hands,specs[i].duration,True)
        a['reload_tactical']=drum(hands,specs[i].duration,False)
    else:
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

