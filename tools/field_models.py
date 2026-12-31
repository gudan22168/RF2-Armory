"""Hand-built RF2 Armory continuation. Shared dimensions follow 0.2.36 grip anchors.
A base stage deliberately separates massing and rig behaviour from the second art pass.
"""
from field_rig import Field,BONE,LIT,IDS,plate
from math import sin,cos,pi
from field_detail import from_field

def assault(polish=False):
    r=Field(IDS[0],(4.98,7.59,9.4),(0,6.34,8.8),(0,4.24,-19.98),(0,1.72,-3.86),(1.13,4.49,-2.21),polish)
    b,c,s,t=r.b,r.cyl,r.strut,r.cut
    c('Long barrel',4.24,-15.72,.87,8.35,'cold')
    c('Flash hider',4.24,-19.03,1.09,1.89,'black')
    r.muzzle(-19.94,4.24,1.14)
    c('Barrel lock',4.24,-12.05,1.44,1.56,'gun')
    t('Handguard',0,3.32,-8.95,2.28,1.53,6.93,'web','cold',.26)
    t('Muzzle shoulder',0,4.25,-12.05,2.16,2.55,.67,'dark','gun')
    t('Open bridge front',0,5.48,-11.98,2.04,.94,.59,'black','gun',.20)
    b('Gas block pedestal',0,5.91,-12.12,.76,.85,.59,'gun')
    b('Front blade shoe',0,6.34,-12.18,1.03,.23,1.33,'dark',-6)
    b('Front blade',0,6.49,-12.12,.29,.32,.77,'black')
    t('Receiver',0,4.18,-2.41,2.20,2.16,6.94,'dark','cold',.31)
    t('Action cover',0,5.11,-1.3,1.87,.87,6.89,'matt','gun',.32)
    b('Port',0,4.37,-1.12,2.24,.96,2.96,'void')
    b('Cycle slide',0,4.38,-1.24,2.28,.68,2.38,'silver',bone=BONE)
    b('Fastener',0,4.29,-3.55,2.34,1.21,1.54,'black')
    b('Slide catch',1.43,4.31,-3.36,.87,.17,.47,'gun',bone=BONE)
    b('Slide catch thumb',1.85,4.34,-3.36,.16,.36,.60,'side',bone=BONE)
    for x in (-1,1):
        b('Open bridge side',x*.974,5.27,-8.65,.24,.28,6.53,'cold')
        b('Bridge spine',x*.957,5.438,-8.65,.155,.09,6.41,'gun')
        b('Side rail',x*1.05,4.95,-1.19,.19,.18,8.48,'gun')
        b('Sight guard',x*.79,5.93,-4.85,.25,.86,.86,'black',-9)
        b('Rear blade ramp',x*.69,5.91,-5.55,.24,.69,.76,'cold',15)
    b('Back notch',0,5.69,-4.88,1.59,.38,1.24,'black')
    t('Tail receiver',0,4.10,4.16,2.42,2.68,7.41,'web','dark',.53)
    t('Crown',0,5.28,4.31,2.27,.68,7.11,'web','gun',.32)
    t('Cuff',0,4.24,1.2,2.53,2.91,.47,'cold','gun',.52)
    t('Butt pad',0,4.14,7.94,2.56,3.63,.72,'grip','dark',.38)
    r.grip(.95,1.05,'rib')
    s('Skeletal stock',(0,-.65,1.44),(0,-.34,3.51),1.42,.72,'dark')
    s('Rear diagonal',(0,-.34,3.36),(0,2.62,6.49),1.20,1.03,'cold')
    s('Rear stop',(0,2.34,5.92),(0,2.74,7.68),1.65,.78,'black')
    t('Magazine socket',0,2.73,-3.85,2.28,1.60,3.77,'cold','gun',.22)
    b('Magazine lip',0,1.96,-3.86,2.35,.16,3.79,'black')
    # The curved silhouette is three angled solid sections, all on the same bone.
    for y,z,h,rx in ([] if polish else [(.79,-3.94,2.47,5),(-1.03,-4.46,1.99,23),(-2.47,-5.42,2.05,44)]):
        b('Curved magazine',0,y,z,1.69,h,2.75,'matt',rx,bone='magazine')
    if not polish:b('Magazine floor',0,-3.17,-6.09,1.88,.37,2.98,'black',44,bone='magazine')
    if polish:from_field(r)
    return r

def smg(polish=False):
    r=Field(IDS[1],(4.42,7.99,9.1),(0,6.95,8.1),(0,4.33,-13.45),(0,1.82,4.68),(1.1,4.24,-2.71),polish)
    b,c,s,t=r.b,r.cyl,r.strut,r.cut
    c('Suppressed barrel',4.33,-10.94,1.48,5.11,'dark')
    c('Suppressor sleeve',4.33,-11.03,1.58,4.13,'cold')
    c('Lock collar',4.33,-8.7,1.73,.54,'gun')
    r.muzzle(-13.42,4.33,1.56)
    t('Forward housing',0,3.9,-6.82,2.36,2.53,3.56,'navy2','blue2',.47)
    t('Low chassis',0,3.29,-1.63,2.41,1.53,10.45,'blue2','blue3',.26)
    b('Bolt well',0,4.26,-1.83 if polish else -2.19,2.25,.92,7.69 if polish else 6.77,'void')
    b('Bolt carrier',0,4.28,-3.17,2.29,.61,2.25,'cold',bone=BONE)
    b('Handle stem',1.44,4.28,-4.04,.98,.20,.31,'side',bone=BONE)
    b('Thumb',1.91,4.28,-4.04,.2,.31,.61,'gun',bone=BONE)
    t('Bridge base',0,4.94,-2.28,2.52,.76,8.25,'blue2','blue3',.27)
    s('Forward shoulder',(0,4.83,-6.74),(0,6.21,-5.57),2.37,1.19,'blue2')
    s('Back shoulder',(0,4.99,1.56),(0,6.23,.55),2.46,1.22,'blue2')
    t('Carry handle',0,6.36,-2.52,2.41,.76,6.54,'blue2','blue3',.33)
    b('Grip cap',0,6.74,-2.65,1.85,.13,5.29,'dark')
    t('Hand stop',0,2.47,-6.29,2.25,1.05,3.94,'navy2','blue2',.28)
    s('Slanted front post',(0,3.05,-7.71),(0,1.28,-8.69),1.97,1.26,'navy2')
    t('Forward grip',0,1.37,-5.17,1.56,2.14,1.61,'grip','navy2',.29)
    s('Grip return',(0,.44,-5.72),(0,.89,-8.57 if polish else -7.45),1.39,.46,'dark')
    r.grip(0,.89,'blue2')
    t('Stock',0,3.52,4.39,2.8,3.52,4.87,'navy2','blue2',.5)
    t('Comb',0,5.06,4.83,2.74,.68,4.42,'matt','cold',.27)
    t('Butt',0,3.56,7.09,2.89,3.98,.7,'grip','black',.43)
    s('Bow front',(0,-.91,.42),(0,-.26,2.83),1.02,.63,'navy2')
    s('Bow rear',(0,-.26,2.66),(0,2.45,3.09),1.02,.69,'blue2')
    b('Rear magazine',0,.52,4.81,1.52,3.2,2.05,'gun',-14,bone='magazine')
    b('Magazine floor',0,-.98,5.21,1.71,.43,2.32,'dark',-14,bone='magazine')
    if polish:from_field(r)
    return r

def sniper(polish=False):
    r=Field(IDS[2],(5.64,7.75,10.5),(0,6.59,7.6),(0,4.55,-25.26),(0,2.43,-2.47),(1.54,4.29,-2.94),polish)
    b,c,s,t=r.b,r.cyl,r.strut,r.cut
    c('Match barrel',4.55,-18.05,.93,13.95,'gun')
    c('Long brake',4.55,-23.45,1.32,3.35,'black')
    r.muzzle(-25.1,4.55,1.25)
    c('Barrel bedding',4.55,-11.96,1.33,1.42,'dark')
    t('Chassis',0,3.83,-4.61,2.61,2.51,13.36,'camo','olive',.49)
    s('Fore taper',(0,3.92,-12.57),(0,3.75,-10.63),2.15,1.96,'camo')
    s('Fore lip',(0,3.36,-12.67),(0,2.86,-10.21),2.01,.44,'olive')
    t('Action',0,4.79,-1.84,2.73,1.14,7.9,'black','ox',.19)
    b('Port',0,4.26,-1.87,2.68,.99,3.69,'void')
    c('Bolt carrier',4.36,-1.87,.87,3.41,'gun',1.02,BONE)
    b('Round carriage',0,4.22,-1.95,2.72,.66,3.24,'cold',bone=BONE)
    t('Flush receiver',0,3.83,.86,2.78,2.8,2.42,'camo','olive',.45)
    b('Detachable magazine',0,1.44,-2.51,1.79,3.02,2.98,'cold',11,bone='magazine')
    b('Magazine plate',0,.06,-2.81,1.92,.28,3.16,'black',11,bone='magazine')
    b('Trigger',0,2.14,.05,.29,1.05,.29,'gun',18)
    b('Guard',0,1.72,-.29,.69,.23,2.2,'black')
    b('Guard post',0,2.22,-1.24,.66,1.05,.28,'black')
    # Offset shoulder stock with a narrow, dropped wrist.
    s('Stock wrist',(0,3.66,1.45),(0,1.29,4.36),1.98,1.75,'camo')
    s('Wrist grip',(0,2.78,1.98),(0,.84,4.35),1.79,1.12,'grip')
    s('Stock return',(0,1.38,4.01),(0,3.4,6.27),2.38,2.13 if polish else 1.85,'camo')
    t('Butt',0,2.95,7.57,2.65,4.09,4.41,'camo','olive',.51)
    t('Pad',0,3.01,9.88,2.74,4.78,.61,'grip','black',.38)
    b('Comb',0,5.02,7.45,2.12,.58,3.56,'dark',-3)
    t('Mount rail',0,5.41,-2.34,1.56,.47,7.97,'ox','cold',.14)
    for z in (-5.28,.67):b('Optic shoe',0,5.75,z,2.19,.66,.94,'cold')
    t('Flat optic',0,6.58,-2.49,3.10,1.79,8.04,'black','dark',.37)
    t('Ocular cover',0,6.57,1.25,3.25,1.78,.97,'dark','gun',.39)
    t('Ocular inset',0,6.55,1.79,2.71,1.17,.197,'void','black',.24)
    t('Crimson lens',0,6.55,1.934,1.75 if polish else 2.11,.50 if polish else .64,.143,'red','ruby',.15,LIT)
    t('Objective',0,6.57,-6.58,3.27,1.88,.86,'cold','dark',.4)
    b('Optical glass',0,6.58,-7.02,2.28,.92,.074,'red',bone=LIT)
    if polish:from_field(r)
    return r

def heavy(polish=False):
    r=Field(IDS[3],(5.49,8.75,10.62),(0,7.33,8.21),(0,4.61,-20.36),(1.28,1.1,-1.52),(-1.75,4.33,-3.1),polish)
    b,c,s,t=r.b,r.cyl,r.strut,r.cut
    r.bone('feed_cover','frame',[0,5.41,-3.45])
    r.bone('feed_belt','magazine',[1.61,4.22,-1.38])
    if polish:r.density=7.9
    for j,y in enumerate((4.61,2.06)):
        c('Barrel',y,-14.8,1.55,11.25,'cold',bone=BONE)
        c('Cooling sleeve',y,-12.88,2,7.17,'gun')
        c('Barrel collar',y,-16.56,1.97,.59,'black')
        c('Muzzle shield',y,-19.07,1.90,2.56,'dark',bone=BONE)
        c('End ring',y,-20.18,2.05,.39,'side',bone=BONE)
        c('Bore',y,-20.42,1.31,.18,'void',bone=BONE)
        for i in range(4):
            z=-13.83-i*.64
            if polish:c('Vent ring',y,z,2.23,.34,'dark')
            else:t('Vent ring',0,y,z,2.21,2.23,.34,'dark','cold',.56)
    b('Muzzle index',0,5.77,-19.11,.49,.63,.64,'black',bone=BONE)
    t('Barrel block',0,3.58,-8.18,3.73,5.60,3.82,'dark','gun',.66)
    b('Trunnion',0,5.25,-6.05,3.30,1.11,4.11,'cold')
    t('Base receiver',0,3.01,-2.51,3.39,3.30,8.51,'cold','dark',.39)
    t('Rear housing',0,4.03,4.08,3.25,3.42,6.92,'dark','cold',.58)
    t('Stock',0,4.28,7.17,2.99,2.54,3.21,'grip','black',.41)
    b('Rear slope',0,5.27,6.81,2.66,.76,2.86,'cold',14)
    r.grip(1.44,.73,'grip')
    t('Feed well',0,4.38,-1.05,3.68,1.14,4.47,'black','cold',.25)
    t('Hinged cover',0,5.26,-.18,3.76,.94,6.05,'dark','gun',.28,'feed_cover')
    c('Latch axis',5.31,-3.47,.61,4.06,'side',axis='x')
    t('Gauge hood',0,6.26,-5.58,2.76,1.49,4.70,'black','gun',.24)
    b('Gauge inset',0,6.19,-3.18,2.41,1.16,.18,'void')
    r.mark('Sight gauge',plate('gauge'),(0,6.19,-3.079),1.95,.79,0,LIT)
    c('Side handle shaft',3.64,-7.57,.71,5.8,'gun',2.75,axis='x')
    c('Side handle',3.64,-7.57,1.07,3.32,'grip',4.33,axis='x')
    c('Handle stopper',3.64,-7.57,1.31,.29,'dark',5.91,axis='x')
    t('Belt box',1.46,.76,-2.88,3.44,3.06,4.29,'black','dark',.39,'magazine')
    b('Box cap',1.46,2.18,-2.88,3.53,.42,4.38,'gun',bone='magazine')
    for i in range(0 if polish else 11):
        # A single curved belt. The complete assembly is fed by a short translation.
        a=(i/10)*pi*.67
        x,y=1.09+2.12*sin(a),2.32+2.12*cos(a)
        b('Belt link',x,y,-1.22,.46,.44,1.92,'case',rz=-i*12,bone='feed_belt')
        b('Belt tip',x,y,-2.39,.30,.29,.56,'copper',rz=-i*12,bone='feed_belt')
        b('Belt head',x,y,-.24,.47,.45,.15,'gold',rz=-i*12,bone='feed_belt')
    if polish:from_field(r)
    return r

def nano(polish=False):
    r=Field(IDS[4],(5.17,8.44,9.34),(0,7.46,9.35),(0,3.49,-15.65),(0,2.54,-5.27),None,polish)
    b,c,s,t=r.b,r.cyl,r.strut,r.cut
    if polish:r.density=7.8
    t('Thrower chassis',0,3.53,-11.25,3.64,3.53,7.91,'cold','gun',.74)
    c('Ejector',3.49,-13.77,3.40,3.17,'black')
    c('Muzzle collar',3.49,-15.21,3.71,.76,'gun')
    c('Bore',3.49,-15.61,2.79,.16,'void')
    s('Front shield',(0,5,-15.37),(0,6.47,-9.38),3.82,1.31,'ochre')
    t('Armor brow',0,6.29,-9.77,4.14,1.81,1.67,'ochre','orange',.52)
    b('Readout',0,6.43,-8.89,3.52,.76,.22,'void')
    b('Upper light',0,6.48,-8.743,3.15,.18,.11,'mint',bone=LIT)
    t('Central piston',0,5.64,-5.9,2.36,.94,7.37,'gun','side',.30,BONE)
    t('Engine casing',0,4.13,-2.84,3.24,3.32,8.15,'black','gun',.54)
    t('Magazine cowl',0,4.56,-4.02,3.87,2.37,5.08,'ochre','orange',.45)
    t('Receiver heel',0,4.55,.38,3.68,2.03,4.31,'dark','cold',.51)
    b('Exhaust',0,5.43,-1.04,2.75,.61,2.52,'void')
    for z in (-1.97,-1.5,-1.03,-.56,-.09):
        b('Fin',0,5.82,z,2.64,.23,.33,'cold',-12)
    c('Revolving magazine',2.27,-5.18,5.01,4.67,'ochre',bone='magazine')
    c('Front flange',2.27,-7.43,5.16,.46,'dark',bone='magazine')
    c('Rear flange',2.27,-2.98,5.19,.54,'umber',bone='magazine')
    rotor='rf2_rotor' if polish else 'magazine'
    if polish:r.bone(rotor,'magazine',[0,2.27,-2.55])
    c('Bearing',2.27,-2.67,3.99,.22,'cold',bone=rotor)
    c('Hub',2.27,-2.5,1.32 if polish else 2.09,.29,'black',bone=rotor)
    if not polish:c('Charge band',2.27,-6.58,5.08,.18,'mint',bone='magazine')
    t('Hand saddle',0,2.14,-9.22,3.92,1.64,3.79,'dark','cold',.23)
    t('Rear bridge',0,3.91,4.32,2.37,1.39,7.43,'ochre','orange',.34)
    b('Stock pad',0,4.52,4.42,1.82,.39,5.35,'grip')
    c('Extension',3.74,8.56,1.33,3.16,'cold')
    t('Butt pad',0,3.57,10.09,2.32,4.28,.86,'grip','cold',.39)
    r.grip(.98,1.33)
    for x in (-1,1):
        b('Side pulse',x*1.976,2.81,-9.06,.094,.18,2.92,'mint',bone=LIT)
        b('Side pulse',x*1.979,2.51,-9.06,.092,.14,2.92,'emerald',bone=LIT)
    if polish:from_field(r)
    return r

def wasp(polish=False):
    r=Field(IDS[5],(6.64,8.54,9.97),(0,9.12,8.97),(0,4.84,-21.23),(0,1.72,-3.2),None,polish)
    b,c,s,t=r.b,r.cyl,r.strut,r.cut
    r.density=6.45 if polish else 6
    c('Forward tube',4.84,-11.1,4.62,10.17,'cold')
    c('Exhaust section',4.84,4.99,4.62,5.73,'cold')
    c('Muzzle shell',4.84,-18.16,5.15,5.24,'dust')
    c('Mouth band',4.84,-20.93,5.27,.72,'side')
    c('Throat',4.84,-21.32,4.41,.19,'void')
    c('End collar',4.84,7.41,4.94,1.49,'clay')
    c('Venturi',4.84,8.29,4.72,.52,'dark')
    c('Venturi inset',4.84,8.58,3.93,.19,'void')
    c('Impulse sleeve',4.84,-11.51,4.79,1.56,'gun',bone=BONE)
    s('Upper slope',(0,6.82,-12.34),(0,7.73,-4.21),3.02,1.06,'dust')
    t('Launch body',0,4.96,-1.92,5.68,5.62,9.52,'mud','dust',.91)
    t('Sighting box',0,7.98,-5.85,4.25,1.69,4.86,'clay','dust',.52)
    b('Display hood',0,8.29,-3.34,3.31,1.14,.33,'black')
    if not polish:r.mark('Display',plate('lcd'),(0,8.32,-3.154),2.68,.69,0,LIT)
    t('Receiver cap',0,6.42,-2.06,5.93,2.24,8.53,'dust','sand',.66)
    t('Handguard',0,3.56,-4.03,5.96,2.03,6.57,'black','clay',.4)
    t('Rocket cassette',0,1.71,-2.52,4.18,3.65,5.91,'dark','black',.54,'magazine')
    t('Cassette foot',0,.02,-2.52,4.41,.77,6.18,'black','cold',.31,'magazine')
    for x in (-1,1):
        b('Heatshield margin',x*2.92,5.38,-2.11,.33,1.41,8.31,'dust')
        b('Warning flange',x*2.78,6.32,-7.27,.67,2.86,2.37,'clay',-12)
        b('Heat port',x*2.98,3.78,-3.07,.12,1.67,4.99,'void')
        b('Side rail',x*2.95,2.73,-3.06,.72,.46,5.57,'dust')
    c('Support grip',2.21,-6.71,.82,3.16,'matt',3.43,axis='x')
    c('Grip end',2.21,-6.71,.96,.28,'gun',5,axis='x')
    r.grip(1.94,.89)
    if polish:from_field(r)
    return r


