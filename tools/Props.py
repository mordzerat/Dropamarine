"""Bake the physical map objects in Blender 5.2: vehicles, cargo, walls, cover and fuel. One unit is one map cell."""
import sys, random
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parent))
import Colony as c
from Colony import f, bpy, s, camera, out, slab, disk, bar, ball, pi, cos, sin, tilt
from Colony import black, steel, shell, ivory, bronze, amber, slate, glass, leaf, lit, gold, red, brick
R=random.Random(91)
paint=f.finish('Tintable paint','d9d8d2',.08)
trim=f.finish('Tintable trim','aeb0ad',.1)
concrete=f.finish('Cast concrete','9a978d',.02)
dust=f.finish('Broken concrete','726c62',.02)
burlap=f.finish('Burlap','8f7a51',.01)
sack=f.finish('Burlap shade','7b683f',.01)
wood=f.finish('Pine boards','96703f',.02)
soot=f.finish('Soot','26211f',.05)
char=f.finish('Scorched steel','4a3a33',.2)
ember=f.finish('Embers','ff5a14',.1,2.2)
hazard=f.finish('Hazard red','b8371f',.1)
tyre=f.finish('Tyre','15171a',.02)

def rubble(n,w,d,mats,big=.2):
    for i in range(n):
        x=R.gauss(0,w*.3);y=R.gauss(0,d*.36);t=R.uniform(.25,1)*big
        slab(x,y,0,t*1.6,t,t*.8,R.choice(mats),.02,R.uniform(0,pi))

# Vehicles point along +x. Length 1.35 cells.

def wheels(l,w):
    for i in (-1,1):
        for j in (-1,1):slab(i*l*.31,j*w*.46,0,.25,.1,.22,tyre,.04)

def sedan():
    wheels(1.3,.6)
    slab(0,0,.1,1.3,.6,.2,paint,.09)
    slab(-.07,0,.28,.72,.52,.17,glass,.1);slab(-.09,0,.41,.46,.47,.06,paint,.05)
    slab(.5,0,.29,.2,.44,.015,trim,.01)
    for j in (-1,1):
        slab(.62,j*.2,.2,.07,.12,.08,lit,.02);slab(-.63,j*.2,.2,.05,.12,.08,red,.02)
        slab(.14,j*.33,.33,.08,.07,.06,trim,.02)

def van():
    wheels(1.4,.66)
    slab(-.16,0,.12,1.06,.66,.55,paint,.06);slab(.5,0,.12,.36,.63,.3,paint,.08)
    slab(.38,0,.38,.2,.58,.18,glass,.06)
    slab(-.2,0,.67,.84,.5,.03,trim,.02)
    for j in range(3):slab(-.5+j*.3,0,.69,.05,.52,.03,slate,.01)
    for j in (-1,1):slab(.67,j*.22,.2,.05,.12,.08,lit,.02);slab(-.69,j*.24,.25,.03,.09,.14,red,.02)

def pickup():
    wheels(1.42,.64)
    slab(0,0,.12,1.42,.62,.16,paint,.06)
    slab(.12,0,.27,.44,.56,.2,glass,.08);slab(.1,0,.44,.32,.5,.05,paint,.04)
    slab(.52,0,.27,.32,.54,.08,paint,.05)
    slab(-.42,0,.26,.5,.46,.02,black,.01)
    for j in (-1,1):slab(-.42,j*.27,.26,.54,.06,.13,paint,.02);slab(.7,j*.21,.2,.05,.12,.08,lit,.02)
    slab(-.7,0,.26,.05,.58,.13,paint,.02)
    slab(-.36,-.08,.28,.24,.2,.16,wood,.02);slab(-.54,.1,.28,.16,.18,.12,burlap,.03)

def hulk():
    slab(0,0,.05,1.28,.58,.16,char,.08,.03)
    slab(-.06,.02,.2,.66,.46,.1,soot,.05,.1)
    slab(.44,-.03,.21,.3,.45,.05,soot,.03,-.16)
    for x,y in ((.4,.32),(-.42,-.33),(-.38,.3)):slab(x,y,0,.24,.08,.13,tyre,.03,.2)
    rubble(9,1.2,.8,[char,soot],.1)
    slab(-.1,.05,.29,.1,.08,.02,ember,.01)

# Fixed objects lie along x.

def container(z=0,shift=0,a=0):
    slab(shift,0,z+.05,2.7,1.08,.95,paint,.03,a)
    for i in range(14):slab(shift+(i-6.5)*.187*cos(a),(i-6.5)*.187*sin(a),z+1,.07,.98,.04,trim,.01,a)
    for i in (-1,1):
        slab(shift+i*1.33*cos(a),i*1.33*sin(a),z+.02,.09,1.12,1.03,slate,.02,a)
        slab(shift+i*1.36*cos(a),i*1.36*sin(a),z+.2,.05,.05,.7,ivory,.01,a)

def open_box():
    slab(-.6,.04,0,1.45,1.02,.16,char,.03,.07)
    for y in (-.5,.52):slab(-.55,y,.05,1.4,.06,.55,paint,.02,.06)
    slab(.82,.1,0,1.1,.95,.13,char,.03,-.3);slab(.9,-.36,.05,1.05,.07,.4,trim,.02,-.34)
    rubble(20,2.4,1.3,[char,soot,trim,wood],.2)

def wall():
    slab(0,0,0,3,.42,.14,dust,.02)
    slab(0,0,.1,2.98,.26,.95,concrete,.03)
    slab(0,0,1.02,3,.36,.1,trim,.03)
    for i in (-1,0,1):slab(i*1.38,0,0,.24,.44,1.2,concrete,.03)
    for i in range(12):slab((i-5.5)*.25,-.19,.12,.1,.02,.16,gold if i%2 else black,.004)

def broken_wall():
    slab(-1.3,0,0,.34,.36,.62,concrete,.04);slab(1.36,0,0,.24,.4,.85,concrete,.04)
    slab(-.95,.02,0,.5,.26,.32,dust,.05,.05);rubble(44,2.6,.95,[concrete,dust,dust],.25)
    for i in range(5):bar(-.8+i*.4,0,.05,R.uniform(-.1,.2),R.uniform(-.2,.2),.4,.025,char)

def barrier():
    for i in (-1,0,1):
        slab(i*.98,0,0,.92,.42,.13,concrete,.03);slab(i*.98,0,.12,.9,.24,.34,concrete,.05)
        for j in range(3):slab(i*.98+(j-1)*.3,0,.455,.15,.23,.012,hazard if j%2 else ivory,.004)
    for i in (-.49,.49):slab(i,0,.2,.1,.08,.12,steel,.02)

def broken_barrier():
    slab(-1,.16,0,.8,.36,.2,concrete,.05,.5);slab(.85,-.12,0,.7,.36,.2,concrete,.05,-.4)
    rubble(26,2.4,.9,[concrete,dust,hazard],.19)

def bags():
    for k in range(3):
        n=9-k
        for row in ((-.17,.17) if k<2 else (0,)):
            for i in range(n):
                x=(i-(n-1)/2)*.33+R.uniform(-.02,.02)
                f.piece(R.choice([burlap,burlap,sack]),(x,row*(1-k*.25),.09+k*.15),(.35,.27,.17),rot=(0,0,R.uniform(-.12,.12)),bevel=.075)

def burst_bags():
    for i in range(20):
        f.piece(R.choice([burlap,sack]),(R.gauss(0,.8),R.gauss(0,.3),.06),(.33,.25,.12),rot=(0,0,R.uniform(0,pi)),bevel=.05)
    rubble(20,2.6,1.1,[sack,burlap],.1)

def crates():
    for x,y,z,w,a in ((-.22,.2,0,.5,.05),(.26,-.18,0,.46,-.1),(.27,.32,0,.36,.2),(-.24,-.29,0,.38,.3),(-.05,.04,.5,.42,.25)):
        slab(x,y,z,w,w,w*.94,wood,.02,a)
        for t in (-.42,.42):slab(x-t*w*sin(a),y+t*w*cos(a),z+w*.94,w,.06,.03,bronze,.01,a);slab(x+t*w*cos(a),y+t*w*sin(a),z+w*.94,.06,w,.03,bronze,.01,a)

def splinters():
    rubble(40,1.1,1.1,[wood,wood,bronze,soot],.15)

def fuel():
    slab(0,0,0,2,1.96,.1,concrete,.04)
    for i in (-1,1):
        for j in (0,):
            disk(i*.48,.08,.1,.43,1.15,paint);disk(i*.48,.08,.62,.445,.2,hazard)
            ball(paint,(i*.48,.08,1.25),(.84,.84,.4));disk(i*.48,.08,1.42,.12,.07,steel)
            for t in range(6):slab(i*.48+.36,-.05-.0*t,.15+t*.18,.05,.2,.03,ivory,.01)
    bar(-.5,-.62,.3,1,0,0,.1,bronze);bar(-.5,-.62,.3,0,.5,0,.08,bronze);bar(.5,-.62,.3,0,.5,0,.08,bronze)
    slab(0,-.62,.1,.3,.24,.42,gold,.03);disk(0,-.62,.52,.09,.05,red)
    for i in (-1,1):
        for j in (-1,1):slab(i*.92,j*.9,.1,.07,.07,.42,gold,.01)
        slab(i*.92,0,.42,.04,1.8,.04,gold,.01)

def burnt_fuel():
    slab(0,0,0,2,1.96,.06,soot,.04)
    for i in (-1,1):
        disk(i*.48,.08,.05,.44,.32,char);disk(i*.48,.08,.32,.39,.06,soot);disk(i*.48+.05,.04,.36,.14,.03,ember)
    slab(.75,-.6,.05,.7,.5,.08,char,.04,.8);slab(-.7,.8,.05,.5,.4,.1,char,.04,.3)
    rubble(26,1.9,1.9,[char,soot,trim],.16)

def generator():
    slab(0,0,0,1.96,.98,.09,concrete,.03);slab(-.16,0,.09,1.4,.8,.62,paint,.05)
    c.ac(-.48,0,.7,.21);c.ac(.12,0,.7,.21)
    for i in range(7):slab(-.7+i*.18,-.41,.2,.1,.03,.36,black,.01)
    disk(.76,.14,.09,.15,.78,steel);disk(.76,.14,.87,.11,.03,black);slab(.76,-.26,.09,.3,.3,.4,gold,.03)
    slab(.42,-.41,.45,.14,.03,.12,lit,.01)

def dead_generator():
    slab(0,0,0,1.96,.98,.07,soot,.03);slab(-.2,.03,.05,1.3,.76,.35,char,.06,.06)
    slab(-.3,0,.4,.6,.5,.05,soot,.03,.4);disk(-.1,.05,.42,.13,.04,ember);rubble(22,1.7,1,[char,soot,trim],.15)

def post():
    slab(0,0,0,1.96,1.96,.12,concrete,.04)
    for i in (-1,1):
        for j in (-1,1):bar(i*.8,j*.8,.1,-i*.12,-j*.12,1.15,.12,steel)
        bar(i*.78,-.78,.2,-i*1.4,0,.9,.05,slate)
    slab(0,0,1.2,1.75,1.75,.12,slate,.04)
    for a in range(4):
        x,y=.8*cos(a*pi/2),.8*sin(a*pi/2);slab(x,y,1.3,.12,1.7,.32,paint,.03,a*pi/2)
    slab(-.1,.1,1.32,1.02,1.02,.4,glass,.04);slab(-.1,.1,1.7,1.24,1.24,.1,paint,.05)
    slab(.5,-.5,1.62,.24,.24,.2,black,.04);disk(.5,-.5,1.82,.09,.03,lit);disk(-.45,.45,1.8,.03,.5,ivory);disk(-.45,.45,2.3,.05,.05,red)

def fallen_post():
    slab(0,0,0,1.96,1.96,.1,soot,.04);slab(.2,-.1,.1,1.5,1.4,.14,char,.05,.45)
    for a in (.2,.9,1.7,2.6):bar(0,0,.2,.95*cos(a*2),.95*sin(a*2),.05,.09,steel)
    slab(-.3,.3,.2,.8,.7,.16,paint,.05,.8);rubble(28,1.9,1.9,[char,slate,trim],.18)

def lamp():
    slab(0,0,0,.26,.26,.12,concrete,.04);disk(0,0,.1,.05,1.35,steel)
    bar(0,0,1.42,.5,0,.08,.05,steel);slab(.5,0,1.42,.32,.16,.08,slate,.03);slab(.5,0,1.39,.24,.12,.04,lit,.01)

def bent_lamp():
    slab(0,0,0,.26,.26,.1,concrete,.04);bar(0,0,.08,1.25,.28,.05,.07,steel);slab(1.35,.32,.05,.32,.16,.08,slate,.03,.3)

def pipes():
    for i in (-1,1):slab(i*.9,0,0,.12,1.04,.1,wood,.01)
    for k,n in enumerate((4,3,2)):
        for i in range(n):bar(-1.4,(i-(n-1)/2)*.25,.22+k*.21,2.8,0,0,.2,paint if (i+k)%3 else bronze)
    for i in (-1,1):slab(i*.7,0,.08,.05,1.02,.66,gold,.02)

def loose_pipes():
    for i in range(8):
        a=R.uniform(-.7,.7);x,y=R.gauss(0,.2),R.gauss(0,.3);bar(x-1.1*cos(a),y-1.1*sin(a),.1+.02*i,2.2*cos(a),2.2*sin(a),0,.18,R.choice([paint,bronze,char]))

def planter():
    slab(0,0,0,2.96,.92,.36,concrete,.06);slab(0,0,.33,2.74,.7,.05,brick,.02)
    for i in range(15):
        x=(i-7)*.19+R.uniform(-.04,.04);t=R.uniform(.36,.58);ball(leaf,(x,R.uniform(-.14,.14),.46),(t,t,.5))
    for i in range(12):ball(R.choice([gold,ivory,hazard]),(R.uniform(-1.3,1.3),R.uniform(-.24,.24),.7),(.09,.09,.07))

def crushed_planter():
    slab(0,0,0,2.9,.85,.1,dust,.05);rubble(30,2.7,.95,[concrete,dust,brick],.17)
    for i in range(14):t=R.uniform(.2,.4);ball(leaf,(R.gauss(0,.8),R.gauss(0,.25),.1),(t,t,.14))

canvas=f.finish('Canvas','6f7152',.01)
canvas2=f.finish('Canvas shade','5b5e44',.01)
tin=f.finish('Corrugated tin','8d8478',.25)
rusty=f.finish('Rusted tin','8a553a',.15)
mesh=f.finish('Fence mesh','7d868c',.4)

def shed():
    slab(0,0,0,2.9,1.92,.08,dust,.02);slab(0,.1,.05,2.6,1.5,.8,wood,.03);slab(0,-.72,.05,1.7,.1,.7,black,.02)
    for j in (-1,1):
        for i in range(14):
            f.piece(R.choice([tin,tin,tin,rusty]),((i-6.5)*.21,j*.46,1.02),(.2,1.02,.05),rot=(-j*.3,0,0),bevel=.01)
    slab(0,0,1.15,2.95,.13,.05,rusty,.01)
    slab(1.2,-.82,.05,.3,.24,.34,burlap,.04);slab(-1.15,-.84,.05,.28,.28,.3,wood,.02)

def flat_shed():
    slab(0,0,0,2.9,1.92,.06,dust,.02)
    for i in range(16):f.piece(R.choice([tin,rusty,char]),(R.uniform(-1.2,1.2),R.uniform(-.7,.7),.1+.012*i),(.22,1.1,.03),rot=(R.uniform(-.1,.1),0,R.uniform(-1,1)),bevel=.01)
    rubble(30,2.7,1.9,[wood,char,wood],.16)

def ring_of_bags(points,rows=3):
    for k in range(rows):
        for x,y,a in points:
            f.piece(R.choice([burlap,burlap,sack]),(x+R.uniform(-.02,.02),y+R.uniform(-.02,.02),.09+k*.15),(.36,.28,.17),rot=(0,0,a+R.uniform(-.1,.1)),bevel=.075)

def nest():
    # Open towards +x. The gun looks along -x.
    slab(0,0,0,2.3,2.3,.04,dust,.1)
    ring=[(1.28*cos(a),1.28*sin(a),a+pi/2) for a in [pi/2-.35+i*(pi+.7)/12 for i in range(13)]]
    ring_of_bags(ring)
    slab(-.62,0,.05,.4,.4,.3,slate,.04);bar(-.6,0,.52,-1.05,0,.02,.09,black);slab(-.5,0,.42,.5,.22,.2,steel,.03)
    slab(.1,.55,.04,.42,.26,.22,canvas,.02);slab(.3,-.6,.04,.34,.24,.2,wood,.02)

def burst_nest():
    slab(0,0,0,2.2,2.2,.05,soot,.1);rubble(24,2.4,2.4,[sack,burlap,char],.16)
    for i in range(20):
        a=R.uniform(0,2*pi);d=R.uniform(.6,1.4);f.piece(R.choice([burlap,sack]),(d*cos(a),d*sin(a),.06),(.33,.26,.12),rot=(0,0,R.uniform(0,pi)),bevel=.05)
    bar(-.5,.1,.1,-.8,.4,.05,.08,black)

def tent():
    slab(0,0,0,2.9,1.94,.03,dust,.02)
    for j in (-1,1):f.piece(canvas if j<0 else canvas2,(0,j*.45,.5),(2.6,1.18,.05),rot=(-j*.76,0,0),bevel=.02)
    for i in (-1,1):bar(i*1.3,0,0,0,0,.95,.05,wood);bar(i*1.3,0,.9,i*.2,0,-.88,.02,ivory)
    for i in range(5):slab((i-2)*.6,0,.9,.05,.14,.04,sack,.01)
    slab(.5,-.92,.02,.4,.2,.18,wood,.02);slab(.95,-.9,.02,.3,.2,.14,canvas2,.02)

def torn_tent():
    slab(0,0,0,2.8,1.8,.03,soot,.02)
    for i in range(6):slab(R.uniform(-.9,.9),R.uniform(-.5,.5),.03+.02*i,R.uniform(.6,1.2),R.uniform(.4,.8),.03,R.choice([canvas,canvas2,char]),.02,R.uniform(0,3))
    bar(-1.1,-.3,.1,1.9,.6,0,.05,wood)

def hedgehog():
    for a,b in ((0,.75),(2.1,.75),(4.2,.75)):bar(-.42*cos(a),-.42*sin(a),.04,.84*cos(a),.84*sin(a),b,.12,rusty)
    slab(0,0,.32,.2,.2,.14,steel,.03)

def cut_hedgehog():
    bar(-.4,-.1,.05,.8,.3,0,.11,char);bar(.1,-.4,.05,-.3,.7,.02,.11,rusty);rubble(8,.9,.9,[char],.08)

def barrels():
    for i,(x,y) in enumerate(((-.23,.22),(.22,.24),(-.02,-.18))):
        m=(blue_drum,hazard,rusty)[i];disk(x,y,0,.19,.52,m);disk(x,y,.52,.16,.02,slate)
        for t in (.16,.34):disk(x,y,t,.2,.03,steel)
    f.piece(rusty,(.36,-.26,.17),(.34,.34,.5),'tube',rot=(0,pi/2,.4),bevel=.03)

def spilled():
    disk(0,0,0,.44,.02,soot)
    for i in range(3):f.piece(R.choice([char,rusty]),(R.uniform(-.3,.3),R.uniform(-.3,.3),.12),(.34,.3,.46),'tube',rot=(0,pi/2,i*1.3),bevel=.03)

def water():
    slab(0,0,0,1.96,1.96,.1,concrete,.04)
    for i in (-1,1):
        for j in (-1,1):bar(i*.72,j*.72,.1,-i*.14,-j*.14,1.2,.11,steel)
    disk(0,0,1.25,.84,.72,rusty)
    for t in (1.32,1.6,1.88):disk(0,0,t,.86,.05,steel)
    ball(tin,(0,0,1.97),(1.6,1.6,.42));disk(0,0,2.14,.14,.07,slate);bar(.86,0,.1,0,0,1.9,.06,ivory)

def drained():
    slab(0,0,0,1.96,1.96,.08,dust,.04);disk(.1,-.05,.08,.8,.24,char);disk(.1,-.05,.3,.68,.05,soot);rubble(24,1.9,1.9,[rusty,char,steel],.17)

def fence():
    for i in range(5):disk((i-2)*.72,0,0,.035,.85,steel)
    for z in (.1,.45,.8):bar(-1.48,0,z,2.96,0,0,.03,steel)
    for i in range(30):bar(-1.45+i*.1,0,.1,0,0,.7,.012,mesh)
    for i in range(22):slab(-1.4+i*.134,R.uniform(-.05,.05),.84,.1,.09,.05,steel,.02,R.uniform(0,3))

def trampled():
    bar(-1.4,.1,.04,2.8,-.2,0,.035,steel);bar(-1.3,.5,.04,2.6,-.1,0,.03,steel)
    for i in range(24):bar(-1.3+i*.11,.08,.03,.03,.42,0,.012,mesh)
    for i in range(4):bar((i-1.5)*.7,.1,.03,.1,.6,.05,.05,steel)

def bunker():
    slab(0,0,0,2.94,2.94,.16,dust,.1);slab(0,0,.1,2.6,2.6,.72,concrete,.16);slab(0,0,.8,2.84,2.84,.22,trim,.12)
    slab(0,0,1.02,2.3,2.3,.05,concrete,.08)
    for a in range(4):
        x,y=1.31*cos(a*pi/2),1.31*sin(a*pi/2);slab(x,y,.46,.1,1.3,.2,black,.02,a*pi/2)
    slab(.5,.5,1.06,.5,.5,.08,steel,.04);disk(-.5,.45,1.06,.2,.16,slate);disk(-.45,-.5,1.06,.03,.8,ivory)
    ring_of_bags([(-1.0+i*.36,-1.02,0) for i in range(6)],1)

def cracked_bunker():
    slab(0,0,0,2.94,2.94,.14,soot,.1)
    for x,y,a in ((-1.2,0,0),(1.2,.3,0),(0,1.25,pi/2)):slab(x,y,.1,.32,R.uniform(1.4,2.3),R.uniform(.35,.6),concrete,.06,a)
    slab(.2,-.2,.2,1.7,1.5,.16,trim,.06,.5);rubble(60,2.8,2.8,[concrete,dust,char],.26)

blue_drum=f.finish('Blue drum','2f5f86',.2)
YARD=[('Shed',shed,flat_shed),('Gun nest',nest,burst_nest),('Tent',tent,torn_tent),('Hedgehog',hedgehog,cut_hedgehog),
    ('Barrels',barrels,spilled),('Water tower',water,drained),('Fence',fence,trampled),('Bunker',bunker,cracked_bunker)]
VEHICLES=[('Sedan',sedan),('Van',van),('Pickup',pickup),('Hulk',hulk)]
FIXED=[('Container',container,open_box),
    ('Stacked containers',lambda:(container(),container(1.04,.06,.03)),open_box),
    ('Wall',wall,broken_wall),('Barrier',barrier,broken_barrier),('Sandbags',bags,burst_bags),
    ('Crates',crates,splinters),('Fuel',fuel,burnt_fuel),('Generator',generator,dead_generator),
    ('Guard post',post,fallen_post),('Lamp',lamp,bent_lamp),('Pipes',pipes,loose_pipes),('Planter',planter,crushed_planter)]

if __name__=='__main__':
    s.cycles.samples=24
    camera.data.ortho_scale=32
    def stamp(model,px,py,size,angle):
        obj=f.place(model.name,None,s.collection);obj.instance_type='COLLECTION';obj.instance_collection=model
        obj.location=((px+size/2)/64-16,(16-(py+size/2)/64)/cos(tilt),0);obj.rotation_euler=(0,0,angle)
    def model(name,build):
        f.group=bpy.data.collections.new(name);build();return f.group
    sheet=sys.argv[-1] if sys.argv[-1] in ('props','yard') else 'props'
    s.render.filepath=str(out/f'graphics/dropamarine/{sheet}.png')
    # Rows 0-3: vehicles in 16 headings. Below: each object lengthwise, upright, then both again destroyed.
    for row,(name,build) in enumerate(VEHICLES if sheet=='props' else ()):
        m=model(name,build)
        for j in range(16):stamp(m,j*128,row*128,128,-j*pi/8)
    for k,(name,whole,ruin) in enumerate(FIXED if sheet=='props' else YARD):
        for state,build in enumerate((whole,ruin)):
            m=model(f'{name} {state}',build)
            for turn in range(2):stamp(m,(k%2*4+state*2+turn)*256,(512 if sheet=='props' else 0)+k//2*256,256,-turn*pi/2)
    bpy.context.preferences.filepaths.save_version=0
    bpy.ops.wm.save_as_mainfile(filepath=str(out/f'build/{sheet.title()}.blend'))
    bpy.ops.render.render(write_still=True)
