# 3D-Itemmodelle fuer den Sperrklinken-Mechanismus (mit KI-Unterstuetzung, Claude von Anthropic)
# Aufruf: python3 items3d.py <ausgabeordner>   -> <ordner>/item/ratchet_mechanism.json usw.
import json, math, os, sys
from model import box

CX, CY = 7.5, 8.5
R = 4.6

def wheel():
    els = [box("wheel", (CX - R, CY - R, 7), (CX + R, CY + R, 9), {'north': '#ratchet', 'south': '#ratchet'},
               uv={'north': [16, 0, 0, 16], 'south': [0, 0, 16, 16]}, faces=('north', 'south'))]
    a = R * 0.95; s = a * math.tan(math.radians(22.5))
    for ang in (0, 45):
        rot = {"angle": ang, "axis": "z", "origin": [CX, CY, 8]} if ang else None
        els.append(box("rim", (CX - a, CY - s, 7), (CX + a, CY + s, 9), '#edge', uv=[0, 4, 2, 12], faces=('east', 'west'), rot=rot))
        els.append(box("rim", (CX - s, CY - a, 7), (CX + s, CY + a, 9), '#edge', uv=[0, 4, 2, 12], faces=('up', 'down'), rot=rot))
    # Fuellflaechen knapp hinter den runden Flaechen: Die 16-px-Textur ist am Rand pixelig; wo sie
    # durchsichtig ist, sieht man jetzt die Randfarbe statt durch das Rad (vier Streifen = Achteck des Rands)
    k = 0
    for ang in (0, 45):
        rot = {"angle": ang, "axis": "z", "origin": [CX, CY, 8]} if ang else None
        for (hx, hy) in ((a, s), (s, a)):
            k += 1
            e = 0.01 * k
            els.append(box("fill", (CX - hx, CY - hy, 7 + e), (CX + hx, CY + hy, 7 + e), {'north': '#edge'}, uv={'north': [0, 0, 2, 2]}, faces=('north',), rot=rot))
            els.append(box("fill", (CX - hx, CY - hy, 9 - e), (CX + hx, CY + hy, 9 - e), {'south': '#edge'}, uv={'south': [0, 0, 2, 2]}, faces=('south',), rot=rot))
    # Welle durch die Mitte
    els.append(box("hub", (CX - 1.5, CY - 1.5, 5.5), (CX + 1.5, CY + 1.5, 10.5),
                   {'north': '#axis_top', 'south': '#axis_top', 'east': '#axis', 'west': '#axis', 'up': '#axis', 'down': '#axis'},
                   uv={'north': [6, 6, 9, 9], 'south': [6, 6, 9, 9], 'east': [6, 0, 9, 5], 'west': [6, 0, 9, 5], 'up': [6, 0, 9, 5], 'down': [6, 0, 9, 5]}))
    return els

def teeth():
    els = []
    for ang in (0, 45):
        rot = {"angle": ang, "axis": "z", "origin": [CX, CY, 8]} if ang else None
        for (f, t) in (((CX - 0.75, CY + R - 0.3), (CX + 0.75, CY + R + 1.2)), ((CX - 0.75, CY - R - 1.2), (CX + 0.75, CY - R + 0.3))):
            els.append(box("tooth", (f[0], f[1], 7.1), (t[0], t[1], 8.9), '#edge', uv=[0, 0, 2, 2], rot=rot))
        for (f, t) in (((CX + R - 0.3, CY - 0.75), (CX + R + 1.2, CY + 0.75)), ((CX - R - 1.2, CY - 0.75), (CX - R + 0.3, CY + 0.75))):
            els.append(box("tooth", (f[0], f[1], 7.1), (t[0], t[1], 8.9), '#edge', uv=[0, 0, 2, 2], rot=rot))
    return els

def pawl():
    rot = {"angle": 22.5, "axis": "z", "origin": [13.2, 13.2, 8]}
    return [box("pawl", (8.6, 12.5, 7.4), (13.6, 13.9, 8.6), '#edge', uv=[0, 6, 5, 8], rot=rot),
            box("pawl_pin", (12.4, 12.4, 6.8), (14, 14, 9.2), '#axis_top', uv=[6, 6, 10, 10])]

def chain():
    # Kette laeuft vom Rad nach unten (bis 0.2.0 hing sie frei neben dem Rad in der Luft)
    x = CX + 2.5
    top = CY - math.sqrt(R * R - 2.5 * 2.5) + 0.6
    # zwei gekreuzte Flaechen wie die Vanilla-Kette (Glieder in u 0..3 und 3..6 der Textur)
    return [box("chain", (x - 1.5, 0, 8), (x + 1.5, top, 8), {'north': '#chain', 'south': '#chain'},
                uv={'north': [0, 0, 3, top], 'south': [0, 0, 3, top]}, faces=('north', 'south')),
            box("chain", (x, 0, 6.5), (x, top, 9.5), {'east': '#chain', 'west': '#chain'},
                uv={'east': [3, 0, 6, top], 'west': [3, 0, 6, top]}, faces=('east', 'west'))]

def face_texture(path):
    """Runde Sperrrad-Flaeche (Ecken durchsichtig), damit das Rad im 3D-Item rund aussieht"""
    from PIL import Image
    B = [(92, 58, 18), (138, 90, 30), (201, 147, 46), (224, 176, 80), (247, 220, 134)]
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            d = math.hypot(dx, dy)
            if d > 7.6: continue
            a = (math.atan2(dy, dx) / (2 * math.pi) * 8) % 1.0
            c = B[3] if dx - dy < 0 else B[2]
            if d > 6.6 - 1.2 * a: c = B[1]
            if 4.2 < d < 5.0: c = B[1]
            if d < 2.6: c = B[0]
            if (x + 2 * y) % 7 == 0 and d < 6: c = B[4] if c in (B[2], B[3]) else c
            im.putpixel((x, y), c + (255,))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    im.save(path)

TEX = {"particle": "brassanchor:item/ratchet_face", "ratchet": "brassanchor:item/ratchet_face",
       "edge": "brassanchor:block/windlass_flange_edge", "parts": "brassanchor:block/windlass_parts",
       "axis": "create:block/axis", "axis_top": "create:block/axis_top", "chain": "minecraft:block/chain"}
DISPLAY = {
    "gui": {"rotation": [15, -25, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [1, 1, 1]},
    "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [0.55, 0.55, 0.55]},
    "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
    "fixed": {"rotation": [0, 180, 0], "scale": [1, 1, 1]},
}

def model(els):
    return {"render_type": "minecraft:cutout", "gui_light": "front", "textures": TEX, "display": DISPLAY, "elements": els}

if __name__ == '__main__':
    out = os.path.join(sys.argv[1], 'item'); os.makedirs(out, exist_ok=True)
    face_texture(sys.argv[2] if len(sys.argv) > 2 else 'tex/item/ratchet_face.png')
    json.dump(model(wheel() + teeth() + pawl() + chain()), open(os.path.join(out, 'ratchet_mechanism.json'), 'w'), indent=1)
    json.dump(model(wheel()), open(os.path.join(out, 'incomplete_ratchet_mechanism.json'), 'w'), indent=1)
