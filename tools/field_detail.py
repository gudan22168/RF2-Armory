"""Recorded-detail pass on the 0.3.0 hand-built receivers (30–405 s).
Geometry for moving parts and silhouettes, shared pixel patches for fine markings.
"""
from math import cos,sin,pi,radians
from PIL import Image, ImageDraw
import numpy as np
from rail_tacz import X,Y,Z


def wasp(r):
    # 284.3 / 296.1 s. Elevated shoulder position, low red cells, five slats.
    b,c,s,t=r.b,r.cyl,r.strut,r.cut
    for z in (-20.29,-16.33):
        c('Tube clamp',4.84,z,5.35,.489,'clay')
    c('Tube interface',4.84,-15.531,5.06,.64,'mud')
    c('Forward sleeve',4.84,-9.041,4.934,3.701,'clay')
    c('Bore',4.84,-21.406,3.736,.094,'black')
    c('Bore shadow',4.84,-21.47,3.018,.126,'void')
    c('Recoil shroud',4.84,4.56,4.78,3.918,'mud')
    for z in (3.084,5.65,6.313):c('Rear vent band',4.84,z,4.919,.247,'clay')
    t('Sight collar',0,8.123,-3.923,4.11,1.647,1.162,'black','cold',.364)
    # Flush display like the captured sight. No lock-on or second firing mode.
    b('Display top',0,8.864,-3.366,3.78,.367,.703,'cold')
    b('LCD glass',0,8.316,-3.108,2.863,.783,.124,'screen')
    r.mark('Display stencil',letters('LOCK',12,'jade'),(0,8.317,-3.037),1.84,.393,0,LIT)
    b('Support spine',0,2.651,-7.46,5.262,1.61,2.02,'black')
    b('Rail base',0,2.28,-5.197,5.871,.731,4.717,'mud')
    t('Chamber seat',0,1.471,-6.519,2.947,1.643,2.349,'dark','black',.353)
    s('Hand stop',(0,.379,-7.312),(0,1.091,-6.294),2.69,.514,'cold')
    c('Hollow support',2.209,-6.71,.673,.132,'void',5.17,axis='x')
    t('Cassette ridge',0,.929,-2.518,4.366,.768,6.014,'black','cold',.256,MAG)
    b('Skid plate',0,-.363,-2.547,3.946,.173,5.478,'dark',bone=MAG)
    t('Back socket',0,4.629,2.351,5.947,4.747,1.517,'clay','dust',.599)
    b('Handle crown',0,7.813,-.082,4.112,.571,5.039,'clay')
    b('Sight overhang',0,7.707,-2.66,3.433,.716,1.517,'black')
    for a in (-1,1):
        # The accent panel and all its labels sit on the same side as the support arm.
        b('Aft cheek',a*2.891,4.251,.904,.287,2.613,3.247,'dust')
        b('Aft inset',a*3.021,4.246,.913,.187,2.305,3.053,'mud')
        b('Aft matte',a*3.112,4.246,.929,.083,1.949,2.799,'clay')
        b('Cheek bevel',a*2.923,6.743,-2.104,.483,1.701,6.792,'dust')
        b('Stencil base',a*3.094,5.104,-3.355,.251,.913,4.394,'clay')
        r.mark('WASP',letters('W.A.S.P.',19,'ivory'),(a*3.227,5.135,-3.376),3.596,.641,a)
        b('Vent mount',a*3.095,6.581,-3.139,.227,2.066,4.886,'dust')
        for j in range(5):
            y,z=5.776+.356*j,-3.192-.139*j
            b('Slat recess',a*3.207,y,z,.068,.258,3.399,'mud')
            b('Slat shade',a*3.25,y,z,.052,.182,3.136,'void')
            b('Slat lip',a*3.233,y+.139,z-.027,.102,.071,3.351,'sand')
        b('Rocker switch',a*3.083,6.582,-.184,.281,1.892,1.251,'clay')
        b('Stencilled plate',a*3.202,6.886,-.204,.134,.593,1.29,'porcelain')
        r.mark('Heat',letters('HOT',10,'ivory','red'),(a*3.281,6.89,-.173),1.174,.479,a)
        b('Heater',a*3.012,3.746,-3.061,.237,1.819,5.043,'black')
        b('Cells',a*3.131,3.737,-3.086,.082,1.606,4.892,'void')
        for j in range(5):
            z=-4.851+.867*j
            b('Cell',a*3.195,3.731,z,.09,1.116,.542,'brown',-8)
            b('Amber feed',a*3.244,3.727,z,.031,.799,.313,'ember',-8)
        b('Rail face',a*3.253,2.613,-3.12,.204,.722,5.611,'dust')
        r.mark('Rail caution',letters('/// CAUTION ///',12,'nickel'),(a*3.362,2.631,-3.137),4.898,.481,a)
        b('Shoulder wedge',a*2.898,6.289,-7.528,.621,3.41,2.904,'clay',-24)
        s('Shoulder rim',(a*3.083,4.499,-9.693),(a*3.083,8.117,-7.972),.49,.322,'dust')
        b('Warning plate',a*3.18,6.196,-7.451,.198,2.267,1.809,'mud')
        r.mark('Hazard',plate('risk',26,26),(a*3.291,6.274,-7.462),1.535,1.69,a)
        s('Raised slope',(a*2.229,7.316,-8.681),(a*2.229,8.584,-6.985),1.152,1.199,'dust')
        b('Flank join',a*2.746,4.268,-6.561,.85,2.416,1.537,'dust',-16)
        r.mark('Caution triangle',plate('risk',18,16),(a*3.222,6.621,-5.413),.851,.721,a)
        r.mark('Fluted exhaust',plate('slots',52,16),(a*2.4,4.83,4.291),2.003,1.424,a)
        r.mark('Front slots',plate('slots',60,14),(a*2.589,4.839,-18.191),3.144,1.396,a)
        r.mark('Cassette label',plate('service',35,12),(a*2.197,.962,-2.414),2.743,.556,a,MAG)
        for z in (-5.819,-.617):
            r.stud(a*3.301,2.588,z,.288,'clay')
        r.stud(a*3.171,3.546,1.989,.329,'dust')
        r.stud(a*3.171,4.856,1.989,.329,'dust')
        b('Latch',a*2.911,2.296,-6.718,.414,.927,1.266,'dark')
    for z in (-2.063,-1.341,-.621,.099,.819,1.539):
        b('Receiver spine',0,8.107,z,3.334,.197,.289,'dust')
    for i in range(3):
        b('Tube guide',0,7.119,-12.793-.781*i,1.739,.331,.349,'gun')

def flat(r,bone,title,at,w,h,tile,top=True):
    axes=np.column_stack((X,-Z,Y)) if top else np.column_stack((X,Z,-Y))
    r.patch(bone,title,np.array(at),axes,w,h,tile)
    r.tiles.append((tile,r.faces[-1][1],'south'))

def grooves(rows=7,width=22,ink='cold',shade='void'):
    tile=Image.new('RGBA',(width,rows*6))
    d=ImageDraw.Draw(tile)
    for j in range(rows):
        y=j*6
        d.rectangle((1,y,width-2,y+3),fill=PALETTE[shade])
        d.line((1,y+3,width-2,y+3),fill=PALETTE[ink])
    return tile
from field_rig import IDS, BONE, LIT, PALETTE, letters, plate

MAG='magazine'
COVER='feed_cover'
BELT='feed_belt'

def from_field(r):
    (assault,smg,sniper,heavy,nano,wasp)[IDS.index(r.key)](r)

def assault(r):
    # 31.6 / 42.2 s: two open parallel spars, not a solid tactical rail.
    b,c,s,t=r.b,r.cyl,r.strut,r.cut
    t('Front collar',0,4.28,-12.48,1.69,1.81,.35,'black','cold',.4)
    c('Stepped muzzle',4.24,-18.14,1.22,.32,'dark')
    c('Protector',4.24,-16.89,1.04,.12,'gun')
    b('Sight channel',0,6.02,-5.03,1.33,.16,.65,'void')
    b('Sight step',0,5.63,-3.42,1.51,.18,1.97,'black')
    for i in range(3):
        z=-4.046+.562*i
        b('Sight rib',0,5.77-i*.047,z,1.37,.19,.37,'gun',-7)
        b('Rib shade',0,5.74-i*.047,z+.16,1.225,.156,.117,'cold',-7)
    b('Piston',0,4.4,-8.64,.82,.79,6.64,'black')
    b('Sight recess',0,4.81,-8.59,.73,.048,6.01,'void')
    t('Forend wrist',0,3.45,-6.05,2.37,1.79,.64,'dark','gun',.38)
    t('Forend ferrule',0,3.63,-11.54,2.43,1.92,.44,'black','cold',.31)
    t('Battery latch',0,4.26,6.93,2.51,2.94,.46,'black','cold',.34)
    for i in range(4):
        b('Butt groove',0,3.28+.56*i,8.29,1.97,.15,.13,'black')
    for a in (-1,1):
        b('Lower guide',a*1.074,4.13,-8.76,.22,.31,5.64,'black')
        b('Guide glint',a*1.119,4.26,-8.76,.115,.095,5.53,'gun')
        b('Bridge rim',a*.991,5.11,-8.55,.17,.184,6.44,'dark')
        b('Spar clamp',a*.965,5.36,-11.21,.34,.52,.47,'black')
        b('Sight ear',a*.86,5.92,-4.78,.19,.79,.55,'dark',-12)
        b('Channel wall',a*.796,5.58,-3.48,.14,.33,1.89,'dark')
        b('Slide groove',a*1.13,4.01,-1.56,.085,.104,3.65,'gun')
        b('Bolt return',a*1.144,4.32,-2.25,.067,.64,.31,'side',bone=BONE)
        for j in range(3):
            b('Lock tab',a*1.18,4.39,-2.316+j*.165,.048,.445,.061,'cold',-10,bone=BONE)
        b('Port lip',a*1.172,4.78,-1.14,.12,.127,3.22,'cold')
        b('Receiver seam',a*1.225,4.97,4.26,.124,.11,5.67,'black')
        b('Receiver seam',a*1.225,3.55,4.26,.124,.11,5.67,'black')
        b('Woven pad',a*1.226,4.24,4.26,.09,1.24,5.56,'web')
        b('Butt release',a*1.292,4.24,1.23,.12,.44,.92,'dark')
        b('Release inlay',a*1.37,4.24,1.25,.045,.19,.51,'side')
        for z in (-12.04,-5.89,-3.61,.67,7.06):
            r.stud(a*(1.147 if z<-10 else 1.178 if z<-2 else 1.222 if z<1 else 1.266),3.67 if z<-4 or z>1 else 3.791,z,.246,'gun')
        b('Takedown lever',a*1.144,3.33,-2.32,.15,.38,.89,'dark',-12)
        r.stud(a*1.23,3.32,-2.1,.22,'alloy')
        b('Magazine catch',a*1.145,2.51,-2.79,.096,.63,.65,'black')
        b('Grip rail',a*.79,.75,1.04,.071,1.93,.45,'matt',-13)
        for j in range(3): b('Brake notch',a*.548,4.25,-19.46+j*.38,.037,.38,.149,'void')
    # A continuous polygonal arc with constant inner/outer radii. Local
    # flutes and the foot follow the same magazine transform during reload.
    y,z=2.14,-3.81
    for k,(angle,ln) in enumerate([(4,1.57),(12,1.11),(22,1.06),(34,.99),(46,1.12)]):
        u,v=cos(radians(angle)),sin(radians(angle))
        cy,cz=y-ln*u*.5,z-ln*v*.5
        b('Curved magazine',0,cy,cz,1.74-.006*k,ln+.38,2.86,'matt',angle,bone=MAG)
        for a in (-1,1):
            for off in (-.96,.05,.99):
                b('Pressed flute',a*(.88-k*.0035),cy-off*v,cz+off*u,.06,
                  ln+.115,.155,'cold' if off else 'black',angle,bone=MAG)
        y-=ln*u;z-=ln*v
    b('Black floorplate',0,y,z,1.92,.356,3.04,'black',46,bone=MAG)
    b('Floorplate flange',0,y-.118,z-.14,1.84,.186,2.86,'cold',46,bone=MAG)
    r.mark('Selector',letters('•  •••',12,'nickel'),(1.182,3.72,-2.64),.74,.144,1)
    r.mark('ID panel',plate('service',33,13),(-1.151,2.66,-4.22),1.42,.54,-1)

def smg(r):
    # 196.1–205.9 s: enclosed forward bow and a louvred rear shoulder.
    b,c,s,t=r.b,r.cyl,r.strut,r.cut
    for z,d,w in [(-13.03,1.65,.29),(-9.01,1.68,.34),(-8.63,1.82,.19)]:
        c('Suppressor bayonet',4.33,z,d,w,'black')
    b('Top of shroud',0,5.091,-11.3,.55,.095,3.31,'dark')
    t('Barrel thread',0,4.32,-8.36,2.27,2.05,.56,'blue2','cold',.39)
    b('Carry crown',0,6.775,-2.87,1.46,.19,4.98,'navy2')
    b('Crown inset',0,6.874,-2.91,1.026,.056,4.49,'black')
    b('Heel of bridge',0,5.11,1.94,2.46,.63,1.48,'navy2')
    s('Grille surround',(0,6.52,.99),(0,5.17,2.39),2.14,.44,'black')
    s('Grille pocket',(0,6.62,1.15),(0,5.274,2.54),1.83,.23,'void')
    for i in range(5):
        b('Louvre',0,6.615-.249*i,1.354+.258*i,1.68,.17,.41,'cold',-28)
        b('Louvre lip',0,6.623-.249*i,1.524+.258*i,1.676,.07,.147,'blue3',-8)
    s('Bow toe',(0,1.7,-8.66),(0,.77,-8.42),1.59,.65,'navy2')
    b('Guide plate',0,4.14,.96,2.29,.73,2.43,'navy2')
    b('Action shadow',0,4.24,-1.96,2.28,.58,5.82,'void')
    b('Charging tab',1.694,4.355,-4.025,.47,.23,.52,'cold',bone=BONE)
    for j in range(4):b('Tab ridge',1.86,4.454,-4.246+.138*j,.29,.081,.065,'blue3',bone=BONE)
    b('Slide rail',1.165,4.30,-4.79,.11,.27,1.55,'gun',bone=BONE)
    for a in (-1,1):
        b('Handle trim',a*1.178,6.49,-2.43,.124,.147,6.14,'blue3')
        b('Window lip',a*1.157,5.33,-2.44,.129,.19,4.52,'cold')
        b('Window lip',a*1.123,6.112,-2.61,.166,.19,4.48,'navy2')
        b('Fascia',a*1.237,5.025,-2.38,.134,.37,6.65,'navy2')
        b('Fascia recess',a*1.32,5.023,-2.44,.06,.146,6.14,'cold')
        b('Slide runner',a*1.222,3.878,-1.73,.139,.116,7.61,'blue3')
        b('Slide seat',a*1.198,3.526,-1.97,.131,.506,7.48,'navy2')
        b('Recessed rib',a*1.276,3.527,-1.971,.067,.26,7.28,'black')
        s('Butt nose',(a*1.27,4.89,1.47),(a*1.27,2.31,2.62),.29,.87,'blue2')
        for j in range(3):
            b('Cooling fins',a*1.381,3.68,2.77+j*.54,.17,2.83,.298,'blue2',-18)
        b('Stock recess',a*1.408,3.43,5.44,.065,1.78,2.11,'dark')
        b('Stock insert',a*1.45,3.43,5.46,.065,1.51,1.92,'cold')
        b('Magazine groove',a*.756,.48,4.846,.08,2.19,.226,'cold',-14,bone=MAG)
        for z in (-7.92,-5.96,-.32,1.12):r.stud(a*1.206,3.07,z,.215,'gun')
        r.stud(a*1.496,3.43,6.06,.23,'blue3')
        b('Bow relief',a*1.115,2.287,-6.31,.103,.283,3.51,'blue2')
        b('End cap',a*.988,1.89,-8.33,.11,1.711,.544,'black',-28)
        b('Trigger control',a*1.19,2.937,-1.12,.133,.28,.77,'cold',-19)
    b('Magazine well',0,1.789,4.57,2.21,.356,2.67,'black')
    t('Grip heel',0,.287,-5.23,1.804,.449,1.91,'navy2','blue2',.16)
    for z in (-7.64,-7.16,-6.68,-6.2):
        b('Finger groove',0,1.971,z,1.85,.18,.164,'dark')
    r.mark('Case code',plate('service',36,15),(-1.488,3.47,5.14),1.12,.52,-1)

def sniper(r):
    # 124.8 / 139.4 s: long low glass, woodland strips and external turn bolt.
    b,c,s,t=r.b,r.cyl,r.strut,r.cut
    c('Baffle shoulder',4.55,-21.71,1.517,.55,'cold')
    c('Fluted crown',4.55,-24.82,1.47,.29,'dark')
    for z in (-23.91,-23.22,-22.53):
        c('Baffle',4.55,z,1.469,.32,'cold')
    c('Barrel ferrule',4.55,-20.89,1.33,1.01,'dark')
    t('Barrel stop',0,5.19,-20.87,1.07,.78,.753,'black','cold',.18)
    b('Knurled toe',0,5.55,-20.875,.646,.138,.57,'dark')
    c('Bedding clamp',4.55,-13.012,1.41,1.52,'black')
    b('Receiver nose',0,5.01,-12.38,1.49,.36,1.038,'cold')
    # Forestock has no extra rail. Shallow inset channel above the dark bolt.
    b('Breech track',0,5.132,-8.371,1.6,.32,5.41,'dark')
    b('Breech channel',0,5.294,-8.292,1.063,.058,4.975,'void')
    for i in range(6):
        b('Scallop',0,5.282,-10.412+i*.713,1.432,.14,.322,'gun',-7)
    b('Magazine skirt',0,2.71,-2.58,2.466,.357,3.27,'black')
    b('Magazine rim',0,2.537,-2.61,2.23,.19,3.22,'olive')
    b('Magazine catch',0,2.337,-.907,.641,.48,.329,'side',-9)
    s('Guard knuckle',(0,1.722,.66),(0,2.733,1.13),.633,.334,'black')
    # Give the wrist a continuous neck, then a narrow binding and rolled cheek piece.
    s('Stock shoulder',(0,3.831,1.361),(0,2.886,4.394),2.23,1.51,'camo')
    s('Upper wrist',(0,2.905,3.893),(0,3.71,6.421),2.35,1.48,'camo')
    s('Lower wrist',(0,.964,3.868),(0,1.78,6.521),2.21,1.396,'olive')
    t('Black binding',0,2.679,3.104,2.426,2.774,.48,'black','cold',.518)
    b('Cheek cushion',0,5.241,7.61,1.851,.34,3.368,'matt',-3)
    b('Cheek inset',0,5.432,7.597,1.169,.098,3.249,'rib',-3)
    t('Cheek seam',0,3.066,9.398,2.68,4.312,.178,'dark','black',.46)
    # Low-mounted optical block, recessed lens with a narrow reflected highlight.
    b('Shade overhang',0,7.153,1.868,2.649,.264,.429,'black')
    b('Lens base',0,5.948,1.85,2.63,.193,.337,'dark')
    b('Lens inner',0,6.55,2.011,1.497,.31,.026,'red',bone=LIT)
    b('Lens glint',.09,6.67,2.033,1.195,.061,.021,'hot',bone=LIT)
    b('Split spine',0,7.493,-2.493,.531,.112,6.638,'void')
    for a in (-1,1):
        b('Upper camo runner',a*.789,7.49,-2.447,.861,.236,6.612,'camo')
        b('Runner chamfer',a*1.257,7.294,-2.448,.416,.387,6.566,'camo',rz=-44*a)
        b('Rubber side trim',a*1.541,6.543,-2.498,.147,.571,6.62,'matt')
        b('Optic bezel',a*1.577,6.831,-2.466,.104,.107,6.672,'cold')
        b('Inlet',a*1.368,4.367,-1.862,.107,.67,3.446,'void')
        b('Bolt wall',a*1.405,4.41,-1.82,.064,.476,3.25,'dark',bone=BONE)
        b('Ejection lip',a*1.373,4.813,-1.87,.088,.123,3.58,'olive')
        for z in (-5.28,.66):
            b('Mount',a*1.11,5.713,z,.174,.641,.697,'black')
            r.stud(a*1.214,5.71,z,.248,'gun')
        for z in (-11.13,-9.95,-7.39,-4.44):r.stud(a*1.308,3.557,z,.192,'forest')
        for z in (-3.49,-2.6,-1.76):
            b('Stamped recess',a*.897,1.38,z,.058,2.071,.249,'dark',11,bone=MAG)
        b('Shoulder insert',a*1.328,2.741,7.712,.094,1.27,2.838,'olive')
        b('Shoulder pad',a*1.371,2.76,7.7,.059,.821,2.511,'grip')
        r.stud(a*1.405,2.77,8.534,.183,'gun')
        for j in range(4):
            b('Baffle flutes',a*.661,4.54,-24.394+.689*j,.059,.375,.247,'void')
    # Motion follows the carriage. Keep a gap between the handle and stock.
    c('Bolt shank',4.33,-.712,.388,1.151,'black',1.681,BONE,'x')
    s('Bolt stem',(2.11,4.34,-.717),(2.11,3.18,-.047),.29,.29,'cold',BONE)
    c('Bolt knob',3.091,-.014,.594,.814,'black',2.28,BONE,'x')
    c('Knob end',3.091,-.014,.496,.126,'gun',2.676,BONE,'x')
    r.mark('Scope ticks',plate('service',41,12),(-1.634,6.554,-.839),1.45,.424,-1)

def primer():
    # Eight-sided brass head. One shared patch instead of a stack of concentric meshes.
    tex=Image.new('RGBA',(18,18))
    d=ImageDraw.Draw(tex)
    for i,col in [(0,'bronze'),(1,'case'),(3,'bronze'),(5,'mud'),(6,'gold')]:
        d.ellipse((i,i,17-i,17-i),fill=PALETTE[col])
    d.line((6,1,11,1),fill=PALETTE['ivory'])
    return tex

def heavy(r):
    # 356.7 / 381.4 / 383.4 s. A visible arc of separate cartridges, linked
    # into one flexible feed while the magazine is taken out and re-seated.
    b,c,s,t=r.b,r.cyl,r.strut,r.cut
    cap=primer()
    for i in range(11):
        a=i*.213
        x,y=1.08+2.318*sin(a),2.51+2.318*cos(a)
        for th in (0,45):
            b('Casing',x,y,-1.199,.364,.38,1.59,'gold' if th==45 else 'case',rz=th,bone=BELT)
        b('Case neck',x,y,-2.135,.294,.296,.341,'gold',rz=45,bone=BELT)
        b('Copper point',x,y,-2.403,.244,.244,.305,'copper',rz=45,bone=BELT)
        b('Tip',x,y,-2.62,.122,.122,.176,'bronze',rz=45,bone=BELT)
        b('Link',x,y,-.978,.503,.41,.29,'gun',rz=-12.204*i,bone=BELT)
        b('Belt head',x,y,-.393,.361,.361,.141,'bronze',rz=45,bone=BELT)
        r.mark('Primer',cap,(x,y,-.317),.448,.448,0,BELT)
    b('Feed base',2.88,2.267,-1.432,1.346,.426,2.797,'black',bone=MAG)
    b('Link exit',2.98,2.475,-1.438,1.114,.135,2.682,'cold',bone=MAG)
    b('Magazine stencil plate',3.172,.634,-2.762,.178,1.435,2.412,'cold',bone=MAG)
    r.mark('Feed spec',letters('99',13,'nickel'),(3.269,.61,-2.76),1.041,.63,1,MAG)
    b('Release catch',2.112,3.427,-4.403,1.039,1.65,.887,'alloy')
    b('Latch return',2.592,3.48,-4.417,.259,.653,.935,'gun')
    # Bottom side of the hinged lid is fully visible with the lid *up*.
    b('Axle seat',0,5.138,-3.281,3.371,.669,.511,'cold',bone=COVER)
    b('Lid spine',0,5.772,.232,3.126,.22,4.937,'black',bone=COVER)
    b('Lid inset',0,5.883,.593,2.616,.052,2.915,'matt',bone=COVER)
    for i in range(4):
        b('Stamped rib',0,5.953,-2.272+.47*i,2.94,.157,.255,'cold',bone=COVER)
    for a in (-1,1):
        b('Lid rail',a*1.602,5.729,-.076,.236,.273,5.733,'gun',bone=COVER)
        b('Underplate',a*.759,4.773,-.078,1.339,.127,4.96,'black',bone=COVER)
        flat(r,COVER,'Cover lining',(a*.759,4.7,-.787),1.319,3.537,grooves(7),False)
        b('Lid catch',a*.73,4.637,1.933,1.067,.241,.534,'cold',bone=COVER)
        b('Spring lip',a*.754,4.492,2.107,1.063,.096,.214,'dark',bone=COVER)
        b('Rail hook',a*1.728,4.025,1.362,.117,.571,1.369,'gun')
        b('Flank bevel',a*1.649,4.93,3.638,.127,.242,4.231,'gun')
        b('Stock stippling',a*1.599,3.68,5.22,.155,1.645,3.97,'rib')
        r.mark('Cooling stack',plate('slots',48,17),(a*1.689,3.742,5.228),3.426,1.166,a)
        for z in (-4.75,-5.58):
            b('Range dial seat',a*1.411,6.283,z,.157,1.121,.676,'cold')
            r.stud(a*1.492,6.291,z,.314,'gun')
        b('Meter shoulder',a*1.268,6.437,-3.176,.245,1.246,.41,'dark')
        b('Catch guide',a*1.853,5.448,-8.62,.134,.776,1.926,'gun')
        b('Shroud cut',a*1.897,5.452,-8.566,.103,.351,1.792,'void')
        for y in (4.61,2.06):
            r.mark('Baffle slots',plate('slots',43,15),(a*1.009,y,-11.69),2.75,.823,a)
            b('Muzzle port',a*.955,y,-19.028,.067,.644,1.451,'void',bone=BONE)
        r.stud(a*1.895,2.337,-8.824,.391,'side')
        r.stud(a*1.895,4.012,-6.913,.337,'side')
    b('Tray front',0,4.943,-2.852,3.36,.194,.41,'side')
    b('Tray floor',0,4.96,-1.074,3.136,.138,2.953,'gun')
    b('Feed chute',0,5.032,-1.314,2.786,.087,2.407,'void')
    b('Gauge hood cap',0,6.992,-3.377,2.527,.155,.975,'cold')
    b('Gauge seam',0,5.944,-3.048,2.651,.194,.342,'black')
    b('Handle stop mount',1.924,3.686,-7.646,1.409,1.623,1.477,'cold')
    c('Side handle mount',3.64,-7.57,1.572,.69,'alloy',2.671,axis='x')
    c('Grip flange',3.64,-7.57,1.429,.238,'black',3.121,axis='x')
    for j in range(5):
        b('Grip texture',3.615+.44*j,3.64,-7.57,.138,1.039,1.039,'black')
    for z in (5.51,6.11,6.71,7.31):
        b('Stock step',0,5.931-(z-5.51)*.251,z,2.47,.211,.283,'black',14)
    # The small triangular safety stamp is on the top, not an aiming aid.
    tex=plate('risk',29,24)
    flat(r,COVER,'Lid emblem',(0,5.916,.591),.959,.84,tex)

def strip(n):
    pic=Image.new('RGBA',(n*4,6))
    d=ImageDraw.Draw(pic)
    for i in range(n):
        x=i*4
        d.rectangle((x,0,x+3,5),fill=PALETTE['emerald'])
        d.rectangle((x,1,x+2,4),fill=PALETTE['mint'])
        d.line((x,1,x+2,1),fill=PALETTE['aqua'])
    return pic

def timer(r):
    """Raise only the rear-facing glass inside the amber brow. The existing
    segmented strip and its animation still run along the bottom edge."""
    frame,led='rf2_short_timer','rf2_short_timer_illuminated'
    r.bone(frame,'frame',[0,6.7,-8.79])
    r.bone(led,frame,[0,6.9,-8.68])
    r.b('Timer seat',0,6.805,-8.807,3.436,.66,.202,'void',bone=frame)
    r.b('Upper lip',0,7.139,-8.792,3.156,.098,.267,'gun',bone=frame)
    for side in [-1,1]:
        r.b('Beveled end',side*1.644,7.014,-8.799,.244,.235,.243,'cold',rz=45,bone=frame)
    # One glyph, one quad. The chamfered bezel leaves the original side armor untouched.
    pic=Image.new('RGBA',(81,12),(17,29,34))
    d=ImageDraw.Draw(pic)
    d.line((0,0,80,0),fill=(56,80,85))
    d.line((0,11,80,11),fill=(35,59,66))
    for u in (31,40):
        d.polygon([(u,1),(u+6,1),(u+11,5),(u+11,6),(u+6,10),(u,10),(u+5,6),(u+5,5)],fill=(110,255,226))
        d.line((u+1,1,u+5,1),fill=(204,255,251))
    for side in [-1,1]:
        for i in range(4):
            x=40+side*(16+i*5)
            d.rectangle([x-1,4,x+1,7],fill=(40,115+22*i,108+20*i))
        x=40+side*37
        d.rectangle((x-1,3,x+1,8),fill=(152,108,53))
    r.mark('Short timer',pic,(0,6.851,-8.679),3.151,.448,0,led)

def nano(r):
    # 255.7 / 262 / 266.5 s. The angular stripe belongs to the forward armour.
    b,c,s,t=r.b,r.cyl,r.strut,r.cut
    pulse='rf2_pulse_illuminated'
    band='rf2_ring_illuminated'
    timer(r)
    # Two small illuminated diamonds sit at the ends of the existing lower
    # strip. One UV island, one face per end. The stock pulse still moves.
    guide='rf2_guide_illuminated'
    r.bone(guide,'frame',[0,6.48,-8.672])
    tile=Image.new('RGBA',(11,7),(17,29,34,255))
    dot=ImageDraw.Draw(tile)
    dot.polygon([(5,0),(9,3),(5,6),(1,3)],fill=(255,166,41))
    dot.line([(1,3),(5,0),(9,3)],fill=(255,233,149))
    dot.polygon([(5,2),(6,3),(5,4),(4,3)],fill=(70,47,23))
    for side in (-1,1):
        r.mark('Range lamp',tile,(side*1.373,6.48,-8.672),.312,.182,0,guide)
    r.bones[LIT]['name']='rf2_gl_shield_illuminated'
    r.bone(pulse,'frame',[0,6.48,-8.62])
    r.bone(band,MAG,[0,2.27,-6.41])
    r.mark('Segmented readout',strip(17),(0,6.48,-8.682),3.16,.183,0,LIT)
    b('Powered segment',0,6.48,-8.657,.519,.135,.028,'aqua',bone=pulse)
    b('Charge core',0,6.48,-8.635,.173,.079,.031,'ivory',bone=pulse)
    s('Amber crest',(0,5.623,-15.35),(0,7.042,-9.831),2.93,.325,'orange')
    t('Crown seam',0,6.698,-9.66,3.816,1.102,.948,'ochre','orange',.38)
    c('Liner',3.49,-15.759,2.38,.152,'black')
    c('Chamber',3.49,-15.826,1.844,.089,'void')
    for j in range(3):
        b('Slide ferrule',0,5.778,-8.27+.448*j,2.273,.774,.194,'cold',bone=BONE)
    t('Slide bridge',0,5.825,-4.748,2.722,.71,3.748,'gun','side',.273,BONE)
    b('Piston seam',0,6.174,-4.831,1.446,.073,3.567,'cold',bone=BONE)
    t('Slide cap',0,5.797,-2.716,2.747,.74,.557,'matt','gun',.31,BONE)
    t('Spine base',0,4.793,1.71,3.597,1.785,2.193,'black','cold',.61)
    t('Spine light',0,4.796,1.601,3.668,1.843,.167,'mint','mint',.613,LIT)
    t('Recoil cuff',0,4.689,2.31,3.424,1.733,1.296,'dark','cold',.51)
    b('Rubber back',0,5.427,2.119,2.15,.33,1.003,'black')
    for a in (-1,1):
        b('Front armour',a*1.752,4.429,-12.254,.538,2.082,5.586,'ochre')
        s('Front bevel',(a*1.807,5.036,-15.118),(a*1.807,6.531,-9.605),.561,1.045,'ochre')
        s('Top ramp',(a*1.561,5.557,-15.069),(a*1.561,6.937,-9.762),.36,.365,'orange')
        b('Charge channel',a*1.967,5.141,-10.561,.129,2.46,1.736,'ochre')
        b('Light inset',a*1.808,3.26,-12.554,.421,.598,5.062,'umber')
        b('Receiver spar',a*1.843,3.063,-11.881,.448,.398,6.384,'black')
        path=[(3.113,-14.873),(4.361,-14.213),(4.188,-11.742),(6.743,-10.412)]
        for (y,z),(yy,zz) in zip(path,path[1:]):
            s('Light gasket',(a*2.061,y,z),(a*2.061,yy,zz),.092,.291,'umber')
            s('Zigzag light',(a*2.115,y,z),(a*2.115,yy,zz),.041,.132,'mint',LIT)
        for j in range(4):b('Front plug',a*2.029,3.336,-11.428+.526*j,.115,.487,.33,'cold',-13)
        b('Guide flange',a*1.873,3.01,-8.408,.313,.912,1.268,'gun')
        b('Indicator rail',a*1.949,2.605,-9.619,.195,.826,3.54,'black')
        r.mark('Battery',strip(10),(a*2.059,2.644,-9.672),3.169,.436,a,LIT)
        b('Panel',a*1.96,4.481,-4.433,.144,1.768,3.94,'umber')
        b('Panel rim',a*2.028,4.454,-4.55,.103,1.552,3.41,'ochre')
        b('Serial recess',a*2.067,4.886,-4.953,.099,.548,2.442,'umber')
        r.mark('Caution',letters('CAUTION',13,'honey'),(a*2.124,4.901,-4.945),2.308,.424,a)
        for j in range(3):
            b('Panel rib',a*2.092,4.436-.258*j,-4.952,.083,.135,2.537,'umber')
            b('Panel glint',a*2.108,4.51-.258*j,-4.955,.055,.039,2.49,'orange')
        b('Duct cover',a*1.991,4.457,-2.334,.292,2.155,2.241,'ochre')
        s('Duct taper',(a*1.943,5.23,-1.544),(a*1.943,4.654,-.627),.381,.621,'orange')
        b('Lock cap',a*1.925,4.113,-1.083,.369,1.424,1.347,'ochre')
        for j in range(3):
            b('Duct',a*2.154,4.413,-3.106+.433*j,.073,1.747,.179,'brown',-7)
            b('Duct bevel',a*2.161,4.426,-2.975+.433*j,.076,1.766,.063,'orange',-7)
        b('Butt rib',a*1.182,3.849,5.27,.165,.651,5.299,'umber')
        b('Butt inset',a*1.287,3.893,5.332,.098,.474,4.995,'ochre')
        r.stud(a*1.345,3.857,6.893,.312,'gun')
        r.stud(a*2.146,4.224,-1.147,.251,'umber')
        r.stud(a*2.039,3.572,-12.564,.237,'dark')
    # The spare uses TaCZ's native additional_magazine instancing. The outgoing
    # carrier can be hidden without muting the shared drum and cyan band.
    pivot=list(r.bones[MAG]['pivot'])
    r.bone('rf2_drum_carrier','root',pivot)
    r.bones[MAG]['parent']='rf2_drum_carrier'
    r.bones={'root':r.bones['root'],'rf2_drum_carrier':r.bones['rf2_drum_carrier'],**r.bones}
    r.bone('rf2_drum_gate','root',pivot)
    r.bone('additional_magazine','root',pivot)
    # The body is instanced by the spare magazine. A separate, single set
    # of live bases follows the occupied drum, with an identical local axis.
    r.bone('rf2_payload','root',pivot)
    rotor='rf2_rotor'
    axis=r.bones[rotor]['pivot']
    r.bone('rf2_carousel','rf2_payload',axis)
    seat=Image.new('RGBA',(18,18),(0,0,0,0))
    rim=ImageDraw.Draw(seat)
    for rad,color in [(8,'#191f25'),(7,'#67717b'),(6,'#30363d'),(5,'#10151b'),(3,'#090d12')]:
        rim.ellipse((8-rad,8-rad,9+rad,9+rad),fill=color)
    rim.line((5,2,10,1),fill='#9da3a8')
    rim.line((7,15,12,14),fill='#242c35')
    brass=Image.new('RGBA',(14,14),(0,0,0,0))
    pen=ImageDraw.Draw(brass)
    for rad,color in [(6,'#191c20'),(5,'#86502d'),(4,'#ffbc57'),(3,'#d98731'),(2,'#804c2d'),(1,'#ffe2a0')]:
        pen.ellipse((6-rad,6-rad,7+rad,7+rad),fill=color)
    pen.line((3,3,6,2),fill='#ffebac')
    # Chamber 5 is at twelve o'clock in a full drum. Radius = bore Y - hub Y.
    for i in range(6):
        socket='rf2_chamber_'+str(i)
        a=radians(150+60*i)
        x,y=1.22*cos(a),axis[1]+1.22*sin(a)
        r.bone(socket,'rf2_carousel',axis)
        # Keep both decals on the bearing face (Z -2.56), a texel fraction
        # apart to prevent flicker even when viewed at a shallow angle.
        r.mark('Empty breech',seat,(x,y,-2.552),.99,.99,0,rotor)
        r.mark('40 mm base',brass,(x,y,-2.543),.79,.79,0,socket)
    # Two raised pawls between sockets make the last, empty turn readable.
    for side in (-1,1):
        b('Index lug',1.754*side,2.27,-2.55,.258,.392,.176,'side' if side<0 else 'ochre',bone=rotor)
    # The drum and its illuminated ring turn and leave together.
    c('Magazine band',2.27,-6.428,5.103,.419,'brown',bone=MAG)
    c('Charge band',2.27,-6.421,5.158,.167,'mint',bone=band)
    c('Recessed drive',2.27,-2.344,1.007,.213,'side',bone=rotor)
    for j in range(8):
        angle=j*45
        x,y=sin(radians(angle)),cos(radians(angle))
        for k in range(3):
            b('Magazine slot',2.509*x,2.27+2.509*y,-4.462+.309*k,1.259-.211*k,.082,.172,'umber',rz=-angle,bone=MAG)
    t('Extension socket',0,3.797,7.521,2.51,1.932,1.175,'dark','cold',.367)
    for z in (8.288,8.854,9.42):
        c('Extension ring',3.74,z,1.538,.252,'gun')





