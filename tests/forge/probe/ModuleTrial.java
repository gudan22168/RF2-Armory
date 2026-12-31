package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import static localqa.Bench.*;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.client.gui.GunSmithTableScreen;
import com.tacz.guns.inventory.GunSmithTableMenu;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import rf2.reticles.*;

/** The actual RF2 crafting screen and standard server inventory. No fake receipts. */
final class ModuleTrial {
    private static final ResourceLocation RECIPE=new ResourceLocation("rf2:ammo/trajectory_module");
    private static final String[] action={"MAKE_GUIDE","CONFIRM","GUIDE","CONFIRM","FUSE","CONFIRM","GUIDE","CONFIRM",
            "FUSE","GUIDE","CONFIRM","FUSE","CONFIRM","GUIDE","CONFIRM","BACK"};
    private static final String[] operation={"FIT","MAKE_GUIDE","MAKE_GUIDE","FIT_GUIDE","REMOVE_GUIDE","FIT","REMOVE",
            "REMOVE_GUIDE","FIT_GUIDE","REMOVE","FIT_GUIDE","REMOVE_GUIDE","REMOVE","FIT","REMOVE_GUIDE","FIT_GUIDE"};
    private static final String[] photo={"","module-craft","","module-fit","module-only","stack-fuse","stacked",
            "module-remove","fuse-retained","","","restacked","remove-fuse","guide-retained","","stock-restored"};
    // 1 = fuse and 2 = guide. Include both install orders and both removal orders.
    private static final int[] configuration={0,0,0,0,2,2,3,3,1,1,1,3,3,2,2,0};
    private static volatile int stage=-1;
    private static int age;
    private static Screen parent,layer;
    private static ItemStack original,spare;
    private static int mask(ItemStack item){return (NanoFuse.fitted(item)?1:0)+(NanoGuide.fitted(item)?2:0);}
    private static int modules(){return number(FieldKit.GUIDE.get());}
    private static void materials(){put(23,"copper_ingot",2);put(24,"amethyst_shard",1);put(25,"redstone",2);}

    static void server(ServerLevel l,ServerPlayer actor)throws Exception{
        if(tick==25){
            Ward.setupScene(l,actor);clear();place(l,ORIGIN);
            spare=FuseTrial.gun(false,FireMode.SEMI).m_41777_();
            var current=FuseTrial.gun(false,FireMode.AUTO);
            current.m_41714_(net.minecraft.network.chat.Component.m_237113_("Delta"));
            original=current.m_41777_();
            p.m_150109_().m_6836_(40,spare.m_41777_());
            put(22,"rf2_reticles:short_fuse",1);materials();p.f_36095_.m_182423_();
        }
        if(tick==61)open(l,ORIGIN,p);
        if(stage==action.length && tick>75){
            ok(ItemStack.m_41728_(original,get(0)) && ItemStack.m_41728_(spare,get(40)) && parts()==1 && modules()==1,
                    "UI round trip, one of each part, same NBT, offhand unchanged");
            ok(number(type("copper_ingot"))+number(type("amethyst_shard"))+number(type("redstone"))==0,"module exact bill");
            var swap=offer("FIT_GUIDE",0,1);
            p.m_150109_().m_6836_(0,spare.m_41777_());handle(swap,"STALE");
            p.m_150109_().m_6836_(0,original.m_41777_());
            var a=offer("FIT_GUIDE",0,1);var b=offer("FIT",0,1);
            handle(a,"STALE");handle(b,"DONE");handle(b,"STALE");
            ok(modules()==1 && mask(get(0))==1,"cross-part tickets cannot spend another item");
            buy("FIT_GUIDE",0,1);
            var dual=get(0).m_41777_();
            handle(request("FIT_GUIDE",0,1),"STALE");handle(request("REMOVE_GUIDE",40,1),"STALE");
            handle(request("MAKE_GUIDE",-1,2),"INVALID");handle(request("FIT_GUIDE",39,1),"INVALID");
            full();handle(request("REMOVE_GUIDE",0,1),"FULL");handle(request("REMOVE",0,1),"FULL");
            ok(mask(get(0))==3 && modules()==0 && parts()==0,"full inventory rollback for both parts");
            put(12,"stone",0);buy("REMOVE_GUIDE",0,1);buy("FIT_GUIDE",40,1);
            ok(mask(get(40))==2 && mask(get(0))==1 && modules()==0,"physical offhand transfer");
            buy("REMOVE_GUIDE",40,1);buy("FIT_GUIDE",0,1);
            ok(ItemStack.m_41728_(dual,get(0)) && ItemStack.m_41728_(spare,get(40)),"dual restoration without new tags");
            clear();materials();
            ((GunSmithTableMenu)p.f_36096_).doCraft(RECIPE,p);
            int spawned=l.m_45976_(net.minecraft.world.entity.item.ItemEntity.class,p.m_20191_().m_82400_(2)).stream()
                    .map(e->e.m_32055_()).filter(st->st.m_150930_(FieldKit.GUIDE.get())).mapToInt(ItemStack::m_41613_).sum();
            ok(modules()+spawned==0 && number(type("redstone"))==2,"no native TaCZ module route");
            clear();p.m_150109_().m_6836_(0,original.m_41777_());
            handle(request("FIT_GUIDE",0,1),"MATERIALS");
            p.m_143403_(GameType.CREATIVE);
            buy("FIT_GUIDE",0,1);buy("FIT",0,1);
            ok(mask(get(0))==3 && parts()==0 && modules()==0,"creative dual refit");
            log("PASS");done=true;return;
        }
        if(tick>1150)throw new AssertionError("module test timeout "+stage);
    }
    static void client(Minecraft mc)throws Exception{
        if(mc.f_91074_==null || done || stage==action.length)return;
        mc.m_91300_().m_94919_();mc.f_91065_.m_93076_().m_93795_(false);
        var s=mc.f_91080_;
        if(s==null)return;
        for(String key:List.of("f_91507_","f_91508_")){
            var f=mc.f_91067_.getClass().getDeclaredField(key);f.setAccessible(true);f.setDouble(mc.f_91067_,8);
        }
        if(stage==-1 && s instanceof GunSmithTableScreen table){
            if(++age<9)return;
            if(age==9){
                call(field(s,"filterList"),"setByHandSelected",false);table.m_7856_();
                var list=(List<?>)field(s,"selectedRecipeList");ok(!list.contains(RECIPE) && !list.contains(new ResourceLocation("rf2:ammo/short_fuse")),"no parts on native pages");
                int idx=list.indexOf(new ResourceLocation("rf2:ammo/satchel"));
                ok(idx>=0,"native timed satchel remains");
                table.setIndexPage(idx/6);table.m_7856_();
                int x=s.f_96543_/2-172+169,y=s.f_96544_/2-93+74+17*(idx%6);
                s.m_6375_(x,y,0);s.m_6348_(x,y,0);return;
            }
            if(age<17)return;
            ok(((ItemStack)call(field(s,"selectedRecipe"),"getOutput")).m_150930_(FieldKit.CHARGE.get()),"native satchel selected");
            Ward.save(mc,"module-smith");parent=s;
            int x=(int)call(RefitScreen.class,"ex",s)+23,y=(int)call(RefitScreen.class,"ey",s)+8;
            ok(MinecraftForge.EVENT_BUS.post(new ScreenEvent.MouseButtonPressed.Pre(s,x,y,0)),"opened upgraded refit from satchel row");
            stage=0;age=0;return;
        }
        if(stage<0 || !(s instanceof RefitScreen))return;
        if(layer==null)layer=s;
        if(layer!=s)throw new AssertionError("new page after confirmation");
        var reply=field(s,"reply");
        if(reply==null || (boolean)field(s,"pending") || ++age<10)return;
        var item=mc.f_91074_.m_21205_();
        var op=""+field(s,"op");
        var state=""+call(reply,"status");
        if(!operation[stage].equals(op) || mask(item)!=configuration[stage] || !state.equals(stage==2?"MATERIALS":"READY"))
            throw new AssertionError("stage "+stage+" "+op+" parts="+mask(item)+" "+state);
        if(stage==3 && !Languages.ready(mc,"guide"))return;
        if(stage==7 && !Languages.ready(mc,"unfit"))return;
        if(!photo[stage].isEmpty())Ward.save(mc,photo[stage]);
        ok(Ward.button(s,action[stage]),"MODULE stage="+stage+" op="+op+" parts="+mask(item)+" control="+action[stage]);
        if(stage==15)ok(mc.f_91080_==parent,"return to original crafting page");
        age=0;stage++;
    }
}
