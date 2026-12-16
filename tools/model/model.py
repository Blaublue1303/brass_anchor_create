# Baut die Block-/Item-Modelle der Ankerwinde als JSON
import json, sys, copy
def box(name, f, t, tex, uv=None, faces=('north','south','east','west','up','down'), rot=None, cull=None, frot=None):
    e = {"name": name, "from": list(f), "to": list(t), "faces": {}}
    for d in faces:
        tx = tex[d] if isinstance(tex, dict) else tex
        if tx is None: continue
        fc = {"texture": tx}
        if uv and d in uv: fc["uv"] = uv[d]
        if cull and d in cull: fc["cullface"] = d
        if frot and d in frot: fc["rotation"] = frot[d]
        e["faces"][d] = fc
    if rot: e["rotation"] = rot
    return e

def auto_uv(f, t, d):
    x0,y0,z0 = f; x1,y1,z1 = t
    return {'north':[16-x1,16-y1,16-x0,16-y0],'south':[x0,16-y1,x1,16-y0],
            'east':[16-z1,16-y1,16-z0,16-y0],'west':[z0,16-y1,z1,16-y0],
            'up':[x0,z0,x1,z1],'down':[x0,16-z1,x1,16-z0]}[d]

AX = (8, 12, 8)   # Wellenachse (entlang X)

def static_parts(active):
    els = []
    # Gehaeuse 16x10x16
    side = {d: "#housing" for d in ('south','east','west')}; side['north'] = "#front"
    side['up'] = "#deck"; side['down'] = "#housing"
    els.append(box("housing", (0,0,0), (16,10,16), side,
        uv={'north':[0,6,16,16],'south':[0,6,16,16],'east':[0,6,16,16],'west':[0,6,16,16],'up':[0,0,16,16],'down':[0,0,16,16]},
        cull=('north','south','east','west','down')))
    # Lagerboecke links/rechts
    for x0 in (0.5, 13.5):
        f, t = (x0,10,5), (x0+2,15,11)
        els.append(box("bearing", f, t, "#bearing", uv={
            'east':[5,4.5,11,9.5], 'west':[5,4.5,11,9.5],
            'north':[0,4,2,9],'south':[14,4,16,9],'up':[0,5,2,11],'down':[0,5,2,11]}))
        # Fuss des Lagerbocks
        els.append(box("bearing_foot", (x0-0.5,10,4), (x0+2.5,11,12), "#bearing", uv={
            'east':[4,14,12,15],'west':[4,14,12,15],'north':[0,14,2,15],'south':[0,14,2,15],'up':[0,4,2,12],'down':[0,4,2,12]}))
    # Sperrklinke (Pawl) auf dem rechten Lagerbock, greift ins Sperrrad
    els.append(box("pawl", (11.5,14.5,9.5), (13.5,15.5,12.5), "#parts",
        uv={d:[12,0,14,2] for d in ('north','south','east','west','up','down')},
        rot={"angle": -22.5, "axis": "x", "origin": [12.5,15,12.5]}))
    # Kette vom Trommelrand hinunter ins Klueseloch
    # Zwei gekreuzte Flaechen wie die Vanilla-Kette, um 45 Grad zur Trommel geneigt: sie beginnt im
    # Klueseloch und endet in der Trommel (bis 0.2.0 stand sie senkrecht mit Abstand zur Trommel in der Luft)
    L = 4.4
    chain_rot = {"angle": 45, "axis": "x", "origin": [8,10,3]}
    els.append(box("chain", (6.5,9.5,3), (9.5,9.5+L,3), {"north":"#chain","south":"#chain"},
        uv={'north':[0,0,3,L],'south':[0,0,3,L]}, faces=('north','south'), rot=chain_rot))
    els.append(box("chain", (8,9.5,1.5), (8,9.5+L,4.5), {"east":"#chain","west":"#chain"},
        uv={'east':[3,0,6,L],'west':[3,0,6,L]}, faces=('east','west'), rot=chain_rot))
    # Bremshebel vorne rechts: aktiv = unten (Bremse fest, Anker haelt), aus = oben
    angle = 45 if active else -45
    lever_rot = {"angle": angle, "axis": "x", "origin": [13.5,10,2.5]}
    els.append(box("lever_base", (12,10,1.5), (15,11,3.5), "#parts",
        uv={d:[12,0,15,2] for d in ('north','south','east','west','up','down')}))
    els.append(box("lever", (13,10.5,2), (14,16,3), "#parts",
        uv={'north':[0,0,1,6],'south':[1,0,2,6],'east':[2,0,3,6],'west':[0,0,1,6],'up':[1,0,2,1],'down':[1,0,2,1]}, rot=lever_rot))
    els.append(box("lever_grip", (12.5,15,1.5), (14.5,17,3.5), "#parts",
        uv={d:[4,0,6,2] for d in ('north','south','east','west','up','down')}, rot=lever_rot))
    return els

def drum_parts():
    els = []
    cx, cy, cz = AX
    # Welle (Create-Welle, 4x4) ueber die ganze Breite
    els.append(box("shaft", (0,cy-2,cz-2), (16,cy+2,cz+2),
        {'north':"#axis",'south':"#axis",'up':"#axis",'down':"#axis",'east':"#axis_top",'west':"#axis_top"},
        # Creates Wellen-Textur ist ein senkrechter Streifen (u 6..10); die Welle liegt waagerecht,
        # also Streifen nehmen und um 90 Grad drehen (bis 0.2.0 war hier der durchsichtige Teil, die Welle unsichtbar)
        uv={'north':[6,0,10,16],'south':[6,0,10,16],'up':[6,0,10,16],'down':[6,0,10,16],'east':[6,6,10,10],'west':[6,6,10,10]},
        frot={'north':90,'south':90,'up':90,'down':90}))
    # Trommel (Achteck aus 2 Boxen) mit Kettenwicklung
    for i, ang in enumerate((0, 22.5, 45, -22.5)):
        r = 2.6 - 0.02*i
        f, t = (5, cy-r, cz-r), (11, cy+r, cz+r)
        rot = {"angle": ang, "axis": "x", "origin": [cx,cy,cz]} if ang else None
        els.append(box("drum", f, t, {'north':"#drum",'south':"#drum",'up':"#drum",'down':"#drum",'east':None,'west':None},
            uv={d:[5,5,11,11] for d in ('north','south','up','down')}, rot=rot))
    # Flansche / Sperrraeder
    for x0, x1 in ((4,5),(11,12)):
        for i, ang in enumerate((0, 45)):
            r = 3.1 - 0.03*i
            f, t = (x0+0.02*i, cy-r, cz-r), (x1-0.02*i, cy+r, cz+r)
            rot = {"angle": ang, "axis": "x", "origin": [cx,cy,cz]} if ang else None
            els.append(box("ratchet", f, t, {'north':"#flange",'south':"#flange",'up':"#flange",'down':"#flange",'east':"#ratchet",'west':"#ratchet"},
                uv={'north':[0,4,1,12],'south':[0,4,1,12],'up':[0,4,1,12],'down':[0,4,1,12],'east':[5,5,11,11],'west':[5,5,11,11]}, rot=rot))
    return els

TEX = {
    "particle": "create:block/brass_casing",
    "housing": "brassanchor:block/windlass_housing",
    "front": "brassanchor:block/windlass_front",
    "deck": "brassanchor:block/windlass_deck",
    "bearing": "brassanchor:block/windlass_bearing",
    "parts": "brassanchor:block/windlass_parts",
    "chain": "minecraft:block/chain",
}
DTEX = {
    "particle": "create:block/brass_casing",
    "axis": "create:block/axis", "axis_top": "create:block/axis_top",
    "drum": "brassanchor:block/windlass_drum",
    "ratchet": "brassanchor:block/windlass_ratchet",
    "flange": "brassanchor:block/windlass_flange_edge",
}
def model(els, tex, item=False):
    m = {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "textures": tex, "elements": els}
    return m

def write(out):
    import os
    os.makedirs(out+'/block', exist_ok=True); os.makedirs(out+'/item', exist_ok=True)
    json.dump(model(static_parts(True), TEX), open(out+'/block/brass_anchor.json','w'), indent=1)
    json.dump(model(static_parts(False), TEX), open(out+'/block/brass_anchor_off.json','w'), indent=1)
    json.dump(model(drum_parts(), DTEX), open(out+'/block/brass_anchor_drum.json','w'), indent=1)
    t = dict(TEX); t.update(DTEX)
    json.dump(model(static_parts(True)+drum_parts(), t), open(out+'/block/brass_anchor_full.json','w'), indent=1)
if __name__ == '__main__': write(sys.argv[1])
