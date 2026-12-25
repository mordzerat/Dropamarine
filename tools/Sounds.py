"""Synthesise the battle sounds Starsector does not ship: explosions, collapse, flames and engines.
The two fuel explosions are maintained separately and stay intact.
Run with Blender 5.2, which brings numpy and an Ogg Vorbis encoder."""
import sys
from pathlib import Path
import numpy as np
import aud
RATE=44100
out=Path(__file__).resolve().parent.parent/'sounds/dropamarine'
R=np.random.default_rng(71)
def time(n):return np.arange(round(n*RATE))/RATE
def band(n,lo,hi,slope=2.):
    """Noise between two frequencies. Repeats without a seam, because it is built in the frequency domain."""
    size=round(n*RATE);f=np.fft.rfftfreq(size,1/RATE)+1e-6
    gain=1/np.sqrt(1+(lo/f)**(2*slope))/np.sqrt(1+(f/hi)**(2*slope))
    x=np.fft.irfft(gain*np.exp(2j*np.pi*R.random(f.size)),size)
    return x/np.abs(x).max()
def fall(t,tau,attack=.002):return np.exp(-t/tau)*np.minimum(1,t/attack)
def sweep(t,start,end,tau):return np.sin(2*np.pi*np.cumsum(end+(start-end)*np.exp(-t/tau))/RATE)
def late(x,delay,n):
    y=np.zeros(n);i=int(delay*RATE);m=min(n-i,x.size);y[i:i+m]=x[:m];return y
def grains(n,count,lo,hi,start,spread,size=(.004,.03)):
    """Bits of debris landing, thinning out over time."""
    y=np.zeros(round(n*RATE))
    for _ in range(count):
        at=start+R.exponential(spread);tau=R.uniform(*size);g=band(.12,*sorted((R.uniform(lo,hi),R.uniform(lo,hi)*1.8)))
        i=int(at*RATE)
        if i+g.size<y.size:y[i:i+g.size]+=g*np.exp(-time(.12)/tau)*R.uniform(.15,1)*np.exp(-(at-start)/(spread*2.5))
    return y
def hall(x,tau,wet,bright):
    n=x.size;tail=band(n/RATE,60,bright)*np.exp(-np.arange(n)/RATE/tau)
    y=np.fft.irfft(np.fft.rfft(x,2*n)*np.fft.rfft(tail,2*n),2*n)[:n]
    return x+wet*y/max(1e-9,np.abs(y).max())*np.abs(x).max()
def save(name,make,peak=.89,loop=False):
    sides=[]
    for side in range(2):sides.append(make())
    y=np.stack(sides,1)
    if not loop:
        # Both ears share the punch. Only the tails differ.
        mid=y.mean(1,keepdims=True);y=.72*mid+.45*y
        fade=int(.08*RATE);y[-fade:]*=np.linspace(1,0,fade)[:,None]
    y=y/np.abs(y).max()*peak
    path=out/f'{name}.ogg'
    aud.Sound.buffer(y.astype(np.float32),RATE).write(str(path),RATE,aud.CHANNELS_STEREO,aud.FORMAT_S16,aud.CONTAINER_OGG,aud.CODEC_VORBIS,160000)
    print(name,round(len(y)/RATE,2),'s rms',round(float(np.sqrt((y**2).mean())),3),path.stat().st_size)
def blast(size,seed):
    """One explosion from size 0 (grenade) to 1 (ammunition dump)."""
    phase=R.uniform(0,1,8)
    def make():
        n=1.1+2.1*size;t=time(n);k=1+seed*.09
        crack=band(n,1500,9000)*fall(t,.012+.012*size,.0004)
        body=band(n,130,1500/k)*fall(t,.07+.12*size)
        low=band(n,30,190/k)*fall(t,.18+.42*size,.006)
        thump=sweep(t,(135-55*size)/k,(44-14*size)/k,.05+.05*size)*fall(t,.13+.28*size,.003)
        roll=band(n,25,320)*(np.exp(-((t-.25-.35*size)/(.16+.35*size))**2))*(.7+.3*np.sin(2*np.pi*(5+phase[0]*3)*t))
        x=np.tanh(2.6*(.75*crack+1.0*body+1.2*low+1.25*thump))+(.22+.4*size)*roll
        x+=.35*grains(n,int(10+50*size),500,4200,.12,.22+.4*size)
        return hall(x,.22+.5*size,.3+.2*size,1300)
    return make
def collapse():
    n=3.6;t=time(n);shape=np.minimum(1,t/.12)*np.exp(-np.maximum(0,t-.7)/.75)
    rumble=band(n,24,240)*shape*(.65+.35*band(n,3,11))
    grind=band(n,250,1700)*shape*(.4+.6*np.abs(band(n,6,24)))
    drops=sum(late(sweep(time(.5),R.uniform(70,110),34,.05)*fall(time(.5),.11),d,t.size)*g for d,g in ((.05,1),(.38,.8),(.72,.9),(1.15,.55),(1.6,.35)))
    x=np.tanh(1.8*(1.1*rumble+.5*grind+.8*drops))
    x+=.6*grains(n,150,260,2600,.15,.75,(.006,.035))+.16*grains(n,60,3500,8500,.1,.5,(.004,.02))
    return hall(x,.4,.25,1500)
def liftoff():
    n=4.6;t=time(n);rise=np.minimum(1,t/.8)**1.5*np.exp(-np.maximum(0,t-1.6)/.95)
    jet=band(n,180,2600)*(.4+.6*np.minimum(1,t/1.4));low=band(n,28,170)
    whine=np.sin(2*np.pi*np.cumsum(310+620*np.minimum(1,t/2)**1.4)/RATE)+.5*np.sin(2*np.pi*np.cumsum(466+930*np.minimum(1,t/2)**1.4)/RATE)
    return np.tanh(1.5*rise*(.8*jet+1.2*low*(.8+.2*band(n,4,16))+.07*whine))
def flame():
    n=2.;roar=band(n,70,900,1.5)*(.72+.28*band(n,3,13));hiss=band(n,1800,6000)*(.6+.4*band(n,8,30))
    return np.tanh(1.6*roar+.3*hiss)
if __name__=='__main__':
    out.mkdir(parents=True,exist_ok=True)
    for i in range(3):save(f'burst_{i+1}',blast(.12+.05*i,i),.8)
    for i in range(3):save(f'blast_{i+1}',blast(.55+.08*i,i),.88)
    for i in range(2):save(f'collapse_{i+1}',collapse)
    save('liftoff',liftoff,.85);save('flame_loop',flame,.6,True)
