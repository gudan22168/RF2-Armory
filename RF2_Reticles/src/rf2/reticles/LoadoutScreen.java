package rf2.reticles;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import rf2.reticles.FieldKit.Kind;
import static rf2.reticles.FieldPanel.*;

/** Release leaves the selector open. Track row identity across folds and inventory updates. */
final class LoadoutScreen extends Screen {
    private enum Row {
        FRAG(Kind.FRAG,"frag_grenade"), FIRE(Kind.FIRE,"fire_grenade"), SHOCK(Kind.SHOCK,"shock_grenade"),
        PACKS(null,"packs"), TIMER(Kind.PACK,"timed"), CONTACT(Kind.CONTACT,"contact"),
        SPIDERS(null,"spider"), HUNTER(Kind.SPIDER,"hunter"), DUEL(Kind.DUEL,"duel");
        final Kind kind;final String label;
        Row(Kind kind,String label){this.kind=kind;this.label=label;}
        Row parent(){return kind==null?null:kind.pack()?PACKS:kind.spider()?SPIDERS:null;}
        boolean open(){return this==PACKS?packs:spiders;}
    }
    private static final Row[] ORDER=Row.values();
    private static boolean packs=true,spiders=true;
    private final List<Row> rows=new ArrayList<>(9);
    private final int[] counts=new int[FieldKit.TYPES_IN_ORDER.length];
    private final Kind equipped;
    private Row focus;
    private int stock=-1,scroll,mouseX=Integer.MIN_VALUE,mouseY=Integer.MIN_VALUE;
    private boolean lost,closed;
    LoadoutScreen(Kind current){
        super(Component.m_237115_("screen.rf2_reticles.loadout"));equipped=current;
    }
    private int count(Kind k){return counts[k.ordinal()];}
    private int variants(Row group){
        int n=0;
        for(var r:ORDER)if(r.parent()==group && count(r.kind)>0)n++;
        return n;
    }
    private boolean refresh(){
        var p=f_96541_.f_91074_;
        if(!FieldClient.canMount(p))return false;
        int mask=0;
        for(Kind k:FieldKit.TYPES_IN_ORDER){
            counts[k.ordinal()]=FieldClient.amount(p,k);
            if(count(k)>0)mask|=1<<k.ordinal();
        }
        if(mask==0)return false;
        if(stock!=mask){
            boolean first=stock==-1;stock=mask;
            rebuild();
            if(first){
                for(var r:ORDER)if(r.kind==equipped && count(equipped)>0)focus=rows.contains(r)?r:r.parent();
                if(focus==null)focus=rows.get(0);
            }else{
                // The same screen coordinate can now refer to a different item.
                lost=true;
                if(!rows.contains(focus))focus=null;
            }
            reveal();
        }
        return true;
    }
    private void rebuild(){
        rows.clear();
        for(var r:ORDER)if(r.kind==null?variants(r)>0:count(r.kind)>0 && (r.parent()==null || r.parent().open()))rows.add(r);
        scroll=Math.max(0,Math.min(scroll,rows.size()-capacity()));
    }
    @Override protected void m_7856_(){super.m_7856_();if(refresh())reveal();}
    @Override public void m_86600_(){if(!refresh())m_7379_();}
    @Override public boolean m_7043_(){return false;}
    @Override public void m_7379_(){
        if(closed)return;
        closed=true;
        FieldClient.endSelection();
        f_96541_.m_91152_(null);
    }
    private static final int HEADER=29,INSET=7,FOOT=6;
    private static final int CANVAS=0xee181818,HOT=0xff444444,LIT=0xff204844,LEAF=0xff222222;
    private int width(){return Math.min(f_96543_-20,218);}
    private int left(){return (f_96543_-width())/2;}
    private int step(){return Math.max(19,Math.min(25,(f_96544_-HEADER-FOOT-12)/ORDER.length));}
    private int capacity(){return Math.max(1,(f_96544_-HEADER-FOOT-12)/step());}
    private int height(){return HEADER+FOOT+step()*Math.min(capacity(),rows.size());}
    // Keep the header and items above a group stationary as it expands or collapses.
    private int top(){
        int n=stock==-1?0:Integer.bitCount(stock);
        if(variants(Row.PACKS)>0)n++;
        if(variants(Row.SPIDERS)>0)n++;
        return (f_96544_-HEADER-FOOT-step()*Math.min(capacity(),n))/2;
    }
    private boolean closeAt(double x,double y){return over(x,y,left()+width()-26,top()+3,22,21);}
    private void reveal(){
        int i=rows.indexOf(focus);
        if(i>=0)scroll=Math.max(0,Math.min(i,Math.max(scroll,i-capacity()+1)));
        scroll=Math.min(scroll,Math.max(0,rows.size()-capacity()));
    }
    private Row at(double x,double y){
        int i=(int)(y-top()-HEADER)/step()+scroll;
        if(y<top()+HEADER || i>=Math.min(rows.size(),scroll+capacity()))return null;
        return x>=left()+INSET && x<left()+width()-INSET?rows.get(i):null;
    }
    private void shift(int by){
        if(!refresh()){m_7379_();return;}
        int i=rows.indexOf(focus);
        focus=rows.get(i<0?(by<0?rows.size()-1:0):Math.floorMod(i+by,rows.size()));
        lost=false;reveal();
    }
    private void toggle(Row group){
        if(group==Row.PACKS)packs=!packs;else spiders=!spiders;
        focus=group;lost=false;rebuild();reveal();
    }
    private void select(){
        if(closed || !refresh()){m_7379_();return;}
        if(lost || focus==null || !rows.contains(focus))return;
        if(focus.kind==null){toggle(focus);return;}
        var player=f_96541_.f_91074_;
        Kind k=focus.kind;
        if(count(k)==0)return;
        if(!k.id.equals(FieldKit.EQUIPPED.get())){
            FieldKit.EQUIPPED.set(k.id);FieldKit.EQUIPPED.save();
        }
        player.m_5496_(FieldKit.SWITCH.get(),.48f,1);
        player.m_5661_(Component.m_237110_("message.rf2_reticles.selected",k.title()),true);
        m_7379_();
    }
    @Override public boolean m_6050_(double x,double y,double d){
        if(d!=0)shift(d<0?1:-1);
        return true;
    }
    @Override public boolean m_6375_(double x,double y,int button){
        if(button!=0)return true;
        if(!refresh()){m_7379_();return true;}
        if(closeAt(x,y)){m_7379_();return true;}
        var hit=at(x,y);
        if(hit==null)return true;
        focus=hit;
        if(lost){lost=false;return true;}
        select();return true;
    }
    @Override public boolean m_7933_(int key,int scan,int mods){
        if(key==GLFW.GLFW_KEY_ESCAPE){m_7379_();return true;}
        if(FieldClient.CAST.m_90832_(key,scan))return true;
        if(!refresh()){m_7379_();return true;}
        switch(key){
            case GLFW.GLFW_KEY_UP,GLFW.GLFW_KEY_W -> shift(-1);
            case GLFW.GLFW_KEY_DOWN,GLFW.GLFW_KEY_S -> shift(1);
            case GLFW.GLFW_KEY_TAB -> shift((mods&GLFW.GLFW_MOD_SHIFT)==0?1:-1);
            case GLFW.GLFW_KEY_LEFT,GLFW.GLFW_KEY_A -> {
                if(focus!=null && focus.parent()!=null){focus=focus.parent();lost=false;reveal();}
                else if(focus!=null && focus.kind==null && focus.open())toggle(focus);
            }
            case GLFW.GLFW_KEY_RIGHT,GLFW.GLFW_KEY_D -> {
                if(focus!=null && focus.kind==null){if(!focus.open())toggle(focus);else shift(1);}
            }
            case GLFW.GLFW_KEY_ENTER,GLFW.GLFW_KEY_KP_ENTER,GLFW.GLFW_KEY_SPACE -> select();
            default -> {return super.m_7933_(key,scan,mods);}
        }
        return true;
    }
    @Override public boolean m_7920_(int key,int scan,int mods){
        return FieldClient.CAST.m_90832_(key,scan) || super.m_7920_(key,scan,mods);
    }
    @Override public boolean m_6348_(double x,double y,int button){
        return FieldClient.CAST.m_90830_(button) || super.m_6348_(x,y,button);
    }
    private static void marker(GuiGraphics g,int x,int y,boolean open,int color){
        for(int i=0;i<4;i++){
            if(open){
                box(g,x+i-4,y+i-2,2,1,color);box(g,x+2-i,y+i-2,2,1,color);
            }else{
                box(g,x+i-2,y+i-4,1,2,color);box(g,x+i-2,y+2-i,1,2,color);
            }
        }
    }
    private static void check(GuiGraphics g,int x,int y){
        var d=new FieldDial(g);
        d.quad(x-5,y,x-2,y+3,x-1,y+2,x-4,y-1,ACCENT);
        d.quad(x-2,y+3,x+4,y-3,x+3,y-4,x-3,y+2,ACCENT);
        d.finish();
    }
    private void header(GuiGraphics g,int l,int t,int w,int h,boolean close){
        box(g,l+2,t+3,w,h,0x55000000);
        box(g,l,t,w,h,CANVAS);
        box(g,l,t,w,1,0xff696969);
        box(g,l+INSET,t+25,w-2*INSET,1,0xff454545);
        var d=new FieldDial(g);
        d.mark(l+11,t+8,10,ALERT);
        d.finish();
        text(g,tr("loadout"),l+29,t+9,w-61,PAPER);
        int end=l+w-15;
        if(close)box(g,end-8,t+5,16,16,0xff474747);
        for(int j=-3;j<=3;j++){
            box(g,end+j,t+13+j,1,1,close?PAPER:MUTED);
            box(g,end+j,t+13-j,1,1,close?PAPER:MUTED);
        }
    }
    private void category(GuiGraphics g,Row r,int x,int cy,int w,boolean hot){
        boolean open=r.open();
        marker(g,x+13,cy,open,hot?PAPER:MUTED);
        Row folded=null;
        if(!open)for(var entry:ORDER)if(entry.kind==equipped && entry.parent()==r && count(equipped)>0)folded=entry;
        String name=tr(r.label);
        int space=w-(folded==null?35:113);
        int end=x+25+Math.min(space,f_96547_.m_92895_(name));
        text(g,name,x+25,cy-4,space,hot?PAPER:MUTED);
        if(folded!=null){
            glyph(g,equipped,x+w-73,cy-8);
            check(g,x+w-47,cy);
            right(g,"× "+count(equipped),x+w-9,cy-4,34,ACCENT);
        }else if(end+17<x+w)box(g,end+8,cy,w+x-end-16,1,hot?RULE:0xff444444);
    }
    private void item(GuiGraphics g,Row r,int x,int cy,int w,boolean active){
        glyph(g,r.kind,x+6,cy-8);
        text(g,tr(r.label),x+29,cy-4,w-87,active?ACCENT:PAPER);
        if(active)check(g,x+w-48,cy);
        right(g,"× "+count(r.kind),x+w-9,cy-4,33,active?ACCENT:PAPER);
    }
    @Override public void m_88315_(GuiGraphics g,int mx,int my,float partial){
        if(closed || rows.isEmpty())return;
        if(mouseX!=mx || mouseY!=my){
            var hit=at(mx,my);
            if(mouseX!=Integer.MIN_VALUE && hit!=null){focus=hit;lost=false;}
            mouseX=mx;mouseY=my;
        }
        int w=width(),l=left(),t=top(),h=height(),step=step(),end=Math.min(rows.size(),scroll+capacity());
        g.m_280024_(0,0,f_96543_,f_96544_,0x3d080808,0x83080808);
        header(g,l,t,w,h,closeAt(mx,my));
        for(int i=scroll;i<end;i++){
            Row r=rows.get(i);
            boolean group=r.kind==null,active=r.kind==equipped && !group,hot=r==focus && !lost;
            int inset=r.parent()==null?0:16;
            int x=l+INSET+inset,y=t+HEADER+(i-scroll)*step,bw=w-2*INSET-inset;
            if(inset>0)box(g,l+INSET+12,y,1,step,0xff454545);
            if(active || hot || !group){
                int base=active?(hot?0xff275951:LIT):hot?HOT:LEAF;
                box(g,x,y+1,bw,step-2,base);
                if(hot || active && inset==0)box(g,x,y+1,2,step-2,active?ACCENT:PAPER);
            }
            if(group)category(g,r,x,y+step/2,bw,hot);
            else item(g,r,x,y+step/2,bw,active);
        }
        if(rows.size()>capacity())
            box(g,l+w-4,t+HEADER+scroll*capacity()*step/rows.size(),1,capacity()*capacity()*step/rows.size(),ACCENT);
    }
}
