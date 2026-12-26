"""Original one-shot effects for the public edition. No sampled audio inputs.

Run this optional tool to replace the field effects and weapon foley. The
included Vorbis assets are used verbatim by normal builds. Timing in seconds.
"""
from pathlib import Path
import numpy as np
from scipy import signal
import soundfile as sf
import io,zlib
ROOT=Path(__file__).resolve().parents[1]
SR=48000
GUN=ROOT/'RF2_Armory/assets/rf2/tacz_sounds'
FIELD=ROOT/'RF2_Reticles/resources/assets/rf2_reticles/sounds'
def path(key):
    if key.startswith('fx/'):return FIELD/(key[3:]+'.ogg')
    return GUN/(key+'.ogg')

def stable_vorbis(key,samples,trial=0):
    buf=io.BytesIO()
    sf.write(buf,samples,SR,format='OGG',subtype='VORBIS')
    # libsndfile assigns a different stream serial at every write. Normalize
    # the serial for each independent effect and refresh Ogg page checksums.
    data=bytearray(buf.getvalue())
    serial=zlib.crc32(key.encode()).to_bytes(4,'little')
    k=0
    while k<len(data):
        assert data[k:k+4]==b'OggS'
        segs=k+27+data[k+26]
        end=segs+sum(data[k+27:segs])
        data[k+14:k+18]=serial
        data[k+22:k+26]=bytes(4)
        crc=0
        for b in data[k:end]:
            crc^=b<<24
            for _ in range(8):crc=((crc<<1)^(0x04c11db7 if crc&0x80000000 else 0))&0xffffffff
        data[k+22:k+26]=crc.to_bytes(4,'little')
        k=end
    decoded,sr=sf.read(io.BytesIO(data))
    if np.max(abs(decoded))>.962 and trial<4:
        return stable_vorbis(key,samples*(.92/np.max(abs(decoded))),trial+1)
    assert sr==SR and len(decoded)==len(samples) and .02<abs(decoded).max()<.995
    return data

def filt(x,band,poles=2):
    return signal.sosfilt(signal.butter(poles,band,btype='bandpass',output='sos',fs=SR),x)
class Cue:
    def __init__(self,key,duration):
        self.key=key
        self.rand=np.random.default_rng(zlib.crc32(('rf2-'+key).encode()))
        self.y=np.zeros(round(duration*SR))
    def span(self,at,duration):
        k=max(0,round(at*SR))
        out=self.y[k:k+round(duration*SR)]
        return out,np.arange(len(out))/SR
    def noise(self,n,low,high):
        z=filt(self.rand.normal(size=n),(low,high))
        return z/(1e-8+np.mean(z*z)**.5)
    def wash(self,at,amp,attack,decay,lo,hi,rough=0):
        out,t=self.span(at,decay*7+attack)
        if len(t)<4:return
        env=-np.expm1(-t/attack)*np.exp(-t/decay)
        if rough:env*=np.maximum(.10,1+rough*self.noise(len(t),13,67))
        out+=amp*self.noise(len(t),lo,hi)*env
    def slide(self,at,amp,attack,decay,a,b,sweep,grain=0):
        out,t=self.span(at,decay*7+attack)
        if len(t)<4:return
        f=b+(a-b)*np.exp(-t/sweep)
        if grain:f*=1+grain*self.noise(len(t),47,146)
        out+=amp*(-np.expm1(-t/attack))*np.exp(-t/decay)*np.sin(2*np.pi/SR*np.cumsum(f))
    def room(self,time,level,tone=6200):
        # Early arrivals from several directions, followed by a diffuse,
        # progressively darker field. No repeated shot samples in a burst.
        n=round(time*SR)
        t=np.arange(n)/SR
        ir=(self.noise(n,260,tone)*np.exp(-10*t/time)+.64*self.noise(n,92,1070)*np.exp(-6*t/time))
        ir*=np.clip((t-.009)/.026,0,1)
        ir*=.75/(np.linalg.norm(ir)+1e-10)
        for offset,gain in ((.012,.19),(.023,-.24),(.036,.25),(.062,.19),(.093,-.28),(.135,.16),(.227,-.095)):
            i=round((offset+self.rand.uniform(-.002,.002))*SR)
            if i<n:ir[i]+=gain
        a=filt(self.y,(112,tone))
        self.y+=level*signal.fftconvolve(a,ir)[:len(a)]
    def hit(self,at,gain,pitch=1,body=.55):
        # Two metal edges collide and excite several damped modes.
        j=pitch*self.rand.uniform(.93,1.06)
        self.wash(at,gain*.84,.00022,.0051,1400*j,8700*j)
        self.wash(at+.0008,gain*.45,.0006,.010,330*j,2050*j)
        self.wash(at+.002,gain*body,.0019,.0175,132*j,610*j)
        for f,level,d in ((836,.31,.014),(1673,.21,.028),(3488,.14,.036),(4522,.11,.023),(6734,.07,.009)):
            self.slide(at+.0003,level*gain,.00027,d,f*j*1.028,f*j,.0011,.0007)
    def rack(self,at,gain,pitch=1,d=.085):
        self.wash(at,gain*.47,.012,d*.52,1540,7470,.6)
        self.wash(at+.01,gain*.42,.009,d*.78,355,1490,.36)
        for p in (.11,.18,.38,.49,.72):
            self.hit(at+p*d,gain*.12,pitch*1.24,.28)
        self.hit(at+d,gain,pitch,.9)
        self.hit(at+d+.009,gain*.4,pitch*1.17,.32)
    def finish(self,peak,drive=1.1):
        x=filt(self.y,(39,15700))
        x=np.tanh(x*drive)
        x=filt(x,(32,16200),1)
        x*=np.minimum(1,np.linspace(len(x)/(.022*SR),0,len(x)))
        x[:12]*=np.linspace(0,1,12)
        x*=peak/max(abs(x))
        f=path(self.key)
        data=stable_vorbis(self.key,x)
        f.parent.mkdir(parents=True,exist_ok=True)
        f.write_bytes(data)
        return x

# duration, low resonance, impact decay, snap, plate level, room level, peak
PROFILE={
 'pistol':(.94,84,.089,1.15,1.01,.78,.805),
 'machine_pistol':(.19,145,.032,1.17,.55,.3,.49),
 'assault_rifle':(1.04,103,.060,1.15,.91,.52,.65),
 'nicw':(.31,145,.038,.78,.7,.45,.615),
 'hmg':(.76,93,.077,.55,1.3,.46,.75),
 'silenced_smg':(.57,165,.027,.18,.20,.78,.32),
 'nano_mp':(.25,177,.027,.68,.72,.24,.575),
 'sniper_rifle':(1.52,117,.092,1.63,.9,.76,.736),
 'precision_rifle':(.94,139,.067,1.47,.73,.89,.68),
 'shotgun':(1.04,91,.12,.72,1.18,.67,.78),
 'shotgun/incendiary':(1.21,92,.129,.84,1.14,.58,.77),
 'mkap97/launch':(1.33,101,.117,.43,1.16,.65,.79),
 'nano_gl':(1.48,111,.116,.43,1.2,.64,.79),
 'nicw/alt_fire':(.93,74,.089,.49,.95,.39,.74),
 'wasp':(2.45,79,.181,.81,1.08,.88,.85)}
def fire(name):
    if name=='railgun':return discharge()
    duration,hz,decay,snap,bass,space,peak=PROFILE[name]
    q=Cue(name if '/' in name else name+'/fire',duration)
    quiet=name=='silenced_smg'
    plasma=name in ('nano_mp','nicw')
    frag=name.startswith('shotgun')
    heavy=name in ('nano_gl','mkap97/launch','nicw/alt_fire')
    missile=name=='wasp'
    # A dry release, a steep pressure front and a resonating low shell.
    q.hit(0,.09 if quiet else .36,.63 if heavy else 1.12,.31)
    dt=.013 if heavy or missile else .0024
    q.wash(dt,snap*.91,.00035,.013,1760,10700)
    q.wash(dt+.001,snap*.87,.00085,.024,590,3120)
    q.wash(dt+.0008,.62*bass,.0009,decay*.53,hz*.78,hz*3.7,.17)
    q.wash(dt+.004,bass*1.13,.003,decay,hz*.57,hz*1.72,.21)
    q.slide(dt,bass*1.34,.0004,decay*.64,hz*3.82,hz*.73,.009,.13)
    q.slide(dt+.01,bass*.66,.003,decay*1.2,hz*1.35,hz*.55,.026,.24)
    if not quiet:
        q.wash(dt+.009,.30*snap,.002,decay*.96,1490,8230,.38)
        q.wash(dt+.008,.29,.003,decay*1.53,188,1150,.41)
    if name=='pistol':
        q.slide(.008,.48,.0007,.027,992,346,.009,.025)
        q.hit(.067,.37,.87)
        q.wash(.179,.54,.018,.072,63,421,.28)
        q.wash(.038,.52,.003,.069,45,110,.19)
        q.wash(.020,.26,.002,.038,970,7900,.18)
        q.wash(.183,.23,.008,.057,674,4610,.3)
    if name=='assault_rifle':
        q.hit(.023,.46,1.04);q.hit(.073,.34,1.26)
        q.wash(.014,.88,.012,.057,55,211,.35)
        q.wash(.037,.18,.006,.060,900,6910,.43)
    if name=='hmg':
        q.rack(.030,.35,.61,.055)
        q.hit(.105,.34,.54,.84)
        q.wash(.221,.25,.041,.065,101,287,.28)
    if name=='machine_pistol':q.hit(.049,.52,1.12)
    if quiet:
        q.slide(.002,.66,.0005,.034,2380,225,.010,.019)
        q.slide(.013,.17,.001,.07,1068,150,.020,.028)
        q.wash(.036,.042,.003,.076,800,6910,.4)
        q.hit(.035,.13,1.23)
    if plasma:
        scale=.32 if name=='nicw' else .24
        q.slide(.001,1.28,.001,.090*scale,3100,255,.054*scale,.018)
        q.slide(.018,.81,.003,.041,870 if name=='nicw' else 1340,172,.011,.008)
        q.wash(.017,.47,.002,.035,100,197,.31)
        q.slide(.008,.48,.001,.099*scale,4830,559,.040*scale,.06)
        q.wash(.016,.69,.003,.100*scale,1145,7700,.42)
    if frag:
        for i in range(7):
            a=q.rand.uniform(.002,.036)
            q.wash(a,.62,.0003,.024,680,6730,.22)
        q.wash(.037,1.24,.013,.135,60,134,.28)
        q.wash(.048,.56,.005,.126,174,2570,.32)
        q.wash(.138,1.69,.008,.067,61,141,.39)
        q.slide(.130,.85,.012,.089,332,68,.041,.11)
        q.rack(.288,.53,.65,.10)
        q.hit(.424,.69,.64,1.08)
        if 'incendiary' in name:
            q.wash(.013,.43,.028,.285,1452,8640,.45)
            for a in q.rand.uniform(.05,.76,32):
                q.wash(a,.35,.00018,.007,968,10042)
    if name in ('sniper_rifle','precision_rifle'):
        q.wash(.018,1.12,.003,.056,1610,7830,.24)
        q.wash(.109,.51,.014,.082,216,3000,.24)
        if name=='sniper_rifle':
            q.rack(.455,.49,.84,.086);q.hit(.651,.25,1.14)
            q.rack(.964,.23,.79,.093);q.hit(1.223,.39,.69)
        else:
            q.slide(.417,.11,.005,.12,844,346,.086,.009)
            q.hit(.512,.23,.9)
    if heavy:
        q.hit(.004,.83,.58,.77)
        q.slide(.017,1.02,.004,.124,482,94,.054,.036)
        q.wash(.094,1.16,.023,.113,61,145,.29)
        q.wash(.074,.39,.024,.166,2200,7280,.21)
        if name!='nicw/alt_fire':
            q.rack(.411,.38,.57,.115);q.hit(.615,.47,.50,1)
            q.hit(1.008,.12,.6)
            q.wash(.891,.12,.048,.075,474,3218,.32)
    if missile:
        q.slide(.044,.69,.008,.327,275,49,.242,.08)
        q.wash(.024,.91,.044,.286,594,8850,.23)
        q.wash(.123,.85,.06,.265,61,1340,.39)
        q.wash(.18,.67,.05,.321,86,342,.3)
        q.wash(.384,.34,.054,.389,902,4160,.35)
    q.y=np.tanh(q.y*(.78 if plasma else .82))
    if name in ('hmg','assault_rifle','machine_pistol','nano_mp','nicw'):
        q.y=np.tanh(q.y*.76)
    if name in ('pistol','shotgun','hmg','assault_rifle'):
        q.y+=(.30 if name=='pistol' else .22 if name=='hmg' else .34 if name=='assault_rifle' else .53)*filt(q.y,(52,156),2)
    q.room(duration*.86,space,3950 if quiet else 8180 if name=='sniper_rifle' else 5800)
    if name=='shotgun':
        q.wash(.182,.17,.022,.137,840,4270,.46)
    if name=='hmg':q.wash(.036,.19,.003,.067,1360,5120,.38)
    q.finish(peak,1.00 if quiet else .76 if name in ('hmg','assault_rifle','machine_pistol','nano_mp','nicw','precision_rifle','sniper_rifle') else 1.05)
def discharge():
    # Fast electrostatic release. Slide all the way past the listener, with
    # a much quieter second strand in the tail. No ballistic blast layer.
    q=Cue('railgun/fire',1.17)
    q.wash(.000,.095,.0011,.009,3080,9860)
    q.slide(.000,.20,.0018,.017,730,3360,.024,.003)
    q.slide(.010,.70,.009,.093,3720,237,.058,.006)
    q.slide(.013,.40,.011,.092,5460,416,.058,.012)
    q.slide(.013,.28,.008,.094,2146,180,.066,.021)
    q.slide(.048,.19,.008,.097,2431,207,.067,.009)
    # Short, band-limited turbulent wake following the frequency sweep.
    t=np.arange(len(q.y))/SR
    f=335+3740*np.exp(-t/.071)
    for i in range(12):
        freq=f*q.rand.uniform(.64,1.48)*(1+q.noise(len(t),38,370)*.079)
        env=.097*(-np.expm1(-t/.014))*np.exp(-t/.119)
        q.y+=np.sin(2*np.pi*np.cumsum(freq)/SR+q.rand.uniform(0,6.28))*env
    q.wash(.006,.18,.006,.044,3850,9900,.19)
    q.wash(.028,.156,.032,.047,1208,4102,.24)
    q.wash(.064,.14,.046,.074,298,1140,.21)
    q.slide(.100,.21,.015,.065,538,144,.047,.09)
    q.wash(.12,.065,.022,.139,2180,6610,.43)
    q.slide(.123,.108,.013,.133,1648,372,.098,.012)
    q.slide(.178,.074,.011,.132,1170,301,.123,.013)
    q.wash(.166,.069,.023,.135,347,1650,.46)
    for a in q.rand.uniform(.098,.51,28):
        q.wash(a,.07*np.exp(-3*a),.00027,.007,3115,11300,.28)
    q.y=filt(q.y,(108,11900))
    q.room(.96,.41,8100)
    q.finish(.705,1.44)

# Mechanical cue points follow the animation clips, including lever travel.
# k latch, u withdrawal, m insertion, b bolt, c belt, p pneumatic connector.
LOADS={
 'pistol':(1.935,.50,1.08,'k.47 u.49 m1.16 k1.29 b1.385 k1.702'),
 'machine_pistol':(1.86,.44,1.29,'u.29 m1.035 k1.23 b1.34'),
 'nano_mp':(1.65,.28,1.12,'p.212 m1.11 k1.25 p1.53'),
 'nicw':(1.935,.48,1.04,'k.35 u.443 m1.33 k1.478 b1.724'),
 'nicw/alt_reload':(1.935,.47,.87,'k.473 u.58 m1.27 b1.43'),
 'shotgun':(2.69,.57,.80,'u.77 k1.38 k1.47 m1.68 k1.96 b2.077 k2.314 b2.498'),
 'assault_rifle':(3.271,.44,1.17,'u.232 m1.617 k1.76 b2.31 k2.46'),
 'silenced_smg':(2.993,.40,1.11,'k.504 u.64 k.748 k1.664 m1.834 k2.015 b2.366 k2.65 b2.756'),
 'sniper_rifle':(3.309,.40,.96,'u.81 k.89 k1.37 m1.52 k2.301 b2.38 k2.496'),
 'hmg':(4.557,.48,.69,'u.572 k1.64 k1.742 c2.18 c2.34 c2.48 m2.57 c2.83 c3.04 c3.30 k3.726 b3.834 k4.0 b4.122'),
 'nano_gl':(2.533,.41,.98,'u.39 k.808 m1.61 b2.154'),
 'mkap97/load':(3.70,.47,.77,'u.398 k.95 m2.36 b2.783 k2.912 c3.137 b3.25'),
 'wasp':(2.65,.43,.67,'u.782 m1.759 p1.87')}
def reload(name):
    duration,peak,pitch,events=LOADS[name]
    q=Cue(name if '/' in name else name+'/reload',duration)
    for event in events.split():
        k=event[0];a=float(event[1:])
        if k=='k':
            q.hit(a,.44,pitch,.62);q.hit(a+.017,.20,pitch*1.17)
        elif k=='u':
            q.wash(a-.20,.076,.044,.110,400,4600,.31)
            q.rack(a-.077,.63,pitch*1.18,.079)
            q.hit(a+.035,.37,pitch*.79)
            q.wash(a+.012,.079,.024,.074,470,3480,.52)
        elif k=='m':
            q.wash(a-.175,.108,.062,.081,332,3520,.39)
            q.hit(a,.63,pitch*.87,.87);q.hit(a+.021,.68,pitch*1.22)
            q.wash(a+.008,.23,.002,.037,128,551,.14)
            q.hit(a+.047,.31,pitch*1.36)
        elif k=='b':
            q.rack(a-.062,.76,pitch,.062);q.hit(a+.016,.51,pitch*.86,.58)
            q.wash(a+.002,.22,.0007,.018,91,543)
        elif k=='c':
            for i in range(3):
                q.hit(a+i*.031,.30,pitch*(1.5-i*.23))
                q.wash(a+i*.031,.12,.004,.02,800,7430,.4)
        elif k=='p':
            q.slide(a-.096,.38,.043,.081,160,285,.063,.026)
            q.hit(a,.5,pitch,.81)
            q.slide(a+.008,.29,.005,.051,560,193,.026,.015)
    q.y=filt(q.y,(490 if name in ('pistol','machine_pistol','nicw','silenced_smg','assault_rifle') else 230,11520))
    q.y+=.60*filt(q.y,(2370,9540))
    q.room(.18,.19,6500)
    q.finish(peak,.79)

# Small cues are separate assets so volume and timing are still controlled
# individually by the item's track and the server's item use events.
SMALL={
 'pistol/draw':(.355,.30,.046,.156,.251),
 'pistol/holster':(.31,.16,.024,.167),
 'pistol/empty':(.127,.40,.035),
 'pistol/grip':(.294,.105,.035,.152),
 'pistol/ease':(.163,.117,.03),
 'pistol/return':(.275,.185,.043,.105),
 'nano_mp/draw':(.56,.18,.253,.342,.518),
 'nicw/check':(.253,.15,.004,.153),
 'nicw/check_gl':(.283,.15,.013,.146),
 'railgun/draw':(.53,.21,.38),
 'railgun/holster':(.31,.11,.205),
 'railgun/brace':(.489,.095,.068,.191,.265),
 'railgun/lift':(.49,.14,.366),
 'railgun/lock':(.752,.39,.20),
 'railgun/withdraw':(.61,.19,.088,.209),
 'railgun/reload':(.69,.31,.37,.491),
 'railgun/seat':(.477,.39,.373),
 'fx/attach':(.16,.31,.027),
 'fx/cast':(.407,.37,.224),
 'fx/skip':(.166,.32,.002),
 'fx/pin':(.238,.59,.003,.166),
 'fx/select':(.134,.38,.024)}
def small(key):
    duration,peak,*stamps=SMALL[key]
    q=Cue(key,duration)
    if key.startswith('railgun'):
        q.wash(.005,.13,.044,duration*.33,55,339,.3)
        q.slide(.001,.27,.033,duration*.41,85,161 if key.endswith(('reload','lift','draw')) else 54,.125,.036)
        for a in stamps:
            q.wash(a,.65,.006,.052,54,219,.29)
            q.hit(a,.26,.66,.93);q.slide(a,.65,.004,.046,422,68,.016,.023)
    elif key=='fx/cast':
        q.wash(.004,.25,.10,.156,270,1140,.27)
        q.wash(.105,.36,.086,.122,576,3800,.17)
        q.slide(.07,.13,.08,.117,235,74,.141,.23)
        q.hit(.112,.102,.8)
    elif key=='fx/pin':
        q.hit(.001,.84,1.19)
        q.wash(.014,.28,.018,.04,3540,10800,.6)
        q.hit(.154,.53,1.54);q.hit(.176,.28,1.41)
        q.slide(.16,.23,.001,.033,4168,4065,.006,.001)
    elif key=='fx/select':
        q.hit(.018,.54,1.22)
        q.slide(.029,.67,.001,.022,1844,2260,.008,.004)
        q.slide(.026,.19,.003,.020,916,1204,.023)
    elif key=='fx/skip':
        q.hit(.001,.57,.73,.73)
        q.slide(.002,.74,.001,.023,377,92,.008,.014)
        q.wash(.005,.32,.002,.021,105,500,.39)
    else:
        pitch=1.22 if key.endswith('empty') else .88 if key.endswith(('gl','holster','grip')) else 1.04
        q.wash(0,.106,.033,.064,250,2560,.42)
        for a in stamps:
            q.hit(a,.47,pitch);q.hit(a+.012,.24,pitch*.89)
    q.room(.16,.28);q.finish(peak)
def shock():
    q=Cue('fx/arc',1.173)
    for a in (0,.14,.31,.75,.93):
        q.wash(a,.52,.003,.055,1440,9100,.59)
        q.slide(a,.51,.001,.073,3270,209,.049,.12)
        q.wash(a+.04,.38,.006,.12,120,1020,.73)
    for a in q.rand.uniform(0,.98,37):
        q.wash(a,.54,.00022,.004,2120,10700)
    q.slide(.022,.42,.005,.32,117,64,.49,.14)
    q.room(.26,.57)
    q.finish(.75)
def build():
    discharge()
    for name in PROFILE:fire(name)
    for key in SMALL:small(key)
    for name in LOADS:reload(name)
    shock()
    print(len(PROFILE)+len(SMALL)+len(LOADS)+2,'independent effects at',SR,'Hz')
if __name__=='__main__':build()
