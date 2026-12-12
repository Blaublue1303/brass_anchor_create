import json, sys
from render import *
M = lambda n: json.load(open('models/block/'+n+'.json'))
def render_state(active, yaw, angle=0, size=520, ss=2):
    c = Canvas(size*ss, size*ss)
    faces = elements_world(M('brass_anchor' if active else 'brass_anchor_off'))
    faces += elements_world(M('brass_anchor_drum'), drum_xform(angle))
    draw(c, faces, size*ss/2, size*ss/2+10*ss, size*ss/30, yaw=yaw)
    return to_image(c, ss)
if __name__ == '__main__':
    bg = Image.new('RGBA', (1560, 520), (26,24,36,255))
    for i,(a,y) in enumerate([(True,225),(True,135),(False,225)]):
        im = render_state(a, y)
        bg.alpha_composite(im, (i*520, 0))
    bg.save(sys.argv[1] if len(sys.argv)>1 else 'preview.png')
