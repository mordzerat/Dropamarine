"""High-resolution independently rotating armour and a model inspection render."""
import sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parent))
import Forces as f
from Forces import bpy, s, out, place, camera, sin, cos, pi, tilt
s.render.filepath=str(out/'graphics/dropamarine/armor.png')
s.cycles.samples=40
s.view_settings.exposure=.14
camera.data.ortho_scale=8
parts=[]
for team in range(2):
    f.mark=f.cyan if team==0 else f.red
    for turret in (0,1):
        f.group=bpy.data.collections.new(('Turret' if turret else 'Hull')+str(team))
        f.tank(turret)
        parts.append(f.group)
        pitch=12.3 if turret else 9.2
        for i in range(16):
            ob=place(f.group.name,None,s.collection)
            ob.instance_type='COLLECTION'
            ob.instance_collection=f.group
            ob.scale=(1/pitch,)*3
            row=team*4+turret*2+i//8
            ob.location=(i%8-3.5,(3.5-row-1.32*sin(tilt)/pitch)/cos(tilt),0)
            ob.rotation_euler=(0,0,-pi*i/8)
bpy.context.preferences.filepaths.save_version=0
(out/'build').mkdir(exist_ok=True)
bpy.ops.wm.save_as_mainfile(filepath=str(out/'build/Armor.blend'))
bpy.ops.render.render(write_still=True)
# Inspect the actual meshes at a lower viewing angle, away from the overhead camera.
for ob in list(s.objects):
    if ob.instance_type=='COLLECTION': ob.hide_render=True
f.mark=f.cyan
f.armor=f.blue
for i in range(2):
    f.group=bpy.data.collections.new('Assault suit '+str(i))
    f.marine(i==1)
    parts.append(f.group)
for idx,x,y,z,yaw,scale in [(0,-1.5,1,0,-.04,1),(1,-1.5,1,0,.06,1),(4,2,-2.35,0,-1.14,.76),(5,3.55,-2.4,0,-1.32,.76)]:
    ob=place(parts[idx].name,None,s.collection)
    ob.instance_type='COLLECTION'
    ob.instance_collection=parts[idx]
    ob.location=(x,y,z)
    ob.rotation_euler.z=yaw
    ob.scale=(scale,)*3
f.group=s.collection
ground=f.finish('Studio','414b57',.05)
f.piece(ground,(0,0,-.115),(60,60,.2),bevel=0)
camera.data.ortho_scale=12.6
camera.location=(10,-22,11)
camera.rotation_euler=(f.Vector((0,0,1.08))-camera.location).to_track_quat('-Z','Y').to_euler()
s.render.resolution_x=1600
s.render.resolution_y=800
s.render.filepath=str(out/'build/armor-study.png')
bpy.ops.render.render(write_still=True)
