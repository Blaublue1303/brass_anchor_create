# Erzeugt die Pixel-Texturen fuer die Messing-Ankerwinde (16x16, Create-Palette)
import random, sys, os
from PIL import Image
OUT = sys.argv[1] if len(sys.argv)>1 else "tex"
os.makedirs(OUT+'/block', exist_ok=True); os.makedirs(OUT+'/item', exist_ok=True)
H = lambda s: tuple(int(s[i:i+2],16) for i in (0,2,4)) + (255,)
# Create-Messing-Palette
OUTL, EDGE, DARKB = H('592424'), H('724731'), H('9e6947')
B1, B2, B3, B4 = H('cea05a'), H('e4b763'), H('f7cb6c'), H('ffeb8c')
W0, W1, W2, W3, W4 = H('291a0c'), H('301e0e'), H('3a2411'), H('492f17'), H('53381a')
I0, I1, I2, I3, I4 = H('1d1f26'), H('343944'), H('4d5463'), H('6f7889'), H('a3adbd')
T = (0,0,0,0)
rnd = random.Random(1303)

def img(fill=T): return Image.new('RGBA',(16,16),fill)
def px(im,x,y,c):
    if 0<=x<16 and 0<=y<16: im.putpixel((x,y),c)
def rect(im,x0,y0,x1,y1,c):
    for y in range(y0,y1+1):
        for x in range(x0,x1+1): px(im,x,y,c)
def noisy(im,x0,y0,x1,y1,cols):
    for y in range(y0,y1+1):
        for x in range(x0,x1+1): px(im,x,y,rnd.choice(cols))
def rivet(im,x,y):
    px(im,x,y,B4); px(im,x+1,y,B2); px(im,x,y+1,B2); px(im,x+1,y+1,DARKB)

# ---------- Gehaeuse-Seite (Zeilen 6..15 werden benutzt, 10 px hoch)
def housing(front):
    im = img()
    noisy(im,0,0,15,15,[B2,B3])
    y0 = 6
    rect(im,0,y0,15,15,EDGE)
    rect(im,1,y0,14,y0,DARKB)            # Oberkante
    rect(im,1,y0+1,14,y0+1,B4)           # Lichtkante
    for y in range(y0+2,14): px(im,1,y,B4); px(im,14,y,B3)
    rect(im,1,14,14,14,B1)               # Unterkante
    px(im,1,14,B3)
    # Innenfeld wie Brass Casing
    for y in range(y0+2,14):
        for x in range(2,14):
            band = (y-y0-2)%3
            px(im,x,y,[W1,W4,W3][band] if not front else W3)
    if front:
        # Lueftungsschlitze
        for y in (y0+3, y0+5, y0+7):
            rect(im,3,y,12,y,W0)
            rect(im,3,y-1,12,y-1,W4)
        for y in range(y0+2,14): px(im,2,y,W1); px(im,13,y,W1)
    rect(im,0,15,15,15,OUTL); px(im,0,y0,OUTL); px(im,15,y0,OUTL)
    return im

# ---------- Deck (Oberseite des Gehaeuses): Riffelblech mit Klueseloch vorne
def deck():
    im = img()
    rect(im,0,0,15,15,EDGE)
    rect(im,1,1,14,14,B1)
    for y in range(2,14):
        for x in range(2,14):
            c = B2 if (x+y)%2 else B1
            if (x%4==1 and y%4==1) or (x%4==3 and y%4==3): c = B4   # Riffelung
            if (x%4==2 and y%4==1) or (x%4==0 and y%4==3): c = DARKB
            px(im,x,y,c)
    rect(im,1,1,14,1,B4); rect(im,1,1,1,14,B4)
    rect(im,1,14,14,14,DARKB); rect(im,14,1,14,14,DARKB)
    for (x,y) in ((2,2),(12,2),(2,12),(12,12)): rivet(im,x,y)
    # Klueseloch (Kette verschwindet hier im Gehaeuse), vorne = kleine y
    rect(im,6,1,9,4,I2); rect(im,7,2,8,3,I0); px(im,6,1,I3); px(im,9,4,I1)
    return im

# ---------- Lagerbock
def bearing():
    im = img()
    noisy(im,0,0,15,15,[B2,B3,B2])
    rect(im,0,0,15,0,B4); rect(im,0,0,0,15,B4)
    rect(im,0,15,15,15,DARKB); rect(im,15,0,15,15,DARKB)
    # Lagerring um die Welle (Mitte 8,8 auf der Stirnseite)
    rivet(im,1,1); rivet(im,13,1); rivet(im,1,13); rivet(im,13,13)
    return im

# ---------- Trommel mit aufgewickelter Kette
def drum():
    im = img(W1)
    for y in range(16):
        for x in range(16):
            # Kettenglieder: Spalten = Windungen, abwechselnd flach / hochkant
            col = x % 4; row = (y + (x//4)%2*2) % 4
            if col in (0,3): c = W2
            else:
                if row==0: c = I3
                elif row in (1,2): c = I2 if col==1 else I1
                else: c = I4 if col==1 else I3
                if (x//4)%2: c = {I3:I2,I2:I1,I1:I0,I4:I3}[c]
            px(im,x,y,c)
    return im

# ---------- Sperrrad (Stirnseite der Trommelflansche) mit Zaehnen
def ratchet_face():
    im = img()
    for y in range(16):
        for x in range(16):
            d=((x-7.5)**2+(y-7.5)**2)**.5
            c = B2
            if d<4.2: c = B3
            if abs(x-7.5)<1 or abs(y-7.5)<1: c = B4 if d<4.2 else c
            if 1.6<d<2.7: c = DARKB
            if d<=1.6: c = I2
            if d>=5.5: c = B1
            px(im,x,y,c)
    return im
def _old_ratchet_face():
    im = img(T)
    for y in range(16):
        for x in range(16):
            dx, dy = x-7.5, y-7.5
            import math
            d = (dx*dx+dy*dy)**.5
            a = (math.atan2(dy,dx)/(2*math.pi)*12) % 1.0
            rim = 6.4 + (1.4 if a < 0.55 else 0)          # Saegezahn
            if d <= rim+0.6:
                c = B3 if d>4.8 else B2
                if d>rim-0.4: c = DARKB if dy>0 else B4
                if 1.5<d<2.6: c = DARKB
                if d<=1.5: c = I2
                px(im,x,y,c)
    for (x,y) in ((7,3),(12,7),(7,12),(3,7)): px(im,x,y,B4)
    # Ecken sind leer -> fuer Box-Flansche: Ecken messingfarben fuellen
    for y in range(16):
        for x in range(16):
            if im.getpixel((x,y))[3]==0: px(im,x,y,B1)
    return im

def flange_edge():
    im = img()
    for y in range(16):
        for x in range(16):
            px(im,x,y,[B3,B2,B2,B1][y%4])
    return im

# ---------- Kleinteile-Atlas: Hebel (Messingstange), Griff, Sperrklinke
def parts():
    im = img()
    rect(im,0,0,3,15,B2); rect(im,0,0,0,15,B4); rect(im,3,0,3,15,DARKB)      # Stange u 0..4
    rect(im,4,0,7,15,H('7a2a1e')); rect(im,4,0,4,15,H('a8452f')); rect(im,7,0,7,15,H('4a160f'))  # Griff u 4..8
    rect(im,8,0,11,15,I2); rect(im,8,0,8,15,I3); rect(im,11,0,11,15,I1)     # Eisen u 8..12
    rect(im,12,0,15,15,B1); rect(im,12,0,12,15,B3)                           # dunkles Messing u 12..16
    return im

housing(False).save(OUT+'/block/windlass_housing.png')
housing(True).save(OUT+'/block/windlass_front.png')
deck().save(OUT+'/block/windlass_deck.png')
bearing().save(OUT+'/block/windlass_bearing.png')
drum().save(OUT+'/block/windlass_drum.png')
ratchet_face().save(OUT+'/block/windlass_ratchet.png')
flange_edge().save(OUT+'/block/windlass_flange_edge.png')
parts().save(OUT+'/block/windlass_parts.png')
print('ok')
