"""Create the spider's dry mechanical cue. This is a one-shot game sound effect.
Like other optional OGG source passes, run explicitly. Normal builds use the packaged bytes.
"""
from pathlib import Path
import numpy as np
from scipy import signal
import soundfile as sf

def spring():
    sr=48000
    t=np.arange(int(.274*sr))/sr
    rng=np.random.default_rng(3465)
    noise=rng.normal(0,1,t.size)
    grain=signal.sosfilt(signal.butter(3,[650,6100],fs=sr,btype='bandpass',output='sos'),noise)
    mid=signal.sosfilt(signal.butter(3,[270,1450],fs=sr,btype='bandpass',output='sos'),noise)
    sound=np.zeros_like(t)
    for when,gain,f in ((.002,.7,560),(.029,.4,710),(.163,1,449),(.183,.44,892)):
        a=t-when
        env=np.where(a>0,(1-np.exp(-a*3200))*np.exp(-a*85),0)
        body=(.7*np.sin(2*np.pi*f*a)+.44*np.sin(2*np.pi*f*2.36*a)+.23*np.sin(2*np.pi*f*4.87*a))
        sound+=env*gain*(.65*grain+.92*mid+.76*body)
    # Narrow motor friction rising as the legs retract.
    u=np.clip((t-.021)/.149,0,1)
    carrier=signal.chirp(t,f0=285,t1=.171,f1=1720,method='quadratic')
    overtone=signal.chirp(t,f0=721,t1=.171,f1=3370,method='quadratic')
    sound+=(.16*grain+.31*mid+.18*carrier+.086*overtone)*np.sin(u*np.pi)**.75
    sound*=.81/np.max(np.abs(sound))
    return sound.astype(np.float32),sr

if __name__=='__main__':
    buf,rate=spring()
    dest=Path(__file__).resolve().parents[1]/'RF2_Reticles/resources/assets/rf2_reticles/sounds/spring.ogg'
    sf.write(dest,buf,rate,format='OGG',subtype='VORBIS')
