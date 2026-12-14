import math, sys
from PIL import Image
from textures import *   # Palette & Helfer (schreibt Blocktexturen erneut, harmlos)
def ratchet_item(incomplete=False):
    im = img()
    cx, cy = 7.0, 8.0
    for y in range(16):
        for x in range(16):
            dx, dy = x-cx, y-cy
            d = (dx*dx+dy*dy)**.5
            a = (math.atan2(dy,dx)/(2*math.pi)*8) % 1.0
            rim = 4.3 + (2.4*(1-a)**1.5 if not incomplete else 0.6)   # Saegezaehne
            if d <= rim:
                c = B3
                if d > rim-1.0: c = B1 if dy > 0 else B4
                if d < 3.0: c = B2
                if 1.3 < d < 2.2: c = DARKB
                if d <= 1.3: c = I2
                px(im,x,y,c)
    # Umriss
    out = im.copy()
    for y in range(16):
        for x in range(16):
            if im.getpixel((x,y))[3]==0:
                for ox,oy in ((1,0),(-1,0),(0,1),(0,-1)):
                    if 0<=x+ox<16 and 0<=y+oy<16 and im.getpixel((x+ox,y+oy))[3]>0:
                        out.putpixel((x,y),EDGE); break
    im = out
    if not incomplete:
        # Sperrklinke (Eisen) oben rechts, greift in die Zaehne
        for (x,y) in [(14,0),(14,1),(13,2),(12,3),(11,3)]:
            px(im,x,y,I3); px(im,x+1,y,I1); px(im,x,y+1,I2)
        px(im,14,0,I4)
        # Kettenglied unten rechts
        for (x,y) in [(12,11),(13,11),(11,12),(14,12),(11,13),(14,13),(12,14),(13,14)]: px(im,x,y,I3)
        for (x,y) in [(13,12),(12,13)]: px(im,x,y,I0)
        px(im,12,11,I4)
    return im
ratchet_item().save('tex/item/ratchet_mechanism.png')
ratchet_item(True).save('tex/item/incomplete_ratchet_mechanism.png')
o=Image.new('RGBA',(340,160),(40,40,50,255))
o.alpha_composite(Image.open('tex/item/ratchet_mechanism.png').resize((160,160),Image.NEAREST),(0,0))
o.alpha_composite(Image.open('tex/item/incomplete_ratchet_mechanism.png').resize((160,160),Image.NEAREST),(180,0))
o.save('items_sheet.png')
