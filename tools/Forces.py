"""Blender 5.2 offline orthographic sprite baker. Run in background from repository root."""
import bpy, bmesh, math
from pathlib import Path
from math import pi, cos, sin
from mathutils import Vector
from functools import lru_cache

out = Path(__file__).resolve().parents[1]
bpy.ops.wm.read_factory_settings(use_empty=True)
s=bpy.context.scene
s.render.engine='CYCLES'
s.cycles.samples=28
s.cycles.max_bounces=2
s.cycles.use_denoising=True
s.render.film_transparent=True
s.render.resolution_x=s.render.resolution_y=2048
s.render.resolution_percentage=100
s.render.image_settings.file_format='PNG'
s.render.image_settings.color_mode='RGBA'
s.render.filepath=str(out/'graphics/dropamarine/forces.png')
s.view_settings.view_transform='AgX'
s.view_settings.exposure=.5
s.world=bpy.data.worlds.new('Cool fill')
s.world.color=(.36,.45,.62)
prefs=bpy.context.preferences.addons['cycles'].preferences
try:
    prefs.compute_device_type='OPTIX'
    prefs.get_devices()
    for device in prefs.devices: device.use=device.type=='OPTIX'
    if any(d.use for d in prefs.devices): s.cycles.device='GPU'
except (TypeError,RuntimeError):
    pass

def place(name,data,collection):
    ob=bpy.data.objects.new(name,data)
    collection.objects.link(ob)
    return ob

tilt=.48
camera=place('Orthographic',bpy.data.cameras.new('Lens'),s.collection)
camera.data.type='ORTHO'
camera.data.ortho_scale=16
camera.location=(0,-30*sin(tilt),30*cos(tilt))
camera.rotation_euler=(tilt,0,0)
s.camera=camera
for xyz,power,col in [((-5,-6,9),3.5,(1,.84,.67)),((2,5,5),2.8,(.66,.84,1))]:
    light=place('Sun',bpy.data.lights.new('Sun','SUN'),s.collection)
    light.data.energy=power
    light.data.angle=.26
    light.data.color=col
    light.rotation_euler=Vector(xyz).to_track_quat('Z','Y').to_euler()

def finish(name,rgb,metal=.38,glow=0):
    m=bpy.data.materials.new(name)
    m.use_nodes=True
    c=tuple((x/255)**2.2 for x in bytes.fromhex(rgb))+(1,)
    p=m.node_tree.nodes.get('Principled BSDF').inputs
    p['Base Color'].default_value=c
    p['Metallic'].default_value=metal
    p['Roughness'].default_value=.39
    p['Emission Color'].default_value=c
    p['Emission Strength'].default_value=glow
    m.diffuse_color=c
    return m

black=finish('Flexible seals','172231',.18)
steel=finish('Gunmetal','475465')
shell=finish('Titanium','8995a3')
ivory=finish('Ceramic','c6c7ba')
bronze=finish('Heat shield','a97642')
amber=finish('Amber glass','ff9816',.63,.36)
blue=finish('Fleet blue','15618a')
rust=finish('Oxide','af3e23')
cyan=finish('Blue IFF','4be8ff',.25,.52)
red=finish('Red IFF','ff5b27',.25,.55)

@lru_cache(None)
def part(kind,dims,mat,bevel):
    mesh=bpy.data.meshes.new(kind)
    b=bmesh.new()
    if kind=='plate': bmesh.ops.create_cube(b,size=1)
    if kind=='shell': bmesh.ops.create_uvsphere(b,u_segments=20,v_segments=12,radius=.5)
    if kind=='tube': bmesh.ops.create_cone(b,cap_ends=True,segments=16,radius1=.5,radius2=.5,depth=1)
    bmesh.ops.scale(b,vec=dims,verts=list(b.verts))
    if bevel:
        bmesh.ops.bevel(b,geom=list(b.edges),offset=min(dims)*bevel,segments=2,affect='EDGES')
    if kind=='shell':
        for f in b.faces: f.smooth=True
    b.to_mesh(mesh)
    b.free()
    mesh.materials.append(mat)
    return mesh

shift=Vector((0,0,0))
def piece(mat,pos,dims,kind='plate',rot=(0,0,0),bevel=.14):
    ob=place(mat.name,part(kind,dims,mat,0 if kind=='shell' else bevel),group)
    ob.location=Vector(pos)+shift
    ob.rotation_euler=rot
    return ob

def ball(m,p,d): piece(m,p,d,'shell')
def tube(m,p,r,length,along=False):
    piece(m,p,(r*2,r*2,length),'tube',(0,pi/2 if along else 0,0),.08)
def weapon(y,z,heavy=False):
    piece(black,(.63,y,z),(.98,.23,.23))
    piece(steel,(.73,y,z+.08),(.72,.26,.17))
    piece(shell,(.82,y,z+.17),(.36,.09,.06))
    tube(steel,(1.21,y,z),.087,.46,True)
    tube(black,(1.44,y,z),.125,.2,True)
    tube(bronze,(1.51,y,z),.115,.04,True)
    for j in range(4): piece(black,(.6+j*.11,y,z+.15),(.04,.25,.055))
    if heavy:
        tube(steel,(1.23,y,z-.17),.092,.55,True)
        piece(mark,(.41,y,z+.18),(.18,.16,.04))

PHASES=8
def gait(phase,side,reach,height):
    """Foot offset. Planted feet slide back at constant speed, so they track the ground."""
    if phase is None:return 0,0
    t=(phase/PHASES+(0 if side>0 else .5))%1
    if t<.5:return reach*(1-4*t),0
    t=t*2-1
    return reach*(2*t*t*(3-2*t)-1),height*sin(pi*t)

def marine(heavy,phase=None):
    global shift
    # Original sealed assault armour: mantle, articulated greaves, brow and gorget.
    plate=finishBlue if mark==cyan else finishRed
    trim=brass if heavy else shell
    for sign in [-1,1]:
        x,lift=gait(phase,sign,.56,.42)
        shift=Vector((0,0,lift))
        y=sign*(.31 if heavy else .285)
        piece(black,(x+.11,y,.14),(.77,.47,.23),bevel=.29)
        ball(plate,(x+.19,y,.26),(.75,.495,.38))
        piece(plate,(x,y,.53),(.49,.5,.67),bevel=.33)
        ball(black,(x+.12,y,.79),(.52,.5,.5))
        ball(plate,(x+.26,y,.81),(.44,.55,.58))
        ball(plate,(x*.64,y,1.12),(.54,.535,.77))
        piece(trim,(x+.463,y,.8),(.062,.23,.071))
    # Lean into the run, dip on each footfall and roll the shoulders with the stride.
    walk=0 if phase is None else phase/PHASES*2*pi
    shift=Vector((0,0,0)) if phase is None else Vector((.13,.09*sin(walk),-.07*cos(2*walk)))
    ball(black,(0,0,1.46),(.94,1.19,1.02))
    tube(iron,(0,0,1.35),.57,.19)
    piece(brass,(.51,0,1.35),(.125,.31,.22))
    ball(plate,(.13,0,1.83),(1.12,1.34,1.07))
    piece(black,(-.57,0,1.86),(.58,1.13,1.29),bevel=.22)
    piece(plate,(-.675,0,2.13),(.51,1.26,.91),bevel=.22)
    for i in range(4):piece(black,(-.85+i*.116,0,2.591),(.051,.65,.033))
    tube(black,(.08,0,2.22),.55,.32)
    tube(plate,(.11,0,2.29),.516,.25)
    ball(plate,(.15,0,2.542),(.78,.785,.819))
    piece(plate,(.1,0,2.914),(.48,.122,.11),bevel=.42)
    ball(black,(.457,0,2.554),(.31,.666,.32))
    piece(steel,(.525,0,2.363),(.34,.459,.369),bevel=.32)
    for j in range(4):piece(black,(.697,(j-1.5)*.083,2.345),(.04,.048,.18))
    for sign in [-1,1]:
        piece(optic,(.579,sign*.166,2.562),(.093,.246,.063),rot=(sign*.2,0,-sign*.17),bevel=.37)
        piece(plate,(.557,sign*.161,2.677),(.171,.326,.113),rot=(sign*.25,0,-sign*.17))
        piece(trim,(.523,sign*.335,1.977),(.091,.466,.114),rot=(sign*.34,0,0))
        ball(steel,(.21,sign*.367,2.463),(.31,.18,.31))
        tube(steel,(-.624,sign*.634,2.196),.24,.83)
        tube(black,(-.624,sign*.634,2.624),.207,.049)
        tube(bronze,(-.624,sign*.634,2.661),.133,.033)
        y=sign*(.827 if heavy else .78)
        ball(black,(.06,y,1.844),(.79,.75,.98))
        ball(plate,(0,y,2.163),(1.19 if heavy else 1.075,.939,1.056))
        piece(trim,(0,y,2.12),(1.21 if heavy else 1.09,.959,.083),'tube')
        ball(plate,(0,y,2.242),(1.145 if heavy else 1.047,.91,1.006))
        piece(mark,(.06,y,2.73),(.336,.12,.053))
        for dx in [-.25,0,.25]:
            ball(trim,(dx,y+sign*.281,2.583 if dx==0 else 2.522),(.117,)*3)
        ball(plate,(.514,y*.92,1.762),(.88,.521,.53))
        ball(black,(.843,y*.8,1.771),(.413,.467,.46))
    # Box magazine, perforated heat jacket, ring sight and a recessed bore.
    piece(black,(1.114,-.47,1.813),(1.511,.413,.42),bevel=.09)
    piece(steel,(1.009,-.47,1.964),(.897,.437,.246))
    piece(black,(.91,-.47,1.995),(.26,.15,.33))
    piece(iron,(1.177,-.47,1.461),(.38,.31,.53),rot=(0,-.19,0))
    for j in range(4):piece(shell,(1.422+j*.118,-.47,2.027),(.051,.382,.047))
    tube(iron,(1.917,-.47,1.856),.172,.295,True)
    tube(black,(2.07,-.47,1.856),.119,.016,True)
    for i in range(4):
        piece(black,(.917,-.676,1.854+i*.067),(.462,.045,.032))
    piece(shell,(1.21,-.469,2.078),(.071,.427,.068))
    piece(plate,(.545,.362,1.593),(.72,.45,.48),rot=(0,.1,-.56),bevel=.35)
    if heavy:
        piece(plate,(.935,.228,1.615),(.445,.989,.474),bevel=.33)
        ball(black,(1.01,-.195,1.609),(.48,.41,.43))
        tube(steel,(1.38,-.47,1.58),.157,1.33,True)
        piece(iron,(-.41,.89,2.644),(.78,.571,.5))
        for j in range(3):tube(brass,(-.41,.72+.17*j,2.89),.067,.074)
    else:
        piece(plate,(.878,.212,1.739),(.414,.932,.377),bevel=.31)
        piece(brass,(.895,.214,1.929),(.32,.14,.059))
    shift=Vector((0,0,0))

finishBlue=finish('Cobalt enamel','24539d',.32)
finishRed=finish('Vermilion enamel','a43525',.34)
brass=finish('Burnished brass','c59748',.48)
optic=finish('Helmet optics','ff4614',.16,3.6)

olive=finish('Field olive','697044',.27)
dust=finish('Sun faded khaki','9d9161',.25)
sand=finish('Desert earth','a28055',.24)
rubber=finish('Rubber','22231f',.02)
iron=finish('Oiled track','494738',.68)
rim=finish('Worn edges','b4ac82')
canvas=finish('Stowed canvas','594d35',.1)
def enamel(mat):
    # Scuffed paint at two scales, using object coordinates instead of baked image textures.
    tree=mat.node_tree
    p=tree.nodes.get('Principled BSDF').inputs
    noise=tree.nodes.new('ShaderNodeTexNoise')
    coords=tree.nodes.new('ShaderNodeTexCoord')
    tree.links.new(coords.outputs['Object'],noise.inputs['Vector'])
    noise.inputs['Scale'].default_value=9.5
    noise.inputs['Detail'].default_value=5
    ramp=tree.nodes.new('ShaderNodeValToRGB')
    for point,pos,value in zip(ramp.color_ramp.elements,[.32,.72],[.54,1.27]):
        point.position=pos
        point.color=tuple(c*value for c in mat.diffuse_color[:3])+(1,)
    tree.links.new(noise.outputs['Fac'],ramp.inputs[0])
    tree.links.new(ramp.outputs['Color'],p['Base Color'])
    bump=tree.nodes.new('ShaderNodeBump')
    bump.inputs['Strength'].default_value=.19
    bump.inputs['Distance'].default_value=.018
    tree.links.new(noise.outputs['Fac'],bump.inputs['Height'])
    tree.links.new(bump.outputs['Normal'],p['Normal'])
for m in [olive,sand,dust,iron,canvas,finishBlue,finishRed]:enamel(m)

def tank(turret):
    # X forward, turret ring at origin. Separate layers share pivot height.
    paint=olive if mark==cyan else sand
    def wheel(m,pos,r,d):
        piece(m,pos,(r*2,r*2,d),'tube',(pi/2,0,0),.05)
    if turret:
        tube(iron,(0,0,1.47),1.13,.16)
        ball(paint,(-.08,0,1.66),(2.74,2.52,1.35))
        ball(paint,(-.22,0,1.87),(2.38,2.33,.93))
        # Gun mantlet, dust cover, long smooth tube and near-muzzle evacuator.
        ball(canvas,(1.02,0,1.77),(.69,.79,.68))
        for j in range(4):tube(paint,(1.14+.095*j,0,1.78),.34-.043*j,.11,True)
        tube(paint,(3.43,0,1.78),.122,4.22,True)
        tube(paint,(5.02,0,1.78),.166,.56,True)
        for x in (1.7,4.74,5.31,5.52):tube(iron,(x,0,1.78),.143,.046,True)
        tube(rubber,(5.55,0,1.78),.087,.012,True)
        for side in (-1,1):
            y=side*.535
            tube(iron,(-.26,y,2.255),.42,.105)
            tube(paint,(-.26,y,2.33),.363,.115)
            tube(dust,(-.26,y,2.397),.285,.036)
            piece(iron,(-.33,y,2.44),(.16,.35,.067))
            piece(paint,(-.22,side*1.18,1.78),(1.33,.18,.36))
            for x in (-.82,-.29,.29):
                piece(iron,(x,side*1.23,1.79),(.04,.14,.42))
            piece(mark,(-.12,side*1.107,1.957),(.47,.14,.065))
            tube(iron,(.17,y,2.28),.098,.16)
        tube(iron,(.96,-.68,2.016),.196,.258,True)
        tube(ivory,(1.1,-.68,2.016),.154,.04,True)
        tube(iron,(-.83,-.49,2.68),.025,1.38)
        tube(iron,(-.58,.63,2.491),.079,.262)
        piece(rubber,(-.51,.63,2.61),(.8,.18,.18))
        tube(iron,(.33,.63,2.62),.046,1.07,True)
        piece(paint,(-.43,.87,2.55),(.42,.32,.34))
        piece(canvas,(-1.29,0,1.86),(.38,1.38,.38),bevel=.38)
        for y in [-.43,.43]:piece(iron,(-1.29,y,1.86),(.42,.1,.41))
        return
    piece(iron,(-.46,0,.81),(5.7,2.52,.83),bevel=.28)
    piece(paint,(-.56,0,1.19),(5.27,2.61,.49))
    piece(paint,(2.14,0,1.03),(1.28,2.52,.193),rot=(0,.62,0))
    piece(paint,(2.37,0,.54),(.72,2.41,.148),rot=(0,-.43,0))
    piece(iron,(2.19,0,1.16),(.135,2.11,.11))
    for y in (-.86,.86):
        piece(black,(2.16,y,1.17),(.26,.15,.14))
    for sign in (-1,1):
        y=sign*1.39
        piece(rubber,(-.34,y,.57),(5.78,.55,1.05),bevel=.4)
        for x in (-3.14,2.32):
            wheel(iron,(x,y,.55),.422,.532)
            wheel(paint,(x,y+sign*.275,.55),.304,.081)
            wheel(iron,(x,y+sign*.33,.55),.158,.068)
        for x in [-2.46,-1.49,-.52,.46,1.73]:
            wheel(rubber,(x,y,.51),.48,.59)
            wheel(paint,(x,y+sign*.3,.51),.394,.07)
            wheel(iron,(x,y+sign*.35,.51),.205,.06)
            wheel(paint,(x,y+sign*.39,.51),.128,.05)
            for dot in range(8):
                a=dot*pi*.25
                wheel(iron,(x+.291*cos(a),y+sign*.344,.51+.291*sin(a)),.056,.025)
                wheel(dust,(x+.149*cos(a),y+sign*.394,.51+.149*sin(a)),.023,.035)
        for j in range(32):
            x=-3.17+j*.18
            piece(iron,(x,y,1.045),(.14,.68,.096))
            piece(iron,(x,y,.053),(.15,.66,.082))
        for end in [-1,1]:
            for j in range(8):
                a=(j+.5)*pi/8
                piece(iron,(-.38+end*(2.77+.5*sin(a)),y,.55+.5*cos(a)),
                      (.17,.66,.1),rot=(0,end*a,0))
        piece(paint,(-.35,y,1.18),(5.98,.79,.12))
        piece(paint,(2.67,y,1.056),(.47,.76,.126),rot=(0,.58,0))
        for j in range(4):
            x=-2.68+j*1.09
            piece(paint,(x,y,1.39),(1.03,.62,.325))
            piece(dust,(x,y,1.56),(.9,.57,.035))
            for dx in [-.34,.34]:piece(iron,(x+dx,y,1.59),(.044,.57,.04))
        piece(mark,(1.18,y,1.267),(.19,.63,.04))
        for x in [-2.45,-1.36,-.28,.82]:
            piece(paint,(x,y+sign*.297,1.43),(.45,.07,.087))
        for dx in [-.41,.41]:
            piece(iron,(1.93+dx,y,1.26),(.07,.702,.091))
        tube(iron,(1.95,y,1.38),.137,.24,True)
        tube(ivory,(2.08,y,1.38),.102,.026,True)
        # External fuel drums and mounting straps.
        wheel(paint,(-3.57,sign*.72,1.24),.32,1.32)
        for dy in (-.38,.38):wheel(iron,(-3.57,sign*.72+dy,1.24),.337,.055)
        piece(iron,(-2.28,sign*.55,1.46),(1.65,.96,.074))
        for j in range(12):piece(paint,(-3.02+j*.132,sign*.55,1.53),(.061,.88,.046))
    tube(iron,(0,0,1.425),1.21,.098)
    tube(paint,(1.48,-.62,1.48),.305,.14)
    piece(iron,(1.65,-.62,1.56),(.105,.36,.075))

def legs(heavy,phase=None):
    # Digitigrade legs solved from hip to ankle, so knees flex through the stride.
    for i in [-1,1]:
        x,lift=gait(phase,i,.6,.62)
        y=i*.66
        piece(black,(x,y,.17+lift),(1.07,.68,.33),rot=(0,.42*lift,0))
        piece(armor,(x+.22,y,.4+lift),(.65,.65,.35),rot=(0,.42*lift,0))
        hip,ankle=Vector((0,0,2.26)),Vector((x,0,.35+lift))
        upper,lower=.94,1.09
        line=ankle-hip
        d=min(line.length,upper+lower-.002)
        along=(upper*upper-lower*lower+d*d)/(2*d)
        bend=math.sqrt(max(0,upper*upper-along*along))
        line.normalize()
        knee=hip+line*along+Vector((line.z,0,-line.x))*bend
        def link(mat,a,b,dims):
            v=b-a
            piece(mat,((a.x+b.x)/2,y,(a.z+b.z)/2),dims,rot=(0,math.atan2(v.x,v.z),0))
        link(steel,ankle,knee,(.44,.52,1.26))
        ball(black,(knee.x,y,knee.z),(.63,.68,.66))
        link(shell,knee,hip,(.71,.72,1.2))
        ball(steel,(0,y,2.26),(1,.89,.93))
    piece(steel,(-.05,0,2.32),(.86,1.3,.52),bevel=.3)

def torso(heavy):
    for i in [-1,1]:
        y=i*1.22
        piece(black,(0,y,2.76),(1.12,.66,.79))
        piece(armor,(-.2,y,3.24),(1.43,.95,.83),bevel=.34)
        piece(mark,(-.41,y,3.658),(.24,.8,.05))
        piece(steel,(.73,y,2.83),(1.16,.64,.76))
        if heavy:
            piece(steel,(-.2,y,3.82),(1.14,.91,.61),rot=(0,-.17,0))
            for j in range(3):
                for l in range(2):
                    tube(black,(.42,y+.25*(j-1),3.8+l*.22),.11,.19,True)
                    tube(bronze,(.52,y+.25*(j-1),3.8+l*.22),.072,.03,True)
        for d in ([-.16,.16] if heavy else [0]):
            tube(black,(1.52,y+d,2.87),.14,.98,True)
            tube(shell,(1.7,y+d,2.87),.15,.14,True)
            tube(steel,(1.98,y+d,2.87),.16,.26,True)
        if heavy:
            # Canted launcher lids and contrasting reinforced spines, visible from orbit.
            piece(bronze,(-.2,y,4.13),(1.06,.86,.09),rot=(0,-.17,0))
            for j in range(4):
                piece(black,(-.54+j*.21,y,4.126+j*.036),(.125,.66,.065))
                for side in [-1,1]:
                    tube(mark,(-.54+j*.21,y+side*.19,4.17+j*.036),.052,.04)
            piece(shell,(.63,y,3.32),(.57,.58,.15))
            piece(mark,(.55,y,3.414),(.11,.58,.031))
        else:
            piece(steel,(.7,y,3.275),(.47,.47,.11))
            piece(shell,(.46,y,3.564),(.23,.55,.16))
    piece(steel,(-.27,0,2.91),(1.68,1.98,1.34),bevel=.3)
    piece(armor,(.25,0,3.26),(1.43,1.75,1.23),bevel=.34)
    ball(black,(.69,0,3.49),(1.05,1.36,1.01))
    ball(amber,(.83,0,3.58),(.87,1.04,.81))
    piece(armor,(.59,0,3.97),(.61,1.14,.15))
    piece(steel,(.02,0,3.85),(.5,1.08,.21))
    piece(mark,(.21,0,3.969),(.08,.89,.06))
    for j in range(4):
        piece(black,(-.18+j*.085,0,3.963),(.04,.73,.043))
    if heavy:
        piece(ivory,(.59,0,4.022),(.51,.96,.08))
        piece(armor,(.59,0,4.071),(.51,.21,.063))
    for y in [-.58,.58]:
        tube(black,(-.81,y,3.66),.245,.44)
        tube(shell,(-.81,y,3.87),.228,.1)
        tube(black,(-.81,y,3.93),.181,.08)
    for j in range(4):piece(steel,(-.51+j*.17,0,3.72),(.08,.73,.21))

PITCH=[4.87,4.87,9.2,5.47,5.67]
HEIGHT=[1.84,1.84,1.32,2.52,2.52]
def collection(name,build):
    global group
    group=bpy.data.collections.new(name)
    build()
    return group

def bake(name,cells):
    """Render one 2048px sheet. Each cell is (collection, unit, left, top, size, yaw) in pixels."""
    items=[]
    for model,unit,left,top,size,yaw in cells:
        item=place(model.name,None,s.collection)
        item.instance_type='COLLECTION'
        item.instance_collection=model
        pitch=PITCH[unit]*128/size
        item.scale=(1/pitch,)*3
        item.location=((left+size/2)/128-8,(8-(top+size/2)/128-HEIGHT[unit]*sin(tilt)/pitch)/cos(tilt),0)
        item.rotation_euler=(0,0,yaw)
        items.append(item)
    s.render.filepath=str(out/f'graphics/dropamarine/{name}.png')
    bpy.ops.render.render(write_still=True)
    for item in items:item.hide_render=True

if __name__ == '__main__':
    # Every row holds 16 directions for each side.
    troops,walkers,bodies=[],([],[]),[]
    for team in range(2):
        armor,mark=(blue,cyan) if team==0 else (rust,red)
        for kind in range(2):
            # Row 0 stands. Rows 1-8 are the run cycle.
            for row in range(PHASES+1):
                model=collection(f'Infantry {kind} {team} {row}',lambda:marine(kind==1,row-1 if row else None))
                troops+=[(model,kind,(team*16+j)*64,(kind*9+row)*64,64,-j*pi/8) for j in range(16)]
                if row==0:troops.append((model,kind,kind*128,1280+team*128,128,-1.03))
        model=collection(f'Tank {team}',lambda:(tank(0),tank(1)))
        PITCH[2]=12.3
        troops.append((model,2,256,1280+team*128,128,-1.03))
        for kind in range(2):
            for phase in range(PHASES):
                model=collection(f'Legs {kind} {team} {phase}',lambda:legs(kind==1,phase))
                walkers[kind].extend((model,3+kind,j*128,(team*8+phase)*128,128,-j*pi/8) for j in range(16))
            model=collection(f'Torso {kind} {team}',lambda:torso(kind==1))
            bodies+=[(model,3+kind,j%8*256,((team*2+kind)*2+j//8)*256,256,-j*pi/8) for j in range(16)]
            model=collection(f'Walker {kind} {team}',lambda:(legs(kind==1),torso(kind==1)))
            troops.append((model,3+kind,384+kind*128,1280+team*128,128,-1.03))
    # Each file is the editable source scene as well as a reproducible bake.
    bpy.context.preferences.filepaths.save_version=0
    bpy.ops.wm.save_as_mainfile(filepath=str(out/'build/GroundForces.blend'))
    bake('forces',troops)
    bake('strider',walkers[0])
    bake('colossus',walkers[1])
    bake('torsos',bodies)
