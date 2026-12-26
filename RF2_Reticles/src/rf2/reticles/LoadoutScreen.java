package rf2.reticles;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import org.lwjgl.glfw.GLFW;
import rf2.reticles.FieldKit.Kind;

/** Hold one remappable key, move towards a slot or scroll, release to equip.
 * Dismissing this screen never sends a throw packet. */
final class LoadoutScreen extends Screen {
    // Clockwise from north. Keep the four original cardinal shortcuts.
    private static final int[] ORDER={0,1,5,2,4,3},SECTOR={0,1,3,5,4,2};
    private static final int[] X={0,1,1,0,-1,-1},Y={-2,-1,1,2,1,-1};
    private final int equipped;
    private int selected;
    private int stockTick=Integer.MIN_VALUE,visible;
    private boolean lostSelection;
    private final int[] quantities=new int[ORDER.length];
    private final ItemStack[] icons=new ItemStack[ORDER.length];
    private int lastX=Integer.MIN_VALUE,lastY=Integer.MIN_VALUE;
    private boolean committed;
    LoadoutScreen(Kind equipped){
        super(Component.m_237115_("screen.rf2_reticles.loadout"));
        this.equipped=selected=equipped.ordinal();
    }
    // Keep the clock positions stable when stock changes. Empty sectors do
    // not draw, respond to shortcuts, or receive mouse/scroll focus.
    private boolean refresh(boolean force){
        var p=f_96541_.f_91074_;
        if(!FieldClient.canMount(p))return false;
        if(!force && stockTick==p.f_19797_)return visible!=0;
        boolean first=stockTick==Integer.MIN_VALUE;
        stockTick=p.f_19797_;
        visible=0;
        for(int n:ORDER){
            var kind=FieldKit.TYPES_IN_ORDER[n];
            quantities[n]=FieldClient.amount(p,kind);
            if(quantities[n]>0){
                visible|=1<<SECTOR[n];
                if(icons[n]==null)icons[n]=new ItemStack(kind.item());
            }
        }
        if(visible==0)return false;
        if(quantities[selected]<=0){
            selected=ORDER[Integer.numberOfTrailingZeros(visible)];
            // No silent reassignment if the selected stack vanishes under
            // the cursor. Require a fresh gesture to commit another choice.
            lostSelection=!first;
        }
        return true;
    }
    private void choose(int index){
        if(quantities[index]>0){selected=index;lostSelection=false;}
    }
    private void cycle(int by){
        if(!refresh(true))return;
        for(int step=1;step<=ORDER.length;step++){
            int s=Math.floorMod(SECTOR[selected]+by*step,ORDER.length);
            if((visible & 1<<s)!=0){choose(ORDER[s]);return;}
        }
    }
    @Override protected void m_7856_(){
        super.m_7856_();
        refresh(true);
    }
    @Override public void m_86600_(){
        if(!refresh(true))f_96541_.m_91152_(null);
    }
    private int radiusX(){return Math.min(137,f_96543_/2-half()-9);}
    private int radiusY(){return Math.max(45,Math.min(81,f_96544_/2-66));}
    private int half(){return Math.min(61,Math.max(45,(f_96543_-38)/6));}
    private int screenY(){return Math.min(f_96544_/2,f_96544_-66-radiusY());}
    private int slotX(int sector){return f_96543_/2+X[sector]*radiusX();}
    private int slotY(int sector){return screenY()+Y[sector]*radiusY()/2;}
    private void confirm(){
        if(committed)return;
        committed=true;
        var player=f_96541_.f_91074_;
        if(refresh(true) && !lostSelection){
            Kind k=FieldKit.TYPES_IN_ORDER[selected];
            if(!k.id.equals(FieldKit.EQUIPPED.get())){
                FieldKit.EQUIPPED.set(k.id);
                FieldKit.EQUIPPED.save();
            }
            player.m_5496_(FieldKit.SWITCH.get(),.53f,1);
            player.m_5661_(Component.m_237110_("message.rf2_reticles.selected",k.title()),true);
        }
        f_96541_.m_91152_(null);
    }
    @Override public boolean m_7043_(){return false;}
    @Override public boolean m_6050_(double x,double y,double d){
        if(d!=0)cycle(d<0?1:-1);
        return true;
    }
    @Override public boolean m_7933_(int key,int scan,int mods){
        if(key==GLFW.GLFW_KEY_ESCAPE){f_96541_.m_91152_(null);return true;}
        if(FieldClient.CAST.m_90832_(key,scan))return true;
        if(!refresh(true)){f_96541_.m_91152_(null);return true;}
        switch(key){
            case GLFW.GLFW_KEY_UP,GLFW.GLFW_KEY_W -> choose(0);
            case GLFW.GLFW_KEY_D -> choose(1);
            case GLFW.GLFW_KEY_RIGHT -> cycle(1);
            case GLFW.GLFW_KEY_LEFT -> cycle(-1);
            case GLFW.GLFW_KEY_TAB -> cycle((mods&GLFW.GLFW_MOD_SHIFT)==0?1:-1);
            case GLFW.GLFW_KEY_DOWN,GLFW.GLFW_KEY_S -> choose(2);
            case GLFW.GLFW_KEY_A -> choose(3);
            case GLFW.GLFW_KEY_ENTER,GLFW.GLFW_KEY_KP_ENTER -> confirm();
            default -> {return super.m_7933_(key,scan,mods);}
        }
        return true;
    }
    @Override public boolean m_7920_(int key,int scan,int mods){
        if(FieldClient.CAST.m_90832_(key,scan)){confirm();return true;}
        return super.m_7920_(key,scan,mods);
    }
    @Override public boolean m_6348_(double x,double y,int button){
        if(FieldClient.CAST.m_90830_(button)){confirm();return true;}
        return super.m_6348_(x,y,button);
    }
    private boolean point(int x,int y){
        double dx=x-f_96543_/2,dy=y-screenY();
        if(dx*dx+dy*dy<144)return false;
        for(int i=0;i<ORDER.length;i++){
            if((visible & 1<<i)==0)continue;
            if(Math.abs(x-slotX(i))<half()+2 && Math.abs(y-slotY(i))<=18){
                choose(ORDER[i]);return true;
            }
        }
        double angle=Math.atan2(dx*.866/radiusX(),-dy/radiusY());
        int sector=Math.floorMod((int)Math.round(angle*3/Math.PI),ORDER.length);
        if((visible & 1<<sector)==0)return false;
        choose(ORDER[sector]);return true;
    }
    @Override public boolean m_6375_(double x,double y,int button){
        if(FieldClient.CAST.m_90830_(button))return true;
        if(button!=0)return super.m_6375_(x,y,button);
        if(refresh(true) && point((int)x,(int)y))confirm();
        return true;
    }
    private void center(GuiGraphics g,String text,int x,int y,int color) {
        FieldClient.fitted(g,text,x,y,Math.min(f_96543_-16,230),color,true);
    }
    private static String tr(String key){return Component.m_237115_("screen.rf2_reticles."+key).getString();}
    private void panels(GuiGraphics g,int cx,int cy,int sy){
        var f=new FieldDial(g);
        int half=half();
        int title=Math.min(94,Math.max(56,f_96547_.m_92895_(tr("loadout"))/2+27));
        f.plate(cx-title-3,sy-5,cx+title-3,sy+12,6,FieldDial.EDGE,0xf3292422,0xf4100c0d);
        f.mark(cx-title+6,sy-2,11,0xffe84f3b);
        f.mark(cx+title-16,sy-2,11,0xffe84f3b);
        f.bar(cx-title-38,sy+3,cx-title-4,sy+4,0,FieldDial.EDGE);
        f.bar(cx+title+4,sy+3,cx+title+38,sy+4,0,FieldDial.EDGE);
        f.sight(cx,cy,SECTOR[selected],FieldKit.TYPES_IN_ORDER[selected].color,visible);
        for(int i=0;i<ORDER.length;i++){
            if((visible & 1<<i)==0)continue;
            int n=ORDER[i];
            int x=slotX(i),y=slotY(i);
            int h=i==SECTOR[selected]?18:17;
            boolean active=selected==n;
            int l=x-half,r=x+half;
            int slope=X[i]==1?-9:9;
            int offset=-slope/2;
            int mark=FieldKit.TYPES_IN_ORDER[n].color;
            f.plate(l+offset,y-h,r+offset,y+h,slope,
                active?FieldDial.GOLD:FieldDial.EDGE,
                active?0xfa584225:0xf0202325,active?0xf5161009:0xeb040509);
            f.bar(l+offset+2,y-h+2,l+offset+5,y+h-2,slope*.89f,mark);
            if(active){
                f.bar(l+offset+1,y+h-2,r+offset-1,y+h,0,FieldDial.GOLD);
                f.bar(l-offset+2,y-h,r-offset-2,y-h+1,0,FieldDial.GOLD);
            }
            if(equipped==n)f.mark(r-offset-13,y-h-3,7,0xfffa6248);
        }
        f.finish();
    }
    private void contents(GuiGraphics g,int i){
        int n=ORDER[i],x=slotX(i),y=slotY(i),l=x-half(),r=x+half();
        Kind k=FieldKit.TYPES_IN_ORDER[n];
        boolean active=selected==n;
        int qty=quantities[n];
        var pose=g.m_280168_();pose.m_85836_();
        try{
            float size=active?26:23;
            pose.m_252880_(l+20-size/2,y-size/2,0);
            pose.m_85841_(size/16,size/16,1);
            g.m_280480_(icons[n],0,0);
        }finally{pose.m_85849_();}
        String name=k.spider()?tr("spider"):k.title().getString();
        int left=l+35,right=r-7,space=right-left;
        if(!k.spider() && f_96547_.m_92895_(name)>space*1.22f)name=tr(k.id);
        FieldClient.fitted(g,name,left,y-11,space,active?FieldDial.GOLD:FieldDial.WHITE,false);
        String value="×"+qty;
        int w=f_96547_.m_92895_(value);
        if(k.spider()){
            FieldClient.fitted(g,tr(k==Kind.SPIDER?"hunter":"duel"),left,y+2,space-w-2,k.color,false);
        }
        g.m_280488_(f_96547_,value,k.spider()?right-w:left,y+2,
                active?FieldDial.GOLD:0xffd9d8c7);
    }
    @Override public void m_88315_(GuiGraphics g,int mouseX,int mouseY,float partial){
        if(!refresh(false)){f_96541_.m_91152_(null);return;}
        if(mouseX!=lastX || mouseY!=lastY){
            if(lastX!=Integer.MIN_VALUE)point(mouseX,mouseY);
            lastX=mouseX;lastY=mouseY;
        }
        int cx=f_96543_/2,cy=screenY(),sy=Math.max(6,cy-radiusY()-55);
        g.m_280024_(0,0,f_96543_,f_96544_,0xae100f0e,0x89090a0c);
        panels(g,cx,cy,sy);
        FieldClient.fitted(g,tr("loadout"),cx,sy,135,FieldDial.WHITE,true);
        FieldClient.fitted(g,tr("controls"),cx,sy+19,f_96543_-14,0xffeeeae0,true);
        for(int i=0;i<ORDER.length;i++)if((visible & 1<<i)!=0)contents(g,i);
        FieldClient.fitted(g,FieldClient.CAST.m_90863_().getString(),cx,cy-4,25,FieldDial.WHITE,true);
        var kind=FieldKit.TYPES_IN_ORDER[selected];
        if(kind.spider() && cy+radiusY()+35<=f_96544_-49){
            center(g,tr(kind==Kind.SPIDER?"hunt_targets":"duel_targets"),cx,cy+radiusY()+24,kind.color);
        }
    }
}
