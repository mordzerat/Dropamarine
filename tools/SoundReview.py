"""Generate a private listening sheet. Game audio stays in the Starsector installation."""
import array
import base64
import json
import re
import subprocess
import sys
from pathlib import Path

root = Path(__file__).resolve().parents[1]
core = Path(sys.argv[1] if len(sys.argv)>1 else r"C:\Program Files (x86)\Fractal Softworks\Starsector") / "starsector-core"
config = json.loads((root / "data/config/sounds.json").read_text())
stock = re.sub(r"#[^\n]*", "", (core / "data/config/sounds.json").read_text(encoding="utf-8-sig"))
weapons = (root / "src/dropamarine/Weapon.java").read_text()
panel = (root / "src/dropamarine/TacticalPanel.java").read_text()

effects = re.findall(r'"dropamarine_(\w+)"', re.search(r'EFFECTS=\{([^}]+)\}', panel)[1])
levels = [float(v.rstrip('f')) for v in re.search(r'LOUD=\{([^}]+)\}', panel)[1].split(',')]
gain = dict(zip(effects, levels, strict=True))
custom = {
    "burst": ("Small explosion", "Light impacts and small blasts", gain["burst"]),
    "blast": ("Heavy explosion", "Heavy impacts and large blasts", gain["blast"]),
    "fuel": ("Fuel explosion", "Fuel tank ignition · boom and rolling flames", gain["fuel"]),
    "collapse": ("Building collapse", "Structure destroyed", gain["collapse"]),
    "liftoff": ("Dropship engines", "Deployment and reinforcements", .6),
    "flame": ("Flamethrower", "Heavy infantry · sustained fire", .6),
}
ui = {
    "ui_button_mouseover": ("Button hover", "Pointer enters a control"),
    "ui_button_pressed": ("Button click", "Selections and confirmations"),
    "ui_button_disabled_pressed": ("Unavailable action", "Invalid order or disabled control"),
    "ui_right_click_command_given": ("Order accepted", "Move, hold, advance or enter"),
    "ui_raid_prepared": ("Deployment alert", "Plays with the dropship engines"),
    "ui_objective_constructed": ("Site secured", "Objective captured"),
    "cr_playership_warning": ("Warning alarm", "Objective lost or morale failing"),
    "cr_playership_critical": ("Defeat alarm", "Invasion lost"),
    "ui_raid_finished": ("End of operation", "Victory or withdrawal"),
}
rows = []
cache = {}

def waveform(path):
    if path not in cache:
        pcm = array.array("h", subprocess.check_output([
            "ffmpeg", "-v", "error", "-xerror", "-i", str(path), "-ac", "1", "-ar", "12000", "-f", "s16le", "-"
        ]))
        step = len(pcm)/96
        peaks = [max(map(abs, pcm[int(i*step):int((i+1)*step)])) for i in range(96)]
        assert max(peaks)>0, path
        cache[path] = (round(len(pcm)/12000, 4), [max(1, round(p*30/max(peaks))) for p in peaks])
    return cache[path]

def add(group, event, title, cue, level):
    if event in config:
        variants = config[event]
    else:
        match = re.search(r'"'+re.escape(event)+r'"\s*:\s*(?:\{\s*"sounds"\s*:\s*)?\[([^\]]+)\]',stock)
        if not match:
            raise ValueError("Unknown sound "+event)
        variants = json.loads("["+match.group(1).strip().rstrip(",")+"]")
    for pos, v in enumerate(variants, 1):
        filename = v["file"]
        path = (root if event in config else core) / filename
        duration, peaks = waveform(path)
        pitch = v.get("pitch",1)
        key = f"{event}/{pos:02}"
        src = "data:audio/ogg;base64," + base64.b64encode(path.read_bytes()).decode() if event in config else path.as_uri()
        rows.append(dict(key=key, group=group, event=event, title=title, cue=cue,
                         variant=f"{pos:02} / {len(variants):02}" if len(variants)>1 else "",
                         file=filename, src=src, pitch=pitch, mix=round(level*v.get("volume",1),4),
                         loop=event in ("dropamarine_flame","high_intensity_laser_loop"),
                         duration=duration, peaks=peaks))

for name, args in custom.items():
    add("Dropamarine", "dropamarine_"+name, *args)
assert set(config)=={r["event"] for r in rows}
assert {r["file"] for r in rows}=={p.relative_to(root).as_posix() for p in (root/"sounds").rglob("*.ogg")}
users = ["Marine","Marine","Marine","Heavy infantry","","Heavy infantry","Tank","Tank","Tank",
         "Assault mech","Assault mech","Assault mech","Heavy mech","Heavy mech","Heavy mech"]
for line in weapons.splitlines():
    if "new Weapon(" not in line:
        continue
    args = line.split("new Weapon(")[1].split(")")[0].replace('"','').split(",")
    index, title, event = int(args[0]), args[1], args[-2]
    if index==4:
        continue
    if index==12:
        event="high_intensity_laser_loop"
    if index==8:
        continue  # Uses the machine gun's same event and gain.
    if index==0:
        title="Machine gun / coaxial gun"
    add("Weapons",event,title,"Marine and tank" if index==0 else users[index],float(args[-1].rstrip("f")))
for event, (name, use) in ui.items():
    add("Interface",event,name,use,.6)
referenced=set(re.findall(r'"((?:ui_|cr_playership_|dropamarine_|high_intensity_laser_loop)[^"]*)"',panel))
assert referenced <= {r["event"] for r in rows}, referenced-{r["event"] for r in rows}
assert len(rows)==len(set(r["key"] for r in rows))
template=(root/"tools/SoundReview.template.html").read_text(encoding="utf8")
output=root/"SoundReview.html"
output.write_text(template.replace("__SOUNDS__",json.dumps(rows,ensure_ascii=False,separators=(",",":"))),encoding="utf8")
print(output, len(rows),"playable entries,",len(cache),"distinct recordings,",len(set(r["event"] for r in rows)),"events")
