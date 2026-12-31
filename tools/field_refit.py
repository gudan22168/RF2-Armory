"""RF2 refit tools. Regenerate client art from the actual hand-authored rig."""
from pathlib import Path
from PIL import Image,ImageDraw
from field_workshop import preview,write
from field_satchel import ASSETS,build as satchel

def part():
    # Small stamped timing cassette with ceramic contacts and recessed glass.
    icon=Image.new('RGBA',(32,32))
    g=ImageDraw.Draw(icon)
    ink='#171921'
    for x in [9,14,19]:
        g.rectangle([x,24,x+3,29],fill=ink)
        g.rectangle([x+1,25,x+2,28],fill='#ce803e')
        g.line((x+1,26,x+1,28),fill='#ffe19b')
    g.polygon([(3,6),(6,3),(23,3),(28,8),(28,22),(24,26),(6,26),(3,23)],fill=ink)
    g.polygon([(4,7),(7,4),(22,4),(26,8),(26,21),(23,24),(7,24),(4,21)],fill='#4e5867')
    g.polygon([(4,7),(7,4),(22,4),(24,6),(8,6),(5,9),(5,20),(4,19)],fill='#a5b6c2')
    g.rectangle((6,7,24,21),fill='#713e22')
    g.rectangle((6,7,24,19),fill='#c8792c')
    g.line((7,7,23,7),fill='#ffbc57')
    g.rectangle((7,9,23,18),fill=ink)
    g.line((8,9,22,9),fill='#0e1016')
    for x in (10,16):
        g.polygon([(x,11),(x+2,11),(x+5,14),(x+2,17),(x,17),(x+3,14)],fill='#7afae1')
        g.line((x,11,x+1,11),fill='#eaffeb')
    for x in [8,20]:g.rectangle((x,22,x+2,22),fill='#a4b1bc')
    for y in (9,13,17):
        g.rectangle((26,y,28,y+2),fill='#292d38')
        g.line((26,y,27,y),fill='#647381')
    icon.save(ASSETS/'textures/item/short_fuse.png',optimize=True)
    write(ASSETS/'models/item/short_fuse.json',
          {'parent':'minecraft:item/generated','textures':{'layer0':'rf2_reticles:item/short_fuse'}})

def module():
    """A range card with an amber bank marker, keyed corners and a contact rail.
    Uses the same one-layer 32 px generated-item convention as the short fuse."""
    icon=Image.new('RGBA',(32,32))
    d=ImageDraw.Draw(icon);ink='#161721'
    d.polygon([(1,8),(6,3),(24,3),(30,9),(30,22),(26,26),(6,26),(1,21)],fill=ink)
    d.rectangle((6,24,24,29),fill=ink)
    for x in (8,11,14,17,20,23):
        d.rectangle((x,26,x+1,28),fill='#b96631')
        d.line((x,26,x,28),fill='#ffcf79')
    d.polygon([(2,9),(7,4),(23,4),(29,10),(29,21),(25,25),(7,25),(2,20)],fill='#414554')
    d.polygon([(2,9),(7,4),(23,4),(26,7),(7,7),(3,11),(3,20),(2,19)],fill='#97a6a9')
    d.polygon([(4,10),(8,6),(23,6),(27,10),(27,20),(24,23),(8,23),(4,19)],fill='#112027')
    d.line([(7,8),(24,8),(26,10)],fill='#274c4a')
    for x,y in [(5,11),(7,13),(9,15),(17,15),(19,13),(21,12),(23,12),(25,13)]:
        d.rectangle((x,y,x+1,y+1),fill='#69ffe0')
    d.polygon([(13,14),(17,18),(13,22),(9,18)],fill='#ffa321')
    d.line([(10,18),(13,15),(16,18)],fill='#ffebad')
    d.polygon([(13,16),(15,18),(13,20),(11,18)],fill='#54271c')
    for x in (1,27):
        d.rectangle((x,13,x+3,21),fill=ink)
        d.rectangle((x+1,14,x+2,19),fill='#d47c27')
        d.line((x+1,14,x+2,14),fill='#ffce6c')
    d.rectangle((19,20,23,20),fill='#3a8074')
    d.line((8,24,23,24),fill='#66737e')
    icon.save(ASSETS/'textures/item/trajectory_module.png',optimize=True)
    write(ASSETS/'models/item/trajectory_module.json',
          {'parent':'minecraft:item/generated','textures':{'layer0':'rf2_reticles:item/trajectory_module'}})

def bench():
    import field_models
    root=Path(__file__).resolve().parents[1]/'media/refits'
    root.mkdir(exist_ok=True,parents=True)
    model=field_models.nano(True)
    model.trim()
    for fitted,suffix in [(False,'stock'),(True,'short')]:
        preview(model,1024,512,(.79,.37,.66),fitted=fitted).resize(
            (512,256),Image.Resampling.LANCZOS).save(root/('nano_'+suffix+'.png'),optimize=True)

def glyphs():
    # Stable wire order. Separate shapes still work with monochrome display filters.
    atlas=Image.new('RGBA',(128,16))
    for i,ink in enumerate(['#cbed68','#ffaf5d','#79dcff','#ff9678','#84f6c8','#ff7d6e','#d29cf8']):
        tile=Image.new('RGBA',(16,16))
        g=ImageDraw.Draw(tile)
        def line(*p,w=1):g.line(p,fill=ink,width=w)
        if i<=2:
            line(4,4,4,2,6,1,10,1,12,3,14,7,13,7,11,4,5,4)
            if i==0:
                g.ellipse([2,4,12,14],outline=ink)
                line(3,7,11,7);line(3,10,11,10);line(6,5,6,13);line(9,5,9,13)
            else:
                line(5,4,3,6,3,13,5,14,10,14,12,13,12,6,10,4)
                if i==1:g.polygon([(8,5),(10,10),(9,12),(6,12),(5,10)],fill=ink)
                else:g.polygon([(8,5),(5,10),(8,10),(7,13),(11,8),(8,8),(10,5)],fill=ink)
        elif i in [3,6]:
            line(5,1,10,1,14,5,14,10,10,14,5,14,1,10,1,5,5,1)
            if i==3:
                g.ellipse([3,3,12,12],outline=ink)
                line(7,5,7,8,10,10)
            else:
                line(7,3,7,8,w=2);line(4,6,7,9,8,9,11,6,w=1);line(4,11,11,11)
        else:
            for side in [-1,1]:
                m=7 if side==-1 else 8
                for y in [6,10]:
                    line(m+side*3,y,m+side*5,y-2,m+side*7,y)
                    line(m+side*2,y+1,m+side*5,y+1,m+side*6,y+3)
            g.rectangle([5,4,10,11],fill=ink)
            g.rectangle([6,6,9,8],fill='#12191e')
            if i==5:
                line(7,4,7,1,w=2);line(5,2,10,2);line(7,12,7,14,w=2)
            else:
                line(6,7,6,7);line(9,7,9,7)
        atlas.paste(tile,(i*16,0))
    atlas.save(ASSETS/'textures/gui/loadout.png',optimize=True)

def build():
    satchel(True,True)
    part()
    module()
    glyphs()

if __name__=='__main__':build()
