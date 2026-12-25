"""Generate the colony atlas offline in Blender 5.2. Each district has its own collection."""
import sys, random, math
from pathlib import Path
from math import pi, cos, sin
sys.path.insert(0,str(Path(__file__).resolve().parent))
import Forces as f
from Forces import (bpy, piece, tube, ball, finish, s, camera, out, black, steel,
                    shell, ivory, bronze, amber, cyan, red, blue, rust, place)
R=random.Random(277)
tilt=.49
camera.data.ortho_scale=64
camera.location=(0,-65*sin(tilt),65*cos(tilt))
camera.rotation_euler=(tilt,0,0)
s.render.filepath=str(out/'graphics/dropamarine/colony.png')
s.cycles.samples=20
s.view_settings.exposure=.23

ash=finish('Basalt paving','46484b',.12)
sand=finish('Sandstone','b4987b',.22)
slate=finish('Weathered alloy','69747a')
turq=finish('Oxidised roof','428982')
brick=finish('Rusted siding','9c533b')
glass=finish('Solar glass','164561',.64)
leaf=finish('Crops','659a44',.12)
lit=finish('Apartment lights','ffdb8a',.08,2.3)
ice=finish('Office lights','82d9f8',.04,1.2)
lava=finish('Molten ore','ff4210',.18,4)
gold=finish('Gantry safety paint','da9326')
neon=finish('Holosign','ff367d',.07,2)
green=finish('Hydroponics','40c979',.16,.45)

def slab(x,y,z,w,d,h,m=slate,b=.07,a=0):
    piece(m,(x,y,z+h/2),(w,d,h),rot=(0,0,a),bevel=b)

def disk(x,y,z,r,h,m=steel):
    tube(m,(x,y,z+h/2),r,h)

def bar(x,y,z,dx,dy,dz,w,m):
    delta=f.Vector((dx,dy,dz))
    obj=piece(m,(x+dx/2,y+dy/2,z+dz/2),(w,w,delta.length))
    obj.rotation_euler=delta.to_track_quat('Z','Y').to_euler()

def rim(x,y,z,r,m,n=24,th=.12):
    for j in range(n):
        a=j*2*pi/n
        slab(x+r*cos(a),y+r*sin(a),z,th,1.65*r*pi/n,.065,m,.06,a)

def stack(x,y,z,h,r=.36):
    disk(x,y,z,r*1.45,h*.24,steel)
    disk(x,y,z+h*.24,r,h*.76,slate)
    for t in [.63,.82,.97]:disk(x,y,z+h*t,r*1.04,.15,brick if t<.9 else ivory)
    disk(x,y,z+h+.05,r*.79,.07,black)
    disk(x,y,z+h+.13,r*.57,.02,amber)

def ac(x,y,z,r=.34):
    slab(x,y,z,r*2.65,r*2.65,.34,shell)
    disk(x,y,z+.34,r,.08,black)
    for i in range(3):slab(x,y,z+.42,r*1.65,.07,.04,slate,.05,pi*i/3)
    disk(x,y,z+.46,r*.18,.04,ivory)

def windows(x,y,z,w,d,count,m):
    for j in range(count):
        t=(j+.5)/count-.5
        light=m if R.random()>.28 else glass
        slab(x+t*w,y-d*.5-.025,z,w*.62/count,.07,.17,light)
        slab(x+w*.5+.025,y+t*d,z,.07,d*.61/count,.17,light)

def tower(x,y,w,d,floors,m,light=lit):
    slab(x,y,.23,w+.24,d+.24,.42,steel)
    slab(x,y,.61,w,d,floors*.66,glass)
    for i in range(floors):
        z=.61+i*.66
        slab(x,y,z,w+.19,d+.19,.26,m)
        windows(x,y,z+.32,w,d,5,light)
    z=.61+floors*.66
    slab(x,y,z,w+.26,d+.26,.22,m)
    slab(x,y,z+.22,w*.87,d*.85,.07,steel)
    slab(x-w*.16,y,z+.29,w*.43,d*.74,.35,m)
    ac(x+w*.23,y-d*.19,z+.29,min(.34,w*.13))
    ac(x+w*.23,y+d*.2,z+.29,min(.34,w*.13))
    if floors>=6:
        disk(x-w*.2,y,z+.6,.064,1.1,ivory)
        disk(x-w*.2,y,z+1.7,.08,.12,red)

def shed(x,y,w,d,h,m):
    slab(x,y,.2,w,d,h,steel)
    for i in [-1,1]:
        piece(m,(x+i*w*.25,y,h+.4),(w*.54,d+.27,.19),rot=(0,i*.15,0))
        for j in range(6):
            slab(x+i*w*.24,y+(j-2.5)*d/6,h+.52,w*.28,.12,.04,ivory if j%3==0 else slate)
    slab(x,y-d/2-.03,.3,w*.61,.09,h*.76,black)
    slab(x,y-d/2-.09,h*.83,w*.58,.13,.09,lit)

def cargo(x,y,n,rows):
    for j in range(rows):
        for i in range(n):
            xx=x+i*1.44; yy=y+j*.72
            top=R.choice([.48,.88])
            slab(xx,yy,.21,1.31,.59,top,R.choice([sand,turq,brick,shell,blue,ivory]))
            for t in range(6):slab(xx+(t-2.5)*.2,yy,.21+top,.03,.53,.024,steel)

def crane(x,y,z,length):
    for i in [-1,1]:
        slab(x+i*length*.46,y,.2,.24,.98,z,gold)
        bar(x+i*length*.46,y,.3,-i*.65,0,z-.2,.1,gold)
    slab(x,y,z,length,.63,.25,gold)
    slab(x,y,z+.25,length,.21,.06,steel)
    slab(x+.42,y,z+.32,1,.88,.54,ivory)
    bar(x+.42,y,z,0,0,-1.14,.06,black)
    slab(x+.42,y,z-1.15,.81,.23,.18,gold)

def tank(x,y,r,h):
    disk(x,y,.22,r,h,shell)
    for t in [.32,.78]:disk(x,y,h*t+.22,r+.044,.15,brick)
    disk(x,y,h+.22,r+.06,.14,ivory)
    disk(x,y,h+.36,r*.83,.09,slate)
    disk(x+.22,y,h+.45,r*.21,.12,steel)
    slab(x,y-r,.34,.19,.13,h,bronze)

def foundation(k):
    if k in [1,2,3,10]:
        disk(0,0,0,6.36,.24,ash);rim(0,0,.24,6.1,sand,40)
    else:
        slab(0,0,0,12.52,12.48,.22,ash,.23)
        for i in [-1,1]:
            slab(6*i,0,.22,.12,11.8,.05,shell)
            slab(0,6*i,.22,11.8,.12,.05,shell)
        for j in range(11):
            slab(j-5,-5.7,.22,.58,.093,.04,gold)
    for j in range(4):
        a=(j+.5)*pi/2
        x=5.75*cos(a);y=5.75*sin(a)
        disk(x,y,.24,.088,.85,black);disk(x,y,1.09,.14,.09,lit)

def district(k):
    foundation(k)
    if k==0:
        for x,y,w,l in [(-3.7,2,3,5),(.1,2,3.3,9),(3.85,2,2.9,6),(-2.95,-2.6,3.5,4),(2.87,-2.7,3.1,3)]:
            tower(x,y,w,3.5,l,ivory,ice)
        disk(0,-2.7,.25,1.08,.45,slate)
        rim(0,-2.7,.7,.81,cyan,12)
        slab(0,-2.7,.7,.58,.58,2,glass,.15,.78)
    elif k==1:
        disk(0,0,.23,4.4,.87,steel);disk(0,0,1.1,3.92,.3,slate)
        rim(0,0,1.42,3.55,gold,24)
        disk(0,0,1.42,2.88,.4,black)
        for i in range(8):
            a=i*pi/4
            slab(4.78*cos(a),4.78*sin(a),.25,1.59,2.8,1.75,slate,.22,a)
            slab(4.8*cos(a),4.8*sin(a),2,1.2,1.78,.12,steel,.06,a)
            slab(4.8*cos(a),4.8*sin(a),2.12,.29,1.12,.11,red,.03,a)
    elif k==2:
        for j in range(6):
            disk(0,0,.25+j*.21,2.34+j*.48,.22,bronze if j%2 else steel)
        for j in range(6):disk(0,0,1.55+j*.075,4.67-j*.59,.08,black if j%2 else brick)
        rim(0,0,2.01,1.35,amber)
        for x in [-3,3]:
            bar(x,-2,.32,-x*.48,2,5,.33,gold)
            bar(x,2,.32,-x*.48,-2,5,.33,gold)
        slab(0,0,5.32,4.4,1.17,.48,bronze)
        disk(0,0,2.15,.46,3.9,steel);disk(0,0,5.88,.7,.32,amber)
    elif k==3:
        disk(0,0,.26,5.28,.16,steel);disk(0,0,.42,4.99,.06,ash)
        rim(0,0,.5,4.72,ivory,40,.16);rim(0,0,.5,3.82,gold,30)
        for j in [-1,1]:
            tower(j*4.74,2.65,1.45,1.45,4,shell)
            cargo(j*4.5,-2.8,1,2)
        for j in range(12):
            a=j*pi/6;disk(5.3*cos(a),5.3*sin(a),.5,.12,.05,cyan)
    elif k==4:
        for x in [-3.4,3.4]:
            shed(x,.65,3.3,7,2.7,brick)
            for i in range(2):stack(x+(i-.5)*1.35,3.13,3,2.75,.45)
        for i in [-1,1]:
            disk(0,i*1.66,.24,1.55,1.4,black);disk(0,i*1.66,1.64,1.21,.1,lava)
            rim(0,i*1.66,1.77,1.38,bronze)
        crane(0,-3.93,3.26,9.8);cargo(-4.5,-5,7,1)
    elif k==5:
        for j in range(4):
            x=(j-1.5)*2.72
            slab(x,0,.23,2.49,10,.43,ivory)
            for i in range(4):slab(x+(i-1.5)*.55,0,.66,.5,9.6,.13,leaf if (j+i)%2 else green)
            for y in range(-4,5,2):slab(x,y,.79,2.5,.08,.12,shell)
        ball(turq,(0,0,.71),(4.2,4.2,3.5));disk(0,0,2.41,.42,.1,ivory)
    elif k==6:
        for x in [-3.55,0,3.55]:
            for y in [2,-2]:tank(x,y,1.51,2.2 if x else 3.3)
            bar(x,-4.7,.58,0,9.4,0,.2,bronze)
        bar(-4.7,-4.7,.58,9.4,0,0,.25,ivory)
    elif k==7:
        for x in [-4,4]:
            shed(x,.52,2.44,8.4,2.15,ivory)
        for i in range(4):cargo(-1.96,i*2.2-3.6,4,2)
        crane(0,2,4,10);crane(0,-2.51,4,10)
    elif k==8:
        for x in [-3.71,3.71]:
            tower(x,1.4,2.45,6.4,3,steel,ice)
            shed(x,-3.3,2.6,2.7,1.5,slate)
        disk(0,.5,.22,2.7,2.1,slate)
        disk(0,.5,2.32,2.45,.31,black)
        ball(ivory,(0,.5,2.62),(4.41,4.41,4.18))
        rim(0,.5,2.66,2.32,cyan)
        for x in [-2,2]:
            disk(x,-3.35,.26,.16,4.25,steel)
            disk(x,-3.35,4.51,.18,.21,red)
    elif k==9:
        for j in [-1,1]:
            tower(j*3.79,1,2.64,7,5,ivory,lit)
            slab(j*3.79,-2.57,2,2.26,.22,1.48,neon if j<0 else cyan)
        slab(0,.65,.3,4.64,7.2,1.5,glass)
        for i in range(7):slab(0,3.36-i*.93,1.8,4.68,.17,.27,shell)
        rim(0,-3,.34,1.89,ice)
        disk(0,-3,.23,1.49,.19,turq);disk(0,-3,.43,.39,1.79,cyan)
    elif k==10:
        for j in range(8):
            a=j*pi/4;x,y=4.85*cos(a),4.85*sin(a)
            disk(x,y,.26,.83,2,steel);disk(x,y,2.26,.68,.15,red)
            bar(x,y,2.37,-x,-y,1.2,.13,bronze)
        disk(0,0,.26,2.43,3.12,shell);ball(red,(0,0,3.25),(4,4,2.58))
        for j in range(4):rim(0,0,3.4+j*.29,2.68-j*.33,ivory,18)
    elif k==11:
        for i,x in enumerate([-3.7,0,3.7]):
            for y in [-2.3,2.3]:shed(x,y,3.2,3.91,1.63,[turq,ivory,brick][i])
        cargo(-4.9,-5.21,8,1)
    elif k==12:
        for i,x in enumerate([-3.5,.0,3.55]):
            tower(x,2,2.77,5.2,[5,7,4][i],(sand,ivory,turq)[i])
        tower(-2.5,-3.2,5.1,2.97,3,ivory)
        tower(3.1,-3,3.9,2.45,2,shell)
    elif k==13:
        for x in [-3.9,0,3.9]:
            for y in [-3.7,0,3.7]:
                tower(x,y,2.62,2.63,R.choice([1,2,3]),R.choice([sand,slate,ivory,brick]))
    elif k==14:
        shed(-2.64,.4,4.8,9.25,2.35,turq)
        shed(2.66,2.82,4.7,3.65,1.75,brick)
        cargo(1,-4.23,3,6);crane(2.54,-1.62,2.38,5)
    else:
        for x in [-3.83,3.83]:
            tower(x,0,2.55,8.6,4,shell,lit)
        for y in [-2.8,2.8]:tower(0,y,3.82,3.43,6,ivory,ice)
        slab(0,0,.28,4.66,1.86,.21,leaf)
        for i in range(6):ball(leaf,(-1.91+i*.74,0,.67),(.88,.85,1.1))

names=['Population','Batteries','Drill','Starport','Smelter','Hydroponics','Tank farm','Shipyard',
       'Command','Commerce','Shield','Fabrication','Habitat','Tenements','Depot','Garden towers']
if __name__ == '__main__':
    for k,name in enumerate(names):
        f.group=bpy.data.collections.new(name)
        district(k)
        obj=place(name,None,s.collection)
        obj.instance_type='COLLECTION'
        obj.instance_collection=f.group
        obj.location=((k%4-1.5)*16,((1.5-k//4)*16-.48)/cos(tilt),0)
    bpy.context.preferences.filepaths.save_version=0
    (out/'build').mkdir(exist_ok=True)
    bpy.ops.wm.save_as_mainfile(filepath=str(out/'build/Colony.blend'))
    bpy.ops.render.render(write_still=True)
