"""Cutaway decks for every objective and residential footprint, rendered in the colony camera."""
import sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parent))
from Colony import *
s.render.filepath=str(out/'graphics/dropamarine/decks.png')
s.cycles.samples=20
s.view_settings.exposure=-.08
for ob in s.objects:
    if ob.type=='LIGHT': ob.data.energy*=.58
haze=finish('Tungsten','fda745',.14,2)
nav=finish('Holographic console','42dff4',.2,3)
alarm=finish('Hot warning strips','ff411d',.04,4)
lime=finish('Radar','8bff4f',.12,2.5)
ink=finish('Ceramic bulkhead','202731')
stone=finish('Lobby inlay','858779')
copper=finish('Aged copper','a5643e')
bench=finish('Leather','85483e',.02)
def lamp(x,y,z,col,power=95):
    data=bpy.data.lights.new('Recessed lighting','POINT')
    data.color=col;data.energy=power;data.shadow_soft_size=.64
    light=place('Spill',data,f.group);light.location=(x,y,z)

def partition(x,y,length,vert=False,h=1.28):
    w,d=(.28,length) if vert else (length,.28)
    slab(x,y,.29,w,d,h,ink)
    slab(x,y,.29+h,w+.11,d+.11,.12,shell)
    slab(x,y,.41+h,w*.65,d*.65,.04,steel)

def deck(k):
    warm=k in [0,9,12,13,15]
    slab(0,0,0,12.55,12.55,.24,ink)
    for i in range(8):
        for j in range(8):
            m=stone if warm else (ash if k!=5 else turq)
            if i==3 or i==4:m=slate if warm else steel
            slab((i-3.5)*1.49,(j-3.5)*1.49,.24,1.465,1.465,.07,m)
    for side in [-1,1]:
        partition(side*6,0,12.23,True)
        partition(side*3.56,-6,4.91,False,.85)
        for y in [-4.12,-1.35,1.35,4.12]:
            slab(side*5.77,y,.33,.38,.38,1.51,steel)
            slab(side*5.77,y,1.86,.31,.27,.05,lit if warm else ice)
        for j in range(4):slab(side*(1.36+.4*j),-5.66,.32,.19,.47,.035,gold,.04,-side*.42)
    partition(0,6,12.2)
    slab(0,-5.89,.28,2.17,.54,.08,shell)
    for x in [-1.1,1.1]:
        slab(x,-5.85,.35,.21,.51,1.05,steel)
        slab(x,-5.85,1.41,.21,.51,.09,lime)

def station(x,y,light=nav):
    slab(x,y,.32,1.63,.91,.72,steel)
    slab(x,y,1.04,1.59,.86,.11,black)
    piece(light,(x,y+.18,1.36),(1.14,.11,.5),rot=(-.65,0,0))
    slab(x,y-.19,1.17,.74,.21,.05,slate)
    for j in range(3):slab(x+.56,y-.32+.09*j,1.16,.14,.051,.04,alarm if j==0 else ice)
    disk(x,y-1.07,.33,.15,.32,steel)
    slab(x,y-1.07,.65,.74,.74,.18,bench,.22)
    slab(x,y-1.36,.82,.74,.15,.56,bench,.25)
def plant(x,y):
    disk(x,y,.33,.38,.57,ivory)
    for i in range(5):
        a=i*1.257
        ball(leaf,(x+.24*cos(a),y+.24*sin(a),1.04),(.56,.47,.74))
def bunk(x,y,m):
    slab(x,y,.31,1.66,2.75,.43,ink)
    slab(x,y,.74,1.57,2.64,.21,ivory,.19)
    slab(x,y-.41,.96,1.59,1.71,.12,m)
    slab(x,y+.93,.97,1.22,.52,.19,ivory,.4)
def rack(x,y):
    slab(x,y,.32,.93,2.32,1.41,black)
    for i in range(6):
        slab(x,y-.89+i*.35,1.73,.8,.23,.08,steel)
        slab(x+.27,y-.89+i*.35,1.82,.11,.1,.04,lime if i%2 else nav)
def rail(x,y,length):
    for i in [-1,1]:slab(x+i*.49,y,.31,.13,length,.42,shell)
    for j in range(int(length)*2):slab(x,y-length/2+.25+j*.5,.57,.91,.24,.11,steel)
def machinery(x,y):
    slab(x,y,.31,2.66,2.07,1.12,steel)
    slab(x,y,1.42,2.26,1.92,.25,copper)
    for i in range(2):ac(x-.54+i*1.11,y,1.69,.33)
    slab(x,y-.99,1.33,1.84,.19,.17,haze)

def build(k):
    deck(k)
    if k in [0,9]:
        # Civil administration concourse and market hall.
        for side in [-1,1]:
            partition(side*3.67,2.61,4.52)
            station(side*2.67,4.78,ice)
            plant(side*4.92,4.52)
            for row in range(3):
                y=1.35-row*2.45
                slab(side*4.1,y,.32,2.64,1.26,.64,bench if k==0 else bronze)
                slab(side*4.1,y,.96,2.67,1.28,.1,ivory)
                if k==9:
                    for j in range(4):slab(side*4.1-.8+j*.52,y,1.06,.46,.93,.28,[rust,turq,brick,leaf][j])
                    slab(side*4.1,y+.5,1.45,2.31,.13,.18,neon if row%2 else ice)
                else:
                    slab(side*4.1,y,1.12,2.29,.85,.14,glass)
                    slab(side*4.1,y,1.26,1.89,.49,.03,nav)
            plant(side*2.29,-4.72)
        disk(0,.2,.31,1.52,.16,black);rim(0,.2,.47,1.28,ice)
        disk(0,.2,.48,.63,1.25,glass);ball(nav,(0,.2,2.06),(.93,.93,.93))
        lamp(0,.2,2.8,(.05,.69,1),170)
    elif k in [1,8]:
        for sign in [-1,1]:
            for y in [4.19,-.51,-3.84]:rack(sign*5.04,y)
            station(sign*2.82,4.27,lime)
            station(sign*2.88,-2.93,lime)
        disk(0,0,.31,2.41,.85,steel);disk(0,0,1.16,2.17,.11,black)
        for j in range(3):rim(0,0,1.28,.61+j*.64,lime,24,.041)
        for j in range(5):disk(sin(j*4)*1.32,cos(j*5)*1.28,1.38,.11,.17,red)
        slab(.55,.55,1.35,1.69,.065,.04,lime,.05,pi/4)
        lamp(0,0,2.4,(.41,1,.18),125)
    elif k in [2,4]:
        rail(0,0,11)
        for sign in [-1,1]:
            for y in [2.42,-1.44]:
                x=sign*2.91
                disk(x,y,.31,1.76,1.12,black)
                disk(x,y,1.44,1.57,.22,bronze)
                disk(x,y,1.68,1.37,.065,lava if k==4 else ink)
                rim(x,y,1.78,1.51,gold,16)
                if k==2:disk(x,y,1.76,.48,1.16,bronze)
                lamp(x,y,2.55,(1,.104,.015),360 if k==4 else 140)
            station(sign*3.34,-4.13,haze)
            for i in range(3):
                bar(sign*(4.8+.31*i),-5,.9,0,10,0,.23,copper)
        crane(0,3.22,3.12,9.42)
    elif k==3:
        pad_deck()
    elif k==5:
        for i in [-1,1]:
            for j in range(3):
                x=i*(1.51+j*1.59)
                slab(x,.38,.31,1.32,9.81,.53,ivory)
                slab(x,.38,.85,1.19,9.74,.11,black)
                for n in range(12):ball(leaf,(x,.76*n-3.9,1.11),(.84,.79,.71))
                slab(x-.52,.38,.97,.063,9.69,.075,green)
            lamp(i*2.84,.2,2.7,(.35,1,.36),203)
    elif k in [6,10]:
        for i in [-1,1]:
            for j in [-1,1]:
                tank(i*3.67,j*3.64,1.28,1.24)
                bar(0,0,1.1,i*3.67,j*3.64,0,.38,copper)
            rack(i*4.92,0)
        disk(0,0,.31,2.34,1.18,steel)
        disk(0,0,1.51,1.96,.18,black)
        ball(alarm if k==10 else nav,(0,0,1.68),(2.45,2.45,2.45))
        for j in range(3):rim(0,0,1.73+j*.41,1.71,ivory,24)
        lamp(0,0,3.2,(1,.065,.03) if k==10 else (.16,.54,1),420)
    elif k in [7,11,14]:
        for sign in [-1,1]:
            for i in range(3):
                if k==14:cargo(sign*3.74-.71,i*3.22-4.01,2,4)
                else:machinery(sign*3.54,i*3.44-3.2)
            rail(sign*1.26,0,10.66)
            lamp(sign*2,1,2.5,(1,.33,.08))
        crane(0,1.78,2.52,9.69)
        if k==7:crane(0,-2.79,2.31,9.69)
    else:
        for sign in [-1,1]:
            partition(sign*3.61,.13,4.46)
            for j in [-1,1]:
                y=j*2.91
                partition(sign*1.29,y+.81,3.45,True)
                if k==13:
                    bunk(sign*4.51,y,slate)
                    bunk(sign*2.71,y,brick)
                elif k==15 and j<0:
                    for u in [-1,1]:plant(sign*3.45+u*.91,y)
                    slab(sign*3.41,y+1.31,.31,2.58,.81,.51,turq)
                else:
                    bunk(sign*4.48,y,blue if j==1 else turq)
                    station(sign*2.68,y+.56)
                lamp(sign*3.33,y+.4,2.7,(1,.54,.21),120)
                slab(sign*4.56,y+2.02,.31,1.96,.69,1.33,sand)

def pad_deck():
    disk(0,0,.31,4.39,.065,ash)
    rim(0,0,.38,3.97,gold,30,.18)
    for side in [-1,1]:
        cargo(side*4.45-.71,2.36,2,4)
        station(side*4.27,-3.28,ice)
        bar(side*5.31,-2.54,.75,0,5.12,0,.27,bronze)
        lamp(side*4.29,1,2.42,(.22,.67,1))
    crane(0,4.15,2.77,8.3)

for k,name in enumerate(names):
    f.group=bpy.data.collections.new(name+' deck')
    build(k)
    obj=place(name,None,s.collection)
    obj.instance_type='COLLECTION'
    obj.instance_collection=f.group
    obj.location=((k%4-1.5)*16,((1.5-k//4)*16-.48)/cos(tilt),0)
bpy.context.preferences.filepaths.save_version=0
(out/'build').mkdir(exist_ok=True)
bpy.ops.wm.save_as_mainfile(filepath=str(out/'build/Interiors.blend'))
bpy.ops.render.render(write_still=True)
