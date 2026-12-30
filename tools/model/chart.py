# Modell und Texturen des Karten-Ankers: ein Vermessungstisch mit schraeger Karte und drehendem Fernrohr
# (mit KI-Unterstuetzung, Claude von Anthropic). Aufruf aus tools/model: python3 chart.py [vorschau.png]
# Schreibt direkt nach src/main/resources.
import json, sys, copy, random, math
from PIL import Image
RES = '../../src/main/resources/assets/brassanchor/'
H = lambda s: tuple(int(s[i:i+2],16) for i in (0,2,4)) + (255,)
OUTL, EDGE, DARKB = H('592424'), H('724731'), H('9e6947')
B1, B2, B3, B4 = H('cea05a'), H('e4b763'), H('f7cb6c'), H('ffeb8c')
W0, W2, W3, W4 = H('291a0c'), H('3a2411'), H('492f17'), H('5e4220')
PAPER, PAPER2, INK = H('dcc895'), H('c9b27c'), H('6b4a2a')
GREEN, GREEN2, BLUE, BLUE2, RED = H('8da65a'), H('728c46'), H('6f93b5'), H('5a7ea3'), H('b8402c')
rnd = random.Random(2030)

def save(im, name): im.save(RES + 'textures/block/' + name + '.png')

def textures():
    brass = Image.new('RGBA', (16,16), B2)
    for y in range(16):
        for x in range(16):
            brass.putpixel((x,y), rnd.choice([B2,B2,B3]))
    for i in range(16):
        brass.putpixel((i,0), B4); brass.putpixel((0,i), B4); brass.putpixel((i,15), DARKB); brass.putpixel((15,i), DARKB)
    for x,y in ((2,2),(13,2),(2,13),(13,13)):
        brass.putpixel((x,y), B4); brass.putpixel((x+1 if x<8 else x-1,y), DARKB)
    save(brass, 'chart_brass')

    wood = Image.new('RGBA', (16,16))
    for y in range(16):
        for x in range(16):
            wood.putpixel((x,y), W0 if x % 5 == 4 else rnd.choice([W2,W3,W3,W4]))
    save(wood, 'chart_wood')

    # Karte: Papier mit Land, Fluss, Chunk-Raster, gewaehlter Form und Kompassrose
    m = Image.new('RGBA', (16,16))
    for y in range(16):
        for x in range(16):
            c = rnd.choice([PAPER,PAPER,PAPER2])
            if (x-4)**2 + (y-5)**2 < 17 or (x-11)**2 + (y-11)**2 < 10: c = rnd.choice([GREEN,GREEN2])
            river = 9 + round(2*math.sin(y/3.0))
            if x in (river, river+1): c = rnd.choice([BLUE,BLUE2])
            if x % 4 == 0 or y % 4 == 0: c = tuple(int(v*0.85) for v in c[:3]) + (255,)
            m.putpixel((x,y), c)
    for cx, cy in ((1,1),(1,2),(2,2)):                       # gewaehlte Chunks in L-Form
        for x in range(cx*4+1, cx*4+4):
            for y in range(cy*4+1, cy*4+4): m.putpixel((x,y), B3)
    m.putpixel((6,10), RED); m.putpixel((5,10), RED); m.putpixel((6,9), RED)
    for dx, dy in ((0,0),(0,-1),(0,-2),(0,1),(-1,0),(1,0)): m.putpixel((13+dx,3+dy), INK)
    m.putpixel((13,0), RED)
    for i in range(16):
        m.putpixel((i,0), INK); m.putpixel((i,15), INK); m.putpixel((0,i), INK); m.putpixel((15,i), INK)
    save(m, 'chart_table_top')

    glass = Image.new('RGBA', (16,16), EDGE)
    for y in range(1,15):
        for x in range(1,15):
            glass.putpixel((x,y), H('2b3b52') if (x-7.5)**2+(y-7.5)**2 > 12 else H('9fd3e0'))
    save(glass, 'chart_lens')

def box(name, f, t, tex, uv=None, rot=None):
    faces = {}
    x0,y0,z0 = f; x1,y1,z1 = t
    size = {'north':(x1-x0,y1-y0),'south':(x1-x0,y1-y0),'east':(z1-z0,y1-y0),'west':(z1-z0,y1-y0),'up':(x1-x0,z1-z0),'down':(x1-x0,z1-z0)}
    for d,(w,h) in size.items():
        tx = tex.get(d, tex.get('all')) if isinstance(tex, dict) else tex
        faces[d] = {"texture": tx, "uv": (uv or {}).get(d, [0,0,min(16,w),min(16,h)])}
    e = {"name": name, "from": list(f), "to": list(t), "faces": faces}
    if rot: e["rotation"] = rot
    return e

TILT = {"angle": -22.5, "axis": "x", "origin": [8,10,7.5]}   # vorne tief, hinten hoch

def static_parts(active):
    els = [
        box("plinth", (0,0,0), (16,2,16), "#brass"),
        box("base", (2,2,2), (14,4,14), "#wood"),
        box("column", (5,4,6), (11,10,11), "#wood"),
        box("leg_left", (2,4,7), (4,9,9), "#brass"),
        box("leg_right", (12,4,7), (14,9,9), "#brass"),
        box("table", (0,9,1), (16,11,14), {'all':"#wood", 'up':"#map"}, uv={'up':[0,0,16,16]}, rot=TILT),
        box("rim_front", (0,11,1), (16,12,2), "#brass", rot=TILT),
        box("rim_back", (0,11,13), (16,12,14), "#brass", rot=TILT),
        box("rim_left", (0,11,2), (1,11.6,13), "#brass", rot=TILT),
        box("rim_right", (15,11,2), (16,11.6,13), "#brass", rot=TILT),
        box("mast", (7,2,14), (9,16,16), "#brass"),
    ]
    if active:   # Stecknadel mit Faehnchen: steckt nur in der Karte, solange der Anker laedt
        els.append(box("pin", (11,11,5), (11.6,14,5.6), "#brass", rot=TILT))
        els.append(box("flag", (11.6,12.6,5.1), (13.8,14,5.5), "#flag", rot=TILT))
    return els

def sight_parts():
    """Fernrohr auf der Saeule, dreht sich im Spiel um die senkrechte Achse bei (8, 15)."""
    return [
        box("turntable", (6,16,13), (10,17,17), "#brass"),
        box("fork_left", (6,17,14), (7,19.5,16), "#brass"),
        box("fork_right", (9,17,14), (10,19.5,16), "#brass"),
        box("tube", (7,17.5,11), (9,19.5,19), {'all':"#brass"}),
        box("eyepiece", (7.4,17.9,19), (8.6,19.1,20), "#wood"),
        box("objective", (6.6,17.1,9.5), (9.4,19.9,11), {'all':"#brass",'north':"#lens"}, uv={'north':[0,0,16,16]}),
    ]

TEX = {"particle": "create:block/brass_casing", "brass": "brassanchor:block/chart_brass", "wood": "brassanchor:block/chart_wood",
       "map": "brassanchor:block/chart_table_top", "flag": "brassanchor:block/chart_table_flag", "lens": "brassanchor:block/chart_lens"}

def model(els):
    return {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "textures": TEX, "elements": els}

def write():
    textures()
    Image.new('RGBA', (16,16), RED).save(RES + 'textures/block/chart_table_flag.png')
    for name, els in (('block/chart_anchor', static_parts(True)), ('block/chart_anchor_off', static_parts(False)),
                      ('block/chart_anchor_sight', sight_parts()), ('item/chart_anchor', static_parts(True)+sight_parts())):
        json.dump(model(els), open(RES + 'models/' + name + '.json', 'w'), indent=1)

def preview(out):
    import render
    render.TEXDIR = {'brassanchor:block/': RES + 'textures/block/'}
    bg = Image.new('RGBA', (1560, 520), (60,70,60,255))
    for i,(active,yaw) in enumerate(((True,225),(True,135),(False,180))):
        c = render.Canvas(1040, 1040)
        faces = render.elements_world(model(static_parts(active))) + render.elements_world(model(sight_parts()))
        render.draw(c, faces, 520, 580, 1040/32, yaw=yaw)
        bg.alpha_composite(render.to_image(c, 2), (i*520, 0))
    bg.save(out)

if __name__ == '__main__':
    write()
    if len(sys.argv) > 1: preview(sys.argv[1])
