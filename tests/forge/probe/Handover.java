package localqa;

import static localqa.Bench.*;
import static localqa.Probe.*;
import static localqa.Range.*;
import static localqa.LoadoutTrial.choice;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.client.gui.GunSmithTableScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;
import rf2.reticles.*;
import rf2.reticles.FieldKit.Kind;

/** Reopen a single real table at GUI width 320. Exercise the lifetime of
 * confirmations and the one-click switch separately from the happy path. */
final class Handover {
    private static volatile int requested=1,ready,step;
    private static volatile boolean change;
    private static final String PACK="rf2_reticles:satchel";
    private static int age;
    private static Object superseded;
    private static Screen parent,refit;
    private static Object prior;
    private static final java.util.Set<String> protectedActions=new java.util.HashSet<>();
    private static void doubleClick(Screen s)throws Exception{
        // Replay a real second button press after the next offer has already arrived.
        if((int)field(s,"confirmDelay")<=0 || !"READY".equals(""+call(field(s,"reply"),"status")))return;
        String op=""+field(s,"op");
        if(protectedActions.contains(op))return;
        for(var b:(java.util.List<?>)field(s,"buttons")){
            if(!"CONFIRM".equals(""+call(b,"id")))continue;
            int x=(int)call(b,"x")+(int)call(b,"w")/2;
            int y=(int)call(b,"y")+(int)call(b,"h")/2;
            var original=field(s,"request");
            s.m_6375_(x,y,0);s.m_6348_(x,y,0);
            s.m_7933_(GLFW.GLFW_KEY_ENTER,0,0);
            ok(!(boolean)field(s,"pending") && field(s,"request")==original &&
                    !((boolean)call(b,"enabled")),"second click blocked on fresh "+op+" offer");
            protectedActions.add(op);
            break;
        }
    }
    private static void totals(int stock,int panel){
        ok(number(FieldKit.CHARGE.get())==stock && number(FieldKit.SENSOR.get())==panel,
                "server counts after visit "+ready+" timed="+stock+" contact="+panel);
    }
    static void server(ServerLevel level,ServerPlayer actor)throws Exception{
        if(tick==24){Ward.setupScene(level,actor);place(level,ORIGIN);}
        if(tick<60)return;
        if(tick>1200)throw new AssertionError("handover timeout "+ready+" step "+step);
        if(requested!=ready){
            switch(ready){
                case 1 -> totals(0,4);
                case 2 -> {totals(1,1);ok(get(40).m_150930_(FieldKit.CHARGE.get()),"offhand remained timed");}
                case 3,4,5,6 -> totals(0,1);
                case 7 -> ok(parts()==1 && number(type("redstone"))==0,"part crafted with no launcher");
                case 8 -> ok(parts()==1 && !NanoFuse.fitted(get(0)) && !NanoFuse.fitted(get(1)),"moved selection charged nothing");
                case 9 -> {
                    ok(parts()==1 && !NanoFuse.fitted(get(0)) && !NanoFuse.fitted(get(1)),"second launcher reverted with one part");
                }
                case 10 -> {
                    ok(parts()==1 && !NanoFuse.fitted(get(0)) && !NanoFuse.fitted(get(1)),
                            "two identical launchers kept one loose part");
                    done=true;log("PASS");return;
                }
            }
            clear();
            switch(requested){
                case 1 -> pack(4);
                case 2 -> {pack(1);put(40,PACK,1);put(1,"stone_pressure_plate",2);put(2,"redstone",2);}
                case 3,4,6 -> pack(1);
                case 5 -> {pack(1);put(2,"redstone",0);}
                case 7 -> supply(1);
                case 10 -> {
                    var stock=FuseTrial.gun(false,FireMode.AUTO);
                    p.m_150109_().m_6836_(1,stock.m_41777_());
                    put(12,"rf2_reticles:short_fuse",1);
                    ok(net.minecraft.world.item.ItemStack.m_41728_(get(0),get(1)) && get(0)!=get(1),
                            "two distinct stacks of the same name, mode and ammo");
                }
                case 8,9 -> {
                    var other=FuseTrial.gun(false,FireMode.SEMI).m_41777_();
                    other.m_41714_(Component.m_237113_("Bravo"));
                    var first=FuseTrial.gun(false,FireMode.AUTO);
                    first.m_41714_(Component.m_237113_("Alpha"));
                    p.m_150109_().m_6836_(1,other);
                    put(12,"rf2_reticles:short_fuse",1);
                }
                default -> throw new AssertionError(requested);
            }
            put(8,"cobblestone",requested);
            p.f_36095_.m_182423_();
            if(ready==0)open(level,ORIGIN,actor);
            ready=requested;
        }
        if(change){
            if(ready==5)put(2,"redstone",1);
            else if(ready==8){
                var a=get(0);p.m_150109_().m_6836_(0,get(1));p.m_150109_().m_6836_(1,a);
            }else throw new AssertionError("unexpected change");
            p.f_36095_.m_182423_();change=false;
        }
    }
    @SuppressWarnings("unchecked")
    static void mount(String id)throws Exception{
        ((ForgeConfigSpec.ConfigValue<String>)field(FieldKit.class,"EQUIPPED")).set(id);
    }
    private static int owned(Minecraft mc,Kind kind)throws Exception{
        return (int)call(FieldClient.class,"amount",mc.f_91074_,kind);
    }
    private static void next(){step++;age=0;}
    private static void leave(Minecraft mc,Screen screen,String expected,String message)throws Exception{
        if(screen instanceof RefitScreen)screen.m_7933_(GLFW.GLFW_KEY_ESCAPE,0,0);
        ok(mc.f_91080_==parent && choice().equals(expected),message);
        age=0;step=0;requested=ready+1;
    }
    private static void press(Screen s,String key)throws Exception{
        if(key.equals("CONFIRM"))prior=field(s,"reply");
        if(!Ward.button(s,key))throw new AssertionError("missing "+key+" visit "+ready+" step "+step);
        next();
    }
    private static void receipt(Screen s,String status)throws Exception{
        String state=""+call(field(s,"reply"),"status");
        if(!state.equals(status))throw new AssertionError("visit "+ready+" step "+step+" "+state+" expected "+status);
    }
    private static void offered(Screen s,boolean expected)throws Exception{
        ok((boolean)field(s,"mountOffered")==expected,"visit "+ready+" step "+step+" offer="+expected);
    }
    static void client(Minecraft mc)throws Exception{
        if(done || mc.f_91074_==null || ready!=requested || change)return;
        var bag=mc.f_91074_.m_150109_();
        if(bag.m_8020_(8).m_41613_()!=ready)return;
        Screen s=mc.f_91080_;
        if(step==0){
            if(!(s instanceof GunSmithTableScreen) || ++age<6)return;
            if(parent==null)parent=s;
            ok(parent==s && s.f_96543_==320,"original table at 320 pixels visit "+ready);
            mount(ready==3?"frag_grenade":ready==4?"auto":"satchel");
            int x=(int)call(RefitScreen.class,"ex",s)+20,y=(int)call(RefitScreen.class,"ey",s)+9;
            ok(MinecraftForge.EVENT_BUS.post(new ScreenEvent.MouseButtonPressed.Pre(s,x,y,0)),"open "+ready);
            refit=mc.f_91080_;
            if(ready==2){
                var ui=mc.f_91080_;
                call(RefitScreen.class,"receive",superseded);
                ok(field(ui,"reply")==null && !(boolean)field(ui,"mountOffered"),"old receipt ignored in reopened page");
            }
            next();return;
        }
        if(ready==5 && step==4){
            if(s==parent && owned(mc,Kind.CONTACT)==1 && ++age>=10)
                leave(mc,s,"satchel","late result after Escape kept timed slot");
            return;
        }
        if(!(s instanceof RefitScreen) || (boolean)field(s,"pending"))return;
        if(field(s,"reply")==null && !(ready==7 && step==1))return;
        if(refit!=s)throw new AssertionError("refit page changed");
        if((ready==1 && step==3) || (ready>=9 && (step==3 || step==5)))doubleClick(s);
        if(++age<8)return;
        switch(ready){
            case 1 -> {
                switch(step){
                    case 1 -> press(s,"MORE");
                    case 2,4 -> {
                        receipt(s,"READY");
                        ok((int)field(s,"quantity")==2,"two pack request");
                        press(s,"CONFIRM");
                        ok(!Ward.button(s,"CONFIRM"),"double click ignored while pending");
                    }
                    case 3 -> {
                        receipt(s,"READY");offered(s,false);
                        ok(owned(mc,Kind.PACK)==2 && owned(mc,Kind.CONTACT)==2,"first half settled");
                        var renewed=field(s,"reply");
                        ok((int)field(s,"quantity")==2 && (long)call(renewed,"ticket")!=(long)call(prior,"ticket"),
                                "fresh two-pack quote without clicking continue");
                        call(RefitScreen.class,"receive",prior);
                        ok(field(s,"reply")==renewed,"old invoice ignored during repeat");
                        Ward.save(mc,"half");
                        next();
                    }
                    case 5 -> {
                        receipt(s,"MATERIALS");offered(s,true);
                        ok(owned(mc,Kind.PACK)==0 && owned(mc,Kind.CONTACT)==4,"second half settled");
                        superseded=field(s,"reply");
                        Ward.save(mc,"keep");
                        leave(mc,s,"satchel","Escape leaves timed at zero without fallback");
                    }
                }
            }
            case 2,3,4,6 -> {
                if(step==1){receipt(s,"READY");press(s,"CONFIRM");return;}
                receipt(s,ready==2?"READY":"MATERIALS");offered(s,ready==6);
                if(ready==6){
                    // Invalidate the visible action without rendering a new frame.
                    mount("frag_grenade");
                    ok(Ward.button(s,"MOUNT"),"click on superseded switch");
                    leave(mc,s,"frag_grenade","newer preference wins over stale switch");
                }else{
                    ok(!Ward.button(s,"MOUNT"),"no unwanted offer on visit "+ready);
                    leave(mc,s,ready==3?"frag_grenade":ready==4?"auto":"satchel","offhand, manual or auto preserved "+ready);
                }
            }
            case 5 -> {
                if(step==1){
                    receipt(s,"MATERIALS");offered(s,false);
                    ok(!Ward.button(s,"CONFIRM") && owned(mc,Kind.CONTACT)==0,"insufficient resources disable confirm");
                    next();change=true;
                }else if(step==2){
                    if(!bag.m_8020_(2).m_41619_())press(s,"REFRESH");
                }else{
                    receipt(s,"READY");press(s,"CONFIRM");
                    ok((boolean)field(s,"pending"),"confirmed before leaving");
                    s.m_7933_(GLFW.GLFW_KEY_ESCAPE,0,0);
                }
            }
            case 7 -> {
                if(step==1){press(s,"PART");return;}
                if(step==2){receipt(s,"READY");press(s,"CONFIRM");return;}
                receipt(s,"MATERIALS");
                leave(mc,s,"satchel","make available without a gun or pack");
            }
            case 8 -> {
                if(step==1){receipt(s,"READY");next();change=true;return;}
                if(!bag.m_8020_(0).m_41786_().getString().equals("Bravo"))return;
                ok(!Ward.button(s,"CONFIRM"),"slot change disables stale preview");
                leave(mc,s,"satchel","rearrangement cancelled fit");
            }
            case 9,10 -> {
                if(step==1){
                    receipt(s,"READY");s.m_7933_(GLFW.GLFW_KEY_RIGHT,0,0);next();return;
                }
                ok((int)field(s,"slot")==1,"keyboard selected only Bravo step "+step);
                if(step==2 || step==4){
                    receipt(s,"READY");
                    if(step==2 && ready==10)Ward.save(mc,"same");
                    press(s,"CONFIRM");return;
                }
                receipt(s,"READY");
                ok((boolean)field(s,"showApplied") && (step==3?"REMOVE":"FIT").equals(""+field(s,"op")),
                        "confirmed launcher kept in view for inverse action "+step);
                ok(!NanoFuse.fitted(bag.m_8020_(0)) && NanoFuse.fitted(bag.m_8020_(1))==(step==3),"Bravo preview matches result");
                if(step==3){
                    if(ready==10){
                        ok(NanoFuse.fitted(bag.m_8020_(1)) && !NanoFuse.fitted(bag.m_8020_(0)),
                                "identical launchers, only second slot fitted");
                        Ward.save(mc,"identical");
                    }
                    next();return;
                }
                if(ready==10){
                    Ward.save(mc,"removed");
                    ok(protectedActions.containsAll(java.util.Set.of("CONVERT","REMOVE","FIT")),
                            "rapid repeated clicks guarded after successful repricing "+protectedActions);
                }
                leave(mc,s,"satchel","removed part from same launcher");
            }
        }
    }
}
