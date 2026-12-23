import numpy as np, wave, pathlib
root=pathlib.Path(__file__).resolve().parents[2]
sr=48000
out=np.zeros((sr*24,2))
rng=np.random.default_rng(20)
def add(start,a,pan=0):
    i=int(sr*start); a=a[:len(out)-i]
    if len(a):out[i:i+len(a)]+=a[:,None]*np.array([1-pan,1+pan])[None,:]
def note(start,m,d=.42,v=.1,pan=0,sound=0):
    t=np.arange(int(sr*d))/sr; f=440*2**((m-69)/12); q=2*np.pi*f*t
    w=np.sin(q)+.22*np.sin(2*q)+.08*np.sin(q*3) if sound==0 else np.sin(q)+.25*np.sin(3.01*q)*np.exp(-t*8)+.14*np.sin(5.02*q)*np.exp(-t*15)
    a=w*np.minimum(t/.005,1)*np.exp(-t*(4.4 if sound else 5)/d)*np.minimum(1,(d-t)/.025)*v
    add(start,a,pan)
    if sound:add(start+.115,a*.14,-pan)
def noise(s,d,v,p=0):
    t=np.arange(int(sr*d))/sr
    a=rng.normal(0,1,len(t));add(s,np.diff(a,prepend=0)*np.exp(-t*6/d)*v,p)
def pop(s,f,v=.11,up=False):
    t=np.arange(int(sr*.16))/sr;add(s,v*np.sin(2*np.pi*f*(t+(-1 if not up else 1)*t*t*2.6))*np.exp(-32*t)*np.minimum(1,t*800))
chords=[[48,64,67,71],[45,60,64,67],[41,60,64,69],[43,59,62,69],[48,64,67,72],[45,60,64,67],[41,60,64,69],[43,59,62,67],[41,60,64,69],[43,59,62,67],[45,60,64,67],[48,60,64,67]]
mel=[[76,79,81,79],[74,72,0,67],[69,72,76,0],[74,0,71,67],[76,79,81,84],[79,76,0,0],[0,0,74,76],[79,0,0,0],[72,76,79,81],[83,79,74,71],[72,0,79,76],[74,72,0,0]]
for i,(bass,*ch) in enumerate(chords):
    s=i*2
    for k in range(4):
        z=s+k*.5
        if 10.95<=z<12.65 or z>=23:continue
        if k%2==0:
            pop(z,81,.13);note(z,bass+(7 if k==2 else 0),.69,.14)
        else:noise(z,.09,.028)
        noise(z+.285,.065,.012,.24)
        for n,m in enumerate(ch):note(z+.245+n*.015,m,.25,.037,(n-1)*.25)
        if mel[i][k]:note(z,mel[i][k],.68,.079,(-1)**k*.15,1)
for i in range(6):pop(3.55+(i+1)/5,480+35*i,.068)
for s in [5.18,6,13.63]:pop(s,660,.13,True)
for j in range(25):
    s=7.12+j*.149;noise(s,.043,.045,(-1)**j*.4);pop(s,340+(j%3)*48,.05)
for s in [11.12,11.57,12.16]:
    for m,v in [(88,.14),(95,.055),(100,.035)]:note(s,m,1.05,v,0,1)
for i,m in enumerate([72,76,79,84]):note(14+i*.105,m,.83,.102,0,1)
for i in range(4):pop(18.76+i*.095,420+i*122,.088,True)
for i,m in enumerate([76,79,84]):note(21+i*.14,m,1.4,.09,0,1)
for m in [48,60,64,67,72]:note(23,m,.94,.078)
out=np.tanh(out*1.6);out*=.85/np.max(np.abs(out))
with wave.open(str(root/'.local/promo/music.wav'),'wb') as w:
    w.setparams((2,2,sr,0,'NONE',''));w.writeframes((out*32767).astype('<i2').tobytes())
