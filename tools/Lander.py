"""Bake the heavy dropship, its wreck and the spaceport structures in Blender 5.2. 64 pixels per map cell."""
import sys, random
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parent))
import Props as p
from Props import f, c, bpy, s, camera, out, slab, disk, bar, ball, pi, cos, sin, tilt
from Props import black, steel, shell, ivory, bronze, slate, glass, lit, gold, red, soot, char, concrete, dust, trim, ember, paint, rubble
R=random.Random(17)
hull=f.finish('Lander hull','6e7a80',.3)
dark=f.finish('Lander plating','4c565d',.3)
teal=f.finish('Fleet teal','2f8f92',.2)
heat=f.finish('Burnt engine','5a4438',.35)
glow=f.finish('Landing glow','6ff0ff',.1,2.4)
deck=f.finish('Deck plate','3a4147',.3)

def plates(x,y,z,w,d,n,m):
    for i in range(n):slab(x+R.uniform(-w,w)*.42,y+R.uniform(-d,d)*.4,z,R.uniform(.5,1.5),R.uniform(.3,.9),.05,R.choice(m),.02)

def lander(intact=True):
    # 15 cells long, nose along +x. The bay is 12 x 4.6 cells: five tanks, five mechs and a company of infantry.
    slab(-.6,0,.5,12.4,5.2,1.5,hull,.3);slab(-.8,0,1.95,11,4.2,.45,dark,.25);slab(-1,0,2.38,9.4,3.2,.14,hull,.12)
    slab(5.9,0,.5,1.8,4.3,1.15,hull,.35);slab(6.5,0,1.5,1,2.2,.3,glass,.2);slab(5.7,0,1.62,1,2.6,.34,dark,.16)
    for j in (-1,1):
        slab(-1,j*2.74,.7,10.6,.34,1,dark,.08);slab(.2,j*2.05,2.4,7,.16,.07,teal,.02)
        # Wing roots and four tilting engines.
        for x in (-4.6,3):
            slab(x,j*3.5,.95,2.3,1.9,.5,dark,.16)
            slab(x-.1,j*4.45,.6,3.4,1.35,1.2,hull,.4);slab(x+.2,j*4.45,1.78,1.9,.85,.12,dark,.08)
            disk(x-.95,j*4.45,1.75,.5,.14,heat);disk(x-.95,j*4.45,1.88,.36,.04,glow if intact else soot)
            disk(x+.8,j*4.45,1.8,.42,.12,steel);disk(x+.8,j*4.45,1.9,.32,.04,black)
            for t in range(4):slab(x+.8,j*4.45,1.93,.6,.05,.03,slate,.01,t*pi/4)
            slab(x+1.72,j*4.45,.9,.12,.9,.5,red if j<0 else teal,.04)
        slab(-6.6,j*1.4,.7,1.3,1.5,1.3,dark,.16)
        for k in range(3):disk(-7.1,j*(.75+k*.62),1.2,.22,.8,heat)
        for x in (-5.4,-1.2,3.6):slab(x,j*2.95,0,.7,.55,.6,steel,.06)
    # Twin side tails.
    for j in (-1,1):slab(-5.9,j*2.3,2,2.2,.18,1.2,teal,.05);slab(-5.9,j*2.3,3.2,1.5,.2,.08,ivory,.02)
    for x in (-3.5,-1.1,1.3):
        slab(x,0,2.5,1.9,2.4,.06,dark,.04)
        for t in range(5):slab(x-.7+t*.35,0,2.55,.1,2.1,.04,steel,.01)
    for x,y in ((3.6,1.3),(3.6,-1.3),(-5.2,0)):
        disk(x,y,2.4,.42,.25,steel);slab(x+.45,y,2.52,.9,.12,.12,black,.02);slab(x,y,2.62,.4,.4,.16,slate,.05)
    slab(4.3,0,2.38,.6,3.1,.05,gold,.01);slab(-6,0,2.3,.5,1.2,.07,gold,.01)
    for i in range(5):slab(2.6+i*.36,0,2.54,.18,1.2,.03,ivory,.01)
    plates(-1,0,2.42,10,3.4,26,[hull,dark,slate]);plates(-1,0,1.93,11,4.8,18,[hull,dark])
    for i in range(8):
        for j in (-1,1):slab(-5+i*1.25,j*2.62,1.98,.1,.1,.06,lit if i%2 else red,.01)

def ramp():
    # Lowered between the cockpit and the ground, wide enough for two tanks.
    f.piece(deck,(7.35,0,.34),(1.6,3.6,.1),rot=(0,.42,0),bevel=.02)
    for j in (-1,1):slab(7.35,j*1.75,.2,1.5,.12,.3,gold,.02)
    for i in range(5):slab(6.8+i*.26,0,.62-i*.11,.05,3.3,.05,steel,.01)

def crash():
    for a,x,y,l in ((.05,-2.4,.2,7.4),(-.34,4.4,-1.2,4.2)):
        slab(x,y,.15,l,4.9,1.15,char,.3,a);slab(x,y,1.2,l*.86,3.7,.35,soot,.2,a)
        for i in range(7):bar(x+(i-3)*l*.12-2.2*sin(a),y-2.1+(i-3)*l*.12*sin(a),1.45,0,4.2,0,.12,steel)
    for x,y,a in ((-5,4.1,.7),(-3.6,-4.4,-.4),(2.6,3.9,1.9),(5.7,-4.6,.3)):
        slab(x,y,.1,3,1.3,.95,char,.35,a);disk(x,y,1,.42,.08,soot)
    slab(-6.6,1.9,.2,2,.2,1.4,teal,.05,.5);slab(-1.5,-3.2,.1,2.6,1.2,.1,hull,.04,.9);slab(1.3,2.9,.1,1.8,1.1,.1,teal,.03,-.5)
    for x,y in ((-3,.4),(-.8,-.6),(4.4,-1)):disk(x,y,1.55,.34,.03,ember)
    rubble(150,14,11,[char,soot,hull,steel],.4)

def pad():
    slab(0,0,-.1,15.4,15.4,.12,concrete,.6)
    for i in range(-3,4):slab(i*2.1,0,.02,.05,15,.012,dust,.004);slab(0,i*2.1,.02,15,.05,.012,dust,.004)
    c.rim(0,0,.03,6.9,gold,48,.14);c.rim(0,0,.03,6.55,ivory,48,.07)
    for t in range(4):
        a=t*pi/2;slab(4.6*cos(a),4.6*sin(a),.03,2.6,.22,.012,ivory,.004,a)
        for k in (-1,1):slab(5.9*cos(a)-k*.5*sin(a),5.9*sin(a)+k*.5*cos(a),.03,.9,.16,.012,gold,.004,a+k*.5)
    for j in (-1,1):slab(0,j*.9,.03,3.2,.32,.012,ivory,.004)
    slab(0,0,.03,.32,1.8,.012,ivory,.004)
    for t in range(12):
        a=(t+.5)*pi/6;slab(7.15*cos(a),7.15*sin(a),0,.22,.22,.12,glow,.04)
    for i in range(9):
        slab(R.uniform(-5,5),R.uniform(-5,5),.018,R.uniform(.3,1),R.uniform(.1,.25),.008,dust,.05,R.uniform(0,3))

def lifter():
    # Civilian cargo hauler, seven cells long.
    slab(0,0,.3,6.2,2.2,.95,paint,.3);slab(2.9,0,.35,1.1,1.6,.7,trim,.3);slab(3.05,0,.95,.6,1.1,.2,glass,.12)
    for i in range(4):slab(-2.2+i*1.25,0,1.24,1.1,1.8,.32,R.choice([red,teal,gold,ivory]),.04)
    for j in (-1,1):
        slab(-1.9,j*1.65,.4,2.2,.9,.7,trim,.25);disk(-2.4,j*1.65,1.08,.32,.07,black);disk(-1.3,j*1.65,1.08,.3,.07,steel)
        slab(1.6,j*1.45,.5,1.4,.7,.4,paint,.16);slab(-2.8,j*.95,1.1,.9,.1,.7,paint,.03)

def wrecked_lifter():
    slab(-1.2,.1,.1,3.6,2,.7,char,.3,.1);slab(2,-.3,.1,2.4,1.8,.6,soot,.3,-.4)
    for i in range(4):slab(R.uniform(-3,3),R.uniform(-1.5,1.5),.1,1,.6,.3,R.choice([char,trim,paint]),.05,R.uniform(0,3))
    disk(-1,0,.82,.3,.03,ember);rubble(50,5.2,2.6,[char,soot,paint],.26)

greys=[f.finish('Slab '+h,h,0) for h in ('8f8d86','96938b','88867f')]
stain=f.finish('Oil stain','6f6d68',0)
grime=[f.finish('Yard '+h,h,0) for h in ('837d72','8b8477','7a7468')]
mud=f.finish('Yard stain','655d50',0)

def ground(tones,dirt,n):
    # Eight by eight cells, repeated under every compound. The camera shortens y, so the slabs are longer.
    k=1/cos(tilt)
    slab(0,0,-.2,8,8*k,.1,dirt,0)
    for j in range(4):
        for i in range(4):slab(i*2-3,(j*2-3)*k,-.1,1.985,1.985*k,.1,R.choice(tones),.015)
    for i in range(n):
        w=R.uniform(.2,1.3);slab(R.uniform(-3,3),R.uniform(-3,3)*k,.001*(i+1),w,R.uniform(.08,.3),.001,R.choice([dirt,*tones]),0,R.uniform(0,3))

def tile(build,name,px,py,size):
    f.group=bpy.data.collections.new(name);build()
    obj=f.place(name,None,s.collection);obj.instance_type='COLLECTION';obj.instance_collection=f.group
    obj.location=((px+size/2)/64-16,(16-(py+size/2)/64)/cos(tilt),0)

if __name__=='__main__':
    s.render.filepath=str(out/'graphics/dropamarine/lander.png')
    s.cycles.samples=28;s.cycles.max_bounces=3
    camera.data.ortho_scale=32
    tile(lambda:(lander(),ramp()),'Dropship',0,0,1024)
    tile(crash,'Crash site',1024,0,1024)
    tile(pad,'Landing pad',0,1024,1024)
    tile(lifter,'Cargo lifter',1024,1024,512)
    tile(wrecked_lifter,'Lifter wreck',1536,1024,512)
    tile(lambda:ground(greys,stain,5),'Apron',1024,1536,512)
    tile(lambda:ground(grime,mud,12),'Works yard',1536,1536,512)
    bpy.context.preferences.filepaths.save_version=0
    bpy.ops.wm.save_as_mainfile(filepath=str(out/'build/Lander.blend'))
    bpy.ops.render.render(write_still=True)
