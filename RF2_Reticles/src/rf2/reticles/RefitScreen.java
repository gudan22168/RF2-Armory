package rf2.reticles;

import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.client.gui.GunSmithTableScreen;
import com.tacz.guns.inventory.GunSmithTableMenu;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;
import rf2.reticles.FieldKit.Kind;
import rf2.reticles.Refit.Op;
import rf2.reticles.Refit.Status;
import static rf2.reticles.FieldPanel.box;
import static rf2.reticles.FieldPanel.icon;
import static rf2.reticles.FieldPanel.over;
import static rf2.reticles.FieldPanel.tr;
import static rf2.reticles.WorkbenchGui.*;

/** A Forge layer over the actual TaCZ menu. Escape returns to the same recipe and table. */
@Mod.EventBusSubscriber(modid=FieldKit.MOD,value=Dist.CLIENT)
public final class RefitScreen extends Screen {
    private static final int ENTRY_W=99,ENTRY_H=20;
    private int left,top;
    private boolean drag;
    private float unit=1,magnify=1,turn,tilt;
    private String tip="";
    private ItemStack sample=ItemStack.f_41583_;
    private final ItemStack launcher=com.tacz.guns.api.item.builder.GunItemBuilder.create()
            .setId(APFuse.NANO).setFireMode(FireMode.AUTO).build();
    private static int serial;
    private final GunSmithTableMenu menu;
    private int slot=-1,quantity=1;
    private BatchInput amount;
    private boolean creative;
    private Op op=Op.FIT;
    private Refit.Request request;
    private Refit.Reply reply;
    private ItemStack shown=ItemStack.f_41583_;
    private boolean pending,mountOffered,dirty,showApplied;
    // Prevent a physical double click from applying a fresh quote (including the inverse action).
    private int confirmDelay;
    private String notice="";
    private final ItemStack fuse=new ItemStack(FieldKit.FUSE.get()),guide=new ItemStack(FieldKit.GUIDE.get()),
            panel=new ItemStack(FieldKit.SENSOR.get());
    private record Ingredient(ItemStack item,int unitCost,int have){}
    private final List<Ingredient> ingredients=new ArrayList<>();
    private int limit;
    private enum Control { BACK, LAUNCHER, PACKS, PREV, NEXT, PART, FUSE, GUIDE, MAKE_GUIDE, LESS, AMOUNT, MORE, MAX, CONFIRM, MOUNT, REFRESH, ZOOM_IN, ZOOM_OUT, RESET }
    private record Button(Control id,int x,int y,int w,int h,boolean enabled){}
    private final List<Button> buttons=new ArrayList<>();
    private int mouseX,mouseY;
    private Control focus;
    private RefitScreen(GunSmithTableMenu opened){
        super(Component.m_237115_("screen.rf2_reticles.bench"));menu=opened;
    }
    private static boolean armory(Screen s){
        return s instanceof GunSmithTableScreen g && RefitCore.granted(g.m_6262_());
    }
    private static int ex(Screen s){return Math.max(3,s.f_96543_/2-172);}
    private static int ey(Screen s){return Math.max(2,s.f_96544_/2-115);}
    @SubscribeEvent public static void underlay(ScreenEvent.Render.Pre e){
        // Forge retains the original menu and recipe selection behind this layer.
        if(e.getScreen() instanceof GunSmithTableScreen smith
                && Minecraft.m_91087_().f_91080_ instanceof RefitScreen ui && smith.m_6262_()==ui.menu)e.setCanceled(true);
    }
    @SubscribeEvent public static void entry(ScreenEvent.Render.Post e){
        var s=e.getScreen();
        if(!armory(s) || Minecraft.m_91087_().f_91080_!=s)return;
        var g=e.getGuiGraphics();int x=ex(s),y=ey(s);
        boolean hover=over(e.getMouseX(),e.getMouseY(),x,y,ENTRY_W,ENTRY_H);
        segment(g,x,y,ENTRY_W-19,ENTRY_H,hover);
        type(g,"RF2",x+6,y+6,24,SUB);
        box(g,x+30,y+4,1,12,SEAM);
        mid(g,tr("refit"),x+56,y+6,42,INK);
        piece(g,x+ENTRY_W-18,y,20,hover?182:162,18,20);
    }
    @SubscribeEvent public static void press(ScreenEvent.MouseButtonPressed.Pre e){
        var s=e.getScreen();
        if(e.getButton()!=0 || !armory(s) || Minecraft.m_91087_().f_91080_!=s
                || !over(e.getMouseX(),e.getMouseY(),ex(s),ey(s),ENTRY_W,ENTRY_H))return;
        e.setCanceled(true);
        ForgeHooksClient.pushGuiLayer(Minecraft.m_91087_(),new RefitScreen(((GunSmithTableScreen)s).m_6262_()));
    }
    @Override public boolean m_7043_(){return false;}
    @Override public void m_7379_(){
        if(f_96541_.f_91080_!=this)return;
        ForgeHooksClient.popGuiLayer(f_96541_);
        if(dirty && f_96541_.f_91080_ instanceof GunSmithTableScreen parent && parent.m_6262_()==menu)
            parent.updateIngredientCount();
    }
    @Override protected void m_7856_(){
        if(amount==null)amount=new BatchInput(f_96547_);
        if(request==null){
            var p=f_96541_.f_91074_;
            if(p==null)return;
            slot=p.m_150109_().f_35977_;
            if(guns(p).isEmpty() && FieldClient.amount(p,Kind.PACK)>0)op=Op.CONVERT;
            preview();
        }
    }
    @Override public void m_86600_(){
        var p=f_96541_.f_91074_;
        if(p==null || p.f_36096_!=menu || !p.m_6084_() || !RefitCore.granted(menu)){m_7379_();return;}
        if(amount!=null)amount.tick();
        if(confirmDelay>0)confirmDelay--;
        if(!pending && creative!=p.m_7500_())preview();
    }
    private static List<Integer> guns(Player p){
        List<Integer> slots=new ArrayList<>();
        for(int i=0;i<=40;i++)if(Refit.validSlot(i) && NanoFuse.launcher(p.m_150109_().m_8020_(i)))slots.add(i);
        return slots;
    }
    private ItemStack gun(Player p){return slot<0?ItemStack.f_41583_:p.m_150109_().m_8020_(slot);}
    private boolean weapon(){return op.weapon();}
    private ItemStack component(){return op.guide()?guide:fuse;}
    private String componentTitle(){return tr(op.guide()?"guide":"part");}
    private void preview(){preview(false,false);}
    private void preview(boolean editing,boolean applied){
        var p=f_96541_.f_91074_;
        if(p==null || p.f_36096_!=menu || pending)return;
        // Same-project prices can stay on screen in transit, but never authorize a purchase.
        boolean keepRows=request!=null && request.op()==op && !weapon() && creative==p.m_7500_();
        if(!keepRows){ingredients.clear();limit=0;}
        if(!keepRows || op!=Op.CONVERT || !canSwitch(p))mountOffered=false;
        showApplied=applied && weapon();
        if(applied)limit=0;
        creative=p.m_7500_();
        if(!editing)amount.reset(quantity);
        var slots=guns(p);
        if(!slots.contains(slot))slot=slots.isEmpty()?-1:slots.get(0);
        shown=weapon()?gun(p).m_41777_():ItemStack.f_41583_;
        if(weapon())op=op.forLauncher(shown);
        sample=shown.m_41777_();
        if(!sample.m_41619_())op.apply(sample);
        drag=false;
        request=new Refit.Request(menu.f_38840_,++serial,op,weapon()?slot:-1,op==Op.CONVERT?quantity:1,0);
        reply=null;notice="";focus=editing?Control.AMOUNT:null;buttons.clear();
        if(weapon() && slot<0){notice="nogun";return;}
        DualPistols.NET.sendToServer(request);
    }
    static void receive(Refit.Reply r){
        var mc=Minecraft.m_91087_();
        // The player may have returned to crafting while the confirmation was in flight.
        if(r.status()==Status.DONE && mc.f_91080_ instanceof GunSmithTableScreen parent && armory(parent)
                && parent.m_6262_().f_38840_==r.menu() && mc.f_91074_!=null && mc.f_91074_.f_36096_==parent.m_6262_()){
            parent.updateIngredientCount();return;
        }
        if(!(mc.f_91080_ instanceof RefitScreen ui) || mc.f_91074_==null || mc.f_91074_.f_36096_!=ui.menu
                || ui.request==null || ui.request.serial()!=r.serial() || ui.menu.f_38840_!=r.menu()
                || (!ui.pending && (ui.reply!=null || r.status()==Status.DONE))
                || (ui.pending && r.status()==Status.READY))return;
        ui.accept(r,mc.f_91074_);
    }
    private void accept(Refit.Reply r,Player p){
        boolean applied=r.status()==Status.DONE;
        pending=false;buttons.clear();ingredients.clear();
        if(!amount.editing())focus=null;
        int next=quantity;
        for(var c:r.costs()){
            int unitCost=c.need()/request.count();
            // A completed transaction reports costs BEFORE payment. Reflect that one debit
            // immediately while the next authoritative quote travels back from the server.
            int have=applied && !creative?Math.max(0,c.have()-c.need()):c.have();
            ingredients.add(new Ingredient(new ItemStack(ForgeRegistries.ITEMS.getValue(c.item())),unitCost,have));
            if(applied && op==Op.CONVERT && !creative && unitCost>0)next=Math.min(next,have/unitCost);
        }
        if(applied){
            dirty=true;
            mountOffered=mountOffered && r.last() && canSwitch(p);
            quantity=Math.max(1,next);
            // The inventory is flushed before DONE. Preserve the project, slot and camera,
            // consume the old ticket and request prices only. Never auto-confirm.
            preview(false,true);
            return;
        }
        reply=r;limit=r.limit();
        if(r.status()!=Status.READY)notice="error."+r.status().name().toLowerCase(Locale.ROOT);
    }
    private static boolean canSwitch(Player p){
        return FieldKit.EQUIPPED.get().equals(Kind.PACK.id) && FieldClient.amount(p,Kind.PACK)==0
                && FieldClient.amount(p,Kind.CONTACT)>0;
    }
    private void act(Control id){
        var p=f_96541_.f_91074_;
        if(id==Control.BACK){m_7379_();return;}
        if(id==Control.AMOUNT){
            if(!pending && op==Op.CONVERT){focus=id;amount.select();}
            return;
        }
        amount.blur();
        if(id==Control.ZOOM_IN){zoom(.18f);return;}
        if(id==Control.ZOOM_OUT){zoom(-.18f);return;}
        if(id==Control.RESET){magnify=1;turn=tilt=0;return;}
        if(id==Control.PART || id==Control.MAKE_GUIDE || (op.make() && (id==Control.FUSE || id==Control.GUIDE))
                || id==Control.PACKS || id==Control.LAUNCHER){magnify=1;turn=tilt=0;}
        if(p==null || p.f_36096_!=menu || pending)return;
        switch(id){
            case LAUNCHER -> op=Op.FIT;
            case PACKS -> {op=Op.CONVERT;quantity=1;}
            case PREV,NEXT -> {
                var slots=guns(p);
                if(!slots.isEmpty())slot=slots.get(Math.floorMod(slots.indexOf(slot)+(id==Control.NEXT?1:-1),slots.size()));
            }
            case PART -> op=op==Op.MAKE?Op.FIT:Op.MAKE;
            case FUSE -> op=Op.FIT;
            case GUIDE -> op=Op.FIT_GUIDE;
            case MAKE_GUIDE -> op=Op.MAKE_GUIDE;
            case LESS,MORE -> quantity=Math.max(1,Math.min(Refit.BATCH,amount.number()+(id==Control.LESS?-1:1)));
            case MAX -> {if(limit>0)quantity=limit;}
            case CONFIRM -> {
                if(confirmDelay>0 || reply==null || reply.status()!=Status.READY || reply.ticket()==0 || creative!=p.m_7500_())return;
                if(op==Op.CONVERT && (!amount.valid() || amount.number()!=request.count()))return;
                if(weapon() && !ItemStack.m_41728_(shown,gun(p))){
                    preview();return;
                }
                mountOffered=op==Op.CONVERT && FieldKit.EQUIPPED.get().equals(Kind.PACK.id);
                pending=true;confirmDelay=6;focus=null;buttons.clear();
                DualPistols.NET.sendToServer(request.confirm(reply.ticket()));return;
            }
            case MOUNT -> {
                if(op==Op.CONVERT && mountOffered && canSwitch(p)){
                    FieldKit.EQUIPPED.set(Kind.CONTACT.id);FieldKit.EQUIPPED.save();
                    p.m_5496_(FieldKit.SWITCH.get(),.45f,1);
                }
                mountOffered=false;buttons.clear();focus=null;return;
            }
            case REFRESH -> {}
            default -> {return;}
        }
        preview();
    }
    private void edited(){
        if(amount.valid() && quantity!=amount.number()){
            quantity=amount.number();
            preview(true,false);
        }
    }
    @Override public boolean m_5534_(char c,int mods){
        if(!pending && op==Op.CONVERT && amount.editing()){
            amount.type(c,mods);edited();return true;
        }
        return super.m_5534_(c,mods);
    }
    @Override public boolean m_6375_(double mx,double my,int button){
        if(button==0)for(var b:buttons)if(b.enabled && over(mx,my,b.x,b.y,b.w,b.h)){
            if(b.id==Control.AMOUNT){
                focus=b.id;amount.click((mx-b.x)/unit);
            }else act(b.id);
            return true;
        }
        if(button==0 && !pending && weapon() && hit(mx,my,143,135,96,34)){
            var p=f_96541_.f_91074_;
            int picked=p==null || p.f_36096_!=menu?-1:rackAt(mx,my,guns(p));
            if(picked>=0 && picked!=slot){
                slot=picked;
                preview();
            }
            return true;
        }
        if(button==0){amount.blur();focus=null;}
        if(button==0)drag=hit(mx,my,3,16,128,99);
        return true;
    }
    @Override public boolean m_7933_(int key,int scan,int mods){
        if(key==GLFW.GLFW_KEY_ESCAPE){m_7379_();return true;}
        if(amount.editing() && key!=GLFW.GLFW_KEY_TAB){
            if(key==GLFW.GLFW_KEY_ENTER || key==GLFW.GLFW_KEY_KP_ENTER){
                if(amount.valid()){amount.blur();focus=Control.CONFIRM;}
            }else if(key==GLFW.GLFW_KEY_UP || key==GLFW.GLFW_KEY_DOWN){
                act(key==GLFW.GLFW_KEY_UP?Control.MORE:Control.LESS);
                act(Control.AMOUNT);
            }else if(!pending){amount.key(key,scan,mods);edited();}
            return true;
        }
        if(key==GLFW.GLFW_KEY_TAB || key==GLFW.GLFW_KEY_UP || key==GLFW.GLFW_KEY_DOWN){
            var active=buttons.stream().filter(Button::enabled).map(Button::id).toList();
            boolean prev=key==GLFW.GLFW_KEY_UP || (mods&GLFW.GLFW_MOD_SHIFT)!=0;
            int index=active.indexOf(focus);
            if(!active.isEmpty()){
                focus=active.get(Math.floorMod(index<0?(prev?-1:0):index+(prev?-1:1),active.size()));
                if(focus==Control.AMOUNT)amount.select();else amount.blur();
            }
        }else if(key==GLFW.GLFW_KEY_ENTER || key==GLFW.GLFW_KEY_KP_ENTER || key==GLFW.GLFW_KEY_SPACE){
            for(var b:buttons)if(b.enabled && focus==b.id){act(b.id);break;}
        }else if(key==GLFW.GLFW_KEY_LEFT || key==GLFW.GLFW_KEY_RIGHT){
            boolean plus=key==GLFW.GLFW_KEY_RIGHT;
            if(op==Op.CONVERT)act(plus?Control.MORE:Control.LESS);
            else if(weapon())act(plus?Control.NEXT:Control.PREV);
        }
        return true;
    }
    private int xAt(int x){return left+Math.round(x*unit);}
    private int yAt(int y){return top+Math.round(y*unit);}
    private boolean hit(double x,double y,int l,int t,int w,int h){
        return x>=xAt(l) && x<xAt(l+w) && y>=yAt(t) && y<yAt(t+h);
    }
    private boolean target(Control id,int x,int y,int w,int h,boolean enabled){
        enabled&=!pending || id==Control.BACK || id==Control.ZOOM_IN || id==Control.ZOOM_OUT || id==Control.RESET;
        buttons.add(new Button(id,xAt(x),yAt(y),xAt(x+w)-xAt(x),yAt(y+h)-yAt(y),enabled));
        return enabled && (id==focus || hit(mouseX,mouseY,x,y,w,h));
    }
    private void zoom(float amount){magnify=Math.max(.55f,Math.min(2.75f,magnify+amount));}
    @Override public boolean m_6050_(double x,double y,double d){
        if(hit(x,y,3,16,128,99))zoom((float)d*.12f);
        else if(d!=0 && weapon() && hit(x,y,142,47,98,130) && f_96541_.f_91074_!=null
                && guns(f_96541_.f_91074_).size()>1)act(d>0?Control.PREV:Control.NEXT);
        return true;
    }
    @Override public boolean m_7979_(double x,double y,int button,double dx,double dy){
        if(drag && button==0){
            turn+=.026f*(float)dx/unit;
            tilt=Math.max(-1.6f,Math.min(1.1f,tilt+.021f*(float)dy/unit));
        }
        return true;
    }
    @Override public boolean m_6348_(double x,double y,int button){
        if(button==0)drag=false;
        return true;
    }
    private static String seconds(int t){return String.format(Locale.ROOT,"%.2f",t*.05).replaceFirst("0$","")+" s";}
    private void tab(GuiGraphics g,Control id,int x,ItemStack icon,String title,boolean selected){
        int y=selected?2:4;
        boolean hot=target(id,x,y,92,27-y,true);
        segment(g,x,y,92,27-y,hot);
        piece(g,x,y,0,204,24,24);
        icon(g,icon,x+12,y+12,16);
        mid(g,title,x+57,y+8,63,INK);
        if(!selected)box(g,x+1,25,90,2,SEAM);
        else box(g,x+1,y,90,2,TRIM);
    }
    private void navigation(GuiGraphics g,boolean packs){
        if(target(Control.BACK,136,5,18,20,true)){
            piece(g,136,5,0,182,18,20);tip=tr("back");
        }else piece(g,136,5,0,162,18,20);
        tab(g,Control.LAUNCHER,157,launcher,"Nano GL",!packs);
        tab(g,Control.PACKS,252,panel,tr("packs"),packs);
        type(g,"RF2  /  "+tr("bench"),143,32,115,INK);
    }
    private void controls(GuiGraphics g){
        for(int i=0;i<3;i++){
            var id=i==0?Control.ZOOM_IN:i==1?Control.ZOOM_OUT:Control.RESET;
            boolean hot=target(id,5+12*i,5,10,10,true);
            piece(g,5+i*12,5,188+i*12,hot?183:173,10,10);
        }
        mid(g,Component.m_237115_("gui.tacz.gun_smith_table.preview").getString(),106,5,40,SUB);
    }
    // Inventory indices and displayed rows follow the vanilla player inventory.
    // Keep the offhand separate from the main 9 x 3 + hotbar grid.
    private static int rackX(int i){return i==40?144:156+9*(i%9);}
    private static int rackY(int i){return i==40 || i<9?161:135+8*(i/9-1);}
    private int rackAt(double x,double y,List<Integer> slots){
        if(slots.size()>1)for(int i:slots)
            if(hit(x,y,rackX(i),rackY(i),9,8))return i;
        return -1;
    }
    // Keep the vanilla layout. Only a selectable gun gets an icon, and hover
    // never obscures adjacent cells. The bevel uses the workbench's grey trim.
    private void rack(GuiGraphics g,List<Integer> slots){
        int hover=pending?-1:rackAt(mouseX,mouseY,slots);
        for(int i=0;i<=40;i++){
            if(!Refit.validSlot(i))continue;
            int x=rackX(i),y=rackY(i);
            boolean active=slots.contains(i),chosen=i==slot,hot=i==hover;
            int edge=chosen?TRIM:hot?WHITE:active?INK:0xff555555;
            int well=chosen?0xff00caca:hot?0xff777777:active?0xff404040:0xff777777;
            box(g,x,y,9,8,edge);
            if(!chosen && !hot)box(g,x+1,y+1,8,7,active?0xffdedede:0xffababab);
            box(g,x+1,y+1,7,6,well);
            if(active){
                // Center the 7-unit icon in an even-height recessed cell.
                var pose=g.m_280168_();pose.m_85836_();
                try{
                    pose.m_252880_(0,-.5f,0);
                    icon(g,launcher,x+4,y+4,7);
                }finally{pose.m_85849_();}
            }
        }
    }
    private void display(GuiGraphics g,Player p,boolean changed){
        var stack=gun(p);
        boolean valid=weapon() && NanoFuse.launcher(stack);
        // Keep the fitted or restored gun in view. Shift compares the other state.
        boolean current=changed || (showApplied!=Screen.m_96638_());
        ItemStack picture=weapon()?(current?stack:sample):op.make()?component():panel;
        controls(g);
        if(!weapon() || valid){
            float size=weapon()?94:op.make()?72:93;
            float initial=weapon()?-.82f:op.make()?-.28f:-.48f;
            model(g,picture,weapon(),size*magnify,tilt+(weapon()?.46f:.32f),turn+initial,xAt(3),yAt(16),xAt(131),yAt(115));
            if(valid){
                String status=op.guide()?tr(NanoGuide.fitted(picture)?"guided":"plain"):tr(NanoFuse.fitted(picture)?"short":"stock");
                var label=g.m_280168_();label.m_85836_();
                try{
                    label.m_252880_(0,0,520);
                    type(g,status,8,102,112,WHITE);
                }finally{label.m_85849_();}

            }
        }else mid(g,tr("nogun"),67,60,117,WHITE);
        if(op==Op.CONVERT){
            type(g,Kind.CONTACT.title().getString(),7,122,120,INK);
            box(g,7,134,120,1,SEAM);
            lines(g,tr("sensing"),7,139,120,3,INK);
        }else if(valid || op.make()){
            if(valid){
                String name=stack.m_41788_()?stack.m_41786_().getString():"Nano GL";
                if(width(name)>144)name=f_96547_.m_92834_(name,120-width("..."))+"...";
                type(g,name,7,122,120,INK);
            }else type(g,componentTitle(),7,122,120,INK);
            box(g,7,134,120,1,SEAM);
            if(op.guide() && !changed){
                lines(g,tr(op.remove()?"guide_off":"guide_on"),7,139,120,3,INK);
            }else if(reply!=null && reply.ticks()>0 && !changed){
                int stock=reply.ticks(),cut=NanoFuse.shortened(stock);
                boolean remove=op==Op.REMOVE;
                type(g,tr("delay"),7,139,120,SUB);
                String from=seconds(remove?cut:stock),to=seconds(remove?stock:cut);
                int x=7+width(from)+7;
                type(g,from,7,150,45,SUB);
                arrow(g,x,153,INK);
                type(g,to,x+18,150,109-x,CHECK);
            }
        }
    }
    private static void arrow(GuiGraphics g,int x,int y,int color){
        box(g,x,y,10,1,color);
        for(int i=1;i<=3;i++){
            box(g,x+9-i,y-i,1,1,color);
            box(g,x+9-i,y+i,1,1,color);
        }
    }
    private void row(GuiGraphics g,int y,ItemStack item,String label,boolean selected,Control action){
        boolean hot=!selected && target(action,143,y,96,16,true);
        piece(g,143,y,52,selected?230:212,96,16);
        icon(g,item,152,y+8,14);
        type(g,label,163,y+4,72,selected?INK:hot?TRIM:WHITE);
        if(hot)box(g,143,y,2,16,TRIM);
    }
    private void scroll(GuiGraphics g,boolean others){
        boolean before=target(Control.PREV,143,53,96,10,others);
        boolean after=target(Control.NEXT,143,170,96,10,others);
        piece(g,143,56,40,before?172:166,96,6);
        piece(g,143,170,40,after?192:186,96,6);
        if(!others){
            box(g,143,56,96,6,0x71989898);
            box(g,143,170,96,6,0x71989898);
        }
    }
    private void selection(GuiGraphics g,Player p){
        boolean make=op==Op.MAKE;
        var slots=guns(p);
        boolean multiple=weapon() && slots.size()>1;
        scroll(g,multiple);
        if(multiple)rack(g,slots);
        if(op==Op.CONVERT)row(g,65,panel,tr("convert"),true,null);
        else{
            var target=gun(p);
            row(g,64,launcher,tr(NanoFuse.fitted(target)?"remove":"part"),weapon() && !op.guide(),make?Control.PART:Control.FUSE);
            row(g,81,fuse,tr("make"),make,Control.PART);
            row(g,99,launcher,tr(NanoGuide.fitted(target)?"remove_guide":"guide"),weapon() && op.guide(),Control.GUIDE);
            row(g,116,guide,tr("make_guide"),op==Op.MAKE_GUIDE,Control.MAKE_GUIDE);
        }
    }
    private void bill(GuiGraphics g){
        pair(g,253,51,86,tr("materials"),tr("have"),SUB);
        int count=op==Op.CONVERT?(amount.valid()?quantity:0):1;
        int cols=ingredients.size()>3?2:1;
        for(int i=0;i<ingredients.size();i++){
            var c=ingredients.get(i);
            int x=252+i%cols*44,y=63+i/cols*(cols==1?20:16);
            int w=88/cols,h=cols==1?20:16;
            var stack=c.item();
            String have=creative?"∞":Integer.toString(c.have());
            String need=count==0?"–":Integer.toString(c.unitCost()*count);
            String title=stack.m_41786_().getString(),n=have+" / "+need;
            int color=count==0?SUB:creative || c.have()>=c.unitCost()*count?CHECK:ERROR;
            if(hit(mouseX,mouseY,x,y,w,h)){
                box(g,x,y,w,h,0x4affffff);
                if(cols>1 || width(title)>68)tip=title+"   "+n;
            }
            icon(g,stack,x+8,y+h/2,16);
            if(cols==1){
                type(g,title,x+19,y+1,68,INK);
                type(g,n,x+19,y+10,68,color);
            }else type(g,have+"/"+need,x+17,y+4,26,color);
        }
    }
    private void batchKey(GuiGraphics g,Control control,int x,int w,String label,boolean enabled){
        boolean hot=target(control,x,BatchInput.Y,w,BatchInput.H,enabled);
        smallKey(g,x,BatchInput.Y,w,label,hot,enabled && !pending);
    }
    private void batch(GuiGraphics g){
        // The table sheet has a pre-painted outline for the ordinary manufacture button.
        // Cover only its interior panel with the matching bare metal from the same sheet.
        piece(g,252,160,113,35,88,22);
        boolean valid=amount.valid();
        boolean fewer=quantity>1 || !valid,more=quantity<Refit.BATCH || !valid;
        for(int side=0;side<=1;side++){
            int x=side==0?252:281;
            boolean on=side==0?fewer:more;
            boolean hot=target(side==0?Control.LESS:Control.MORE,x,162,10,18,on);
            box(g,x,162,10,18,hot?TRIM:0xff404040);
            mid(g,side==0?"<":">",x+5,167,8,!on || pending?0xff989898:hot?INK:WHITE);
        }
        boolean field=target(Control.AMOUNT,BatchInput.X,BatchInput.Y,BatchInput.W,BatchInput.H,true);
        amount.draw(g,field);
        batchKey(g,Control.MAX,293,20,tr("max"),limit>0 && (!valid || limit!=quantity));
        boolean ready=valid && confirmDelay==0 && reply!=null && reply.status()==Status.READY && quantity==request.count();
        if(!valid && !amount.editing() && hit(mouseX,mouseY,BatchInput.X,BatchInput.Y,BatchInput.W,BatchInput.H))tip="1–"+Refit.BATCH;
        if(ready && !pending)box(g,314,161,26,20,TRIM);
        batchKey(g,Control.CONFIRM,315,24,tr("confirm"),ready);
    }
    private void materials(GuiGraphics g,Player p,boolean changed,boolean ready){
        if(op.remove()){
            type(g,tr("refund"),253,51,86,INK);
            icon(g,component(),265,84,22);
            type(g,componentTitle()+" ×1",280,80,57,INK);
        }else bill(g);
        boolean error=changed || reply!=null && !ready && reply.status()!=Status.MATERIALS;
        if(error){
            String msg=tr(changed?"error.stale":notice);
            lines(g,msg,253,128,71,2,ERROR);
            if(hit(mouseX,mouseY,252,128,72,23))tip=msg;
        }
        // The last row of even a seven-ingredient bill ends at y=127.
        if(!error && op==Op.CONVERT && mountOffered && canSwitch(p)){
            boolean hot=target(Control.MOUNT,253,130,86,18,true);
            key(g,253,130,86,tr("mount"),hot,true);
        }else if(!ready && reply!=null){
            boolean hot=target(Control.REFRESH,326,130,14,14,true);
            piece(g,328,132,212,hot?183:173,10,10);
            if(hot)tip=tr("refresh");
        }
        if(op==Op.CONVERT){batch(g);return;}
        boolean enabled=ready && confirmDelay==0 && !pending;
        String label=tr("confirm");
        int w=Math.min(84,Math.max(48,width(label)+10));
        boolean hot=target(Control.CONFIRM,337-w,162,w,18,enabled);
        if(!enabled)piece(g,288,161,113,35,50,20);
        else if(w>48)box(g,336-w,161,w+2,20,TRIM);
        key(g,337-w,162,w,label,hot,enabled);
    }
    @Override public void m_88315_(GuiGraphics g,int mx,int my,float partial){
        Player p=f_96541_.f_91074_;
        if(p==null)return;
        mouseX=mx;mouseY=my;buttons.clear();tip="";
        boolean changed=!pending && weapon() && !ItemStack.m_41728_(shown,gun(p));
        boolean ready=reply!=null && reply.status()==Status.READY && !changed;
        unit=Math.min(1,Math.min((f_96543_-6)/(float)W,(f_96544_-6)/(float)H));
        left=(f_96543_-Math.round(W*unit))/2;top=(f_96544_-Math.round(H*unit))/2;
        m_280273_(g);
        var pose=g.m_280168_();pose.m_85836_();
        try{
            pose.m_252880_(left,top,0);
            pose.m_85841_(unit,unit,1);
            plate(g);
            navigation(g,op==Op.CONVERT);
            display(g,p,changed);
            selection(g,p);
            materials(g,p,changed,ready);
        }finally{pose.m_85849_();}
        if(!tip.isEmpty())g.m_280557_(f_96547_,Component.m_237113_(tip),mx,my);
    }
}
