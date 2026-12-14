from preview import *
from PIL import ImageDraw
def bg(w,h,grid=40):
    im = Image.new('RGBA',(w,h),(28,24,22,255)); d = ImageDraw.Draw(im)
    for x in range(0,w,grid): d.line([(x,0),(x,h)],fill=(52,40,30,255))
    for y in range(0,h,grid): d.line([(0,y),(w,y)],fill=(52,40,30,255))
    return im
L = bg(400,400)
L.alpha_composite(render_state(True,225,angle=0,size=440,ss=3).crop((20,30,420,430)))
L.save('logo.png')
L.resize((128,128),Image.LANCZOS).save('logo128.png')
P = bg(1040,520)
P.alpha_composite(render_state(True,225,angle=0,size=520,ss=3),(0,0))
P.alpha_composite(render_state(False,225,angle=0,size=520,ss=3),(520,0))
P.save('model-preview.png')
