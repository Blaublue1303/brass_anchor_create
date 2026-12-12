from preview import *
frames=[]
for i in range(24):
    bg = Image.new('RGBA',(400,400),(26,24,36,255))
    bg.alpha_composite(render_state(True,225,angle=-i*15,size=400,ss=2),(0,0))
    frames.append(bg.convert('P',palette=Image.ADAPTIVE))
frames[0].save('anim.gif',save_all=True,append_images=frames[1:],duration=60,loop=0)
