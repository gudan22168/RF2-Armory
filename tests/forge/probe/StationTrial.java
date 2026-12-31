package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import static localqa.Bench.*;
import com.tacz.guns.api.item.IBlock;
import com.tacz.guns.block.entity.GunSmithTableBlockEntity;
import com.tacz.guns.client.gui.GunSmithTableScreen;
import com.tacz.guns.inventory.GunSmithTableMenu;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.registries.ForgeRegistries;
import rf2.reticles.*;

/** Two actual B tables. Click the non-root part through the client, do not simulate
 * packet receipts. The second run reloads the same saved world in a fresh JVM. */
final class StationTrial {
    static final boolean again=flags.contains("restation");
    static final boolean enabled=again || flags.contains("station");
    static final BlockPos A=new BlockPos(1,0,3),B=new BlockPos(-2,0,3);
    static final Direction across=Direction.WEST;
    static final BlockPos H=A.m_121945_(across);
    static final BlockPos desk=new BlockPos(-1,0,-1);
    static final ResourceLocation fuse=new ResourceLocation("rf2:ammo/short_fuse");
    static final ResourceLocation guide=new ResourceLocation("rf2:ammo/trajectory_module");
    static volatile int phase;
    static int age,last;
    static void step(int n){age=0;last=tick;phase=n;log("STATION "+n);}
    static boolean active(Level l,BlockPos x){
        return l.m_7702_(x) instanceof GunSmithTableBlockEntity e && RefitCore.installed(e);
    }
    static void camera(ServerLevel l){p.m_8999_(l,1,0,.75,0,12);}
    static void layout(ServerLevel l){
        for(int x=-7;x<=7;x++)for(int y=0;y<7;y++){
            String wall=(x==-5||x==3)?"sea_lantern":y==2?"cyan_terracotta":
                    ((x+9)%3==0?"polished_deepslate":"deepslate_tiles");
            var state=ForgeRegistries.BLOCKS.getValue(new ResourceLocation(wall)).m_49966_();
            l.m_46597_(new BlockPos(x,y,6),state);
        }
        for(int x=-7;x<=7;x++)for(int z=-2;z<=6;z++)l.m_46597_(new BlockPos(x,-1,z),
            ForgeRegistries.BLOCKS.getValue(new ResourceLocation(z==4?"light_gray_concrete":"polished_andesite")).m_49966_());
    }
    static void craft(ServerLevel l){
        var block=ForgeRegistries.BLOCKS.getValue(new ResourceLocation("crafting_table"));
        var state=block.m_49966_();l.m_46597_(desk,state);
        p.m_5893_(state.m_60750_(l,desk));
        var menu=(CraftingMenu)p.f_36096_;
        int i=0;
        for(String k:"iron_ingot copper_ingot iron_ingot redstone comparator redstone iron_ingot copper_ingot iron_ingot".split(" "))
            menu.m_38853_(++i).m_5852_(new ItemStack(type(k)));
        menu.m_182423_();
        ok(menu.m_38853_(0).m_7993_().m_150930_(FieldKit.CORE.get()),"3x3 comparator core recipe");
    }
    static void nativeBlock(ServerLevel l,boolean allow)throws Exception{
        var m=(GunSmithTableMenu)p.f_36096_;
        ok(RefitCore.granted(m)==allow,"bound menu permission "+allow);
        supply(8);put(7,"amethyst_shard",1);
        for(var id:List.of(fuse,guide)){
            ok(!m.canSelectRecipe(id,l.m_7465_()),"transfer denied "+id);
            m.doCraft(id,p);
        }
        ok(number(type("redstone"))==8 && parts()==0 && number(FieldKit.GUIDE.get())==0,"no native crafting or charges");
        if(!allow){
            for(String op:List.of("MAKE","MAKE_GUIDE","FIT","FIT_GUIDE","REMOVE","REMOVE_GUIDE","CONVERT"))
                handle(request(op,0,1),"INVALID");
            handle(request("MAKE",-1,1),"INVALID");
            handle(request("MAKE_GUIDE",-1,1),"INVALID");
            handle(request("CONVERT",-1,1),"INVALID");
            ok(number(type("redstone"))==8,"all refit requests rejected by locked station");
        }
        clear();p.f_36095_.m_182423_();
    }
    static void recover(ServerLevel l,BlockPos hit,boolean paid){
        ok(p.f_8941_.m_9280_(hit),"survival break "+hit);
        int n=0,tables=0;
        for(var e:l.m_45976_(ItemEntity.class,p.m_20191_().m_82400_(9))){
            var s=e.m_32055_();
            if(s.m_150930_(FieldKit.CORE.get()))n+=s.m_41613_();
            if(s.m_41720_() instanceof IBlock block && Refit.armory(block.getBlockId(s)))tables+=s.m_41613_();
            e.m_146870_();
        }
        ok(n==(paid?1:0) && tables==1,"recovered tables="+tables+" cores="+n+" at "+hit);
    }
    static void afterLoad(ServerLevel l)throws Exception{
        open(l,A,p);nativeBlock(l,true);supply(3);
        var paid=offer("MAKE",-1,1);
        recover(l,H,true);
        handle(paid,"INVALID");
        var next=raw(l,A,across);
        ok(!RefitCore.installed(next),"new table at old address starts locked");
        handle(paid,"INVALID");p.m_6915_();
        clear();put(0,"rf2_reticles:refit_core",2);
        p.m_143403_(GameType.ADVENTURE);
        click(p,A);
        ok(!active(l,A) && get(0).m_41613_()==2,"adventure edit denied without consuming");
        p.m_143403_(GameType.CREATIVE);
        click(p,A);
        ok(active(l,A) && get(0).m_41613_()==2,"creative requires a core and keeps it");
        p.m_143403_(GameType.SURVIVAL);
        recover(l,A,true);
        raw(l,A,across);recover(l,H,false);
        raw(l,A,across);
        clear();put(40,"rf2_reticles:refit_core",2);click(p,H);
        ok(active(l,A) && get(40).m_41613_()==1 && !active(l,B),"offhand installs on second half with empty main hand");
        click(p,A);
        ok(get(40).m_41613_()==1,"no second payment");
        // A transformed TaCZ station with another block id cannot take a core.
        ((GunSmithTableBlockEntity)l.m_7702_(B)).setId(new ResourceLocation("tacz:ammo_workbench"));
        var other=click(p,B);
        ok(!other.isCanceled() && get(40).m_41613_()==1 && !active(l,B),"non-RF2 table left untouched");
        log("PASS");done=true;
    }

    static void server(ServerLevel l,ServerPlayer actor)throws Exception{
        if(tick>(recording?1520:1000))throw new AssertionError("station phase "+phase);
        if(tick==24){
            if(again){
                p=actor;w=l;
                ok(active(l,A) && !active(l,B),"core survived server restart only on upgraded table");
                camera(l);step(70);return;
            }
            Ward.setupScene(l,actor);layout(l);clear();camera(l);
            raw(l,A,across);raw(l,B,across);step(1);return;
        }
        switch(phase){
            case 2 -> {open(l,A,p);nativeBlock(l,false);step(3);}
            case 4 -> {if(tick-last>6){craft(l);step(5);}}
            case 6 -> {
                var menu=(CraftingMenu)p.f_36096_;
                menu.m_7648_(p,0);
                ok(number(FieldKit.CORE.get())==1 && menu.m_38853_(0).m_7993_().m_41619_(),"one crafted core");
                for(int i=1;i<=9;i++)if(!menu.m_38853_(i).m_7993_().m_41619_())throw new AssertionError("recipe input "+i);
                p.m_6915_();l.m_7471_(desk,false);
                for(int i=0;i<36;i++)if(get(i).m_150930_(FieldKit.CORE.get()))p.m_150109_().f_35977_=i;
                // Move the actual output into the first hotbar slot.
                int slot=p.m_150109_().f_35977_;
                var value=get(slot);p.m_150109_().m_6836_(slot,ItemStack.f_41583_);p.m_150109_().m_6836_(0,value);
                p.m_150109_().f_35977_=0;p.f_36095_.m_182423_();
                ok(!active(l,A) && !active(l,B),"owning a core gives no access");step(7);
            }
            case 9 -> {
                if(!active(l,A))return;
                ok(!active(l,B) && number(FieldKit.CORE.get())==0 && p.f_36096_==p.f_36095_,"live use charged once and left other bench locked");
                put(0,"rf2_reticles:refit_core",2);click(p,A);
                ok(get(0).m_41613_()==2,"repeated interaction did not consume a second core");
                clear();p.f_36095_.m_182423_();step(10);
            }
            case 11 -> {p.m_8999_(l,1,0,1.92,0,25);step(12);}
            case 13 -> {p.m_8999_(l,-.50,0,.10,0,10);step(14);}
            case 15 -> {
                camera(l);open(l,A,p);nativeBlock(l,true);
                if(recording){
                    var launcher=com.tacz.guns.api.item.builder.GunItemBuilder.create()
                            .setId(new ResourceLocation("rf2:nano_gl")).setAmmoCount(5)
                            .setAmmoInBarrel(false).setFireMode(com.tacz.guns.api.item.gun.FireMode.AUTO).build();
                    p.m_150109_().m_6836_(0,launcher);
                    supply(4);put(7,"amethyst_shard",2);p.f_36095_.m_182423_();
                }
                step(16);
            }
            case 17 -> {if(tick-last>8){
                if(recording)ok(NanoGuide.fitted(get(0)) && number(FieldKit.GUIDE.get())==0
                        && number(type("copper_ingot"))==2 && number(type("amethyst_shard"))==1 && number(type("redstone"))==2,
                        "recorded guide paid once and fitted on server");
                open(l,B,p);nativeBlock(l,false);step(18);
            }}
            case 19 -> {if(tick-last>6){ok(active(l,A) && !active(l,B),"independent adjacent menus");log("PASS");done=true;}}
            case 71 -> afterLoad(l);
        }
    }
    // Optional silent, local framebuffer recording. All menu states and transactions are real.
    static final boolean recording=!again && flags.contains("film");
    static GunSmithTableScreen parent;
    static int recorded;
    static int waitFor(int now){
        if(recording)return switch(now){
            case 1 -> 66;
            case 5 -> 56;
            case 7 -> 160;
            case 10,12,14 -> 64;
            case 31 -> 22;
            case 32,33 -> 46;
            case 34,35,36 -> 32;
            default -> 13;
        };
        return now==1 || now==70?52:now==12 || now==14 || now==10?24:13;
    }
    static void record(Minecraft mc,int n)throws Exception{
        if(!recording || n==18 || n==19 || n==17 || n==0)return;
        if(recorded==0)java.nio.file.Files.createDirectory(BenchFilm.folder);
        if(recorded>=1260)throw new AssertionError("film overrun");
        String name=String.format(java.util.Locale.ROOT,"%04d_%02d_%03d.png",recorded++,n,age);
        BenchFilm.capture(mc,BenchFilm.folder.resolve(name));
    }
    static void showRefit(Minecraft mc,RefitScreen screen,int now)throws Exception{
        if(field(screen,"reply")==null || (boolean)field(screen,"pending"))return;
        if(now==36){
            ok((int)field(screen,"slot")==0 && NanoGuide.fitted(mc.f_91074_.m_150109_().m_8020_(0))
                    && mc.f_91074_.m_150109_().m_8020_(1).m_41619_(),"recorded guide installed on selected launcher");
            screen.m_7379_();parent.m_7379_();
            BenchFilm.flush();step(17);return;
        }
        var key=switch(now){
            case 31 -> "PART";
            case 32 -> "MAKE_GUIDE";
            case 33,35 -> "CONFIRM";
            case 34 -> "GUIDE";
            default -> throw new IllegalStateException();
        };
        ok(Ward.button(screen,key),"recorded input "+key+" from "+field(screen,"op"));
        step(now+1);
    }
    static void menu(Minecraft mc,GunSmithTableScreen table,boolean yes)throws Exception{
        int x=(int)call(RefitScreen.class,"ex",table)+23,y=(int)call(RefitScreen.class,"ey",table)+8;
        ok(RefitCore.granted(table.m_6262_())==yes,"client entry state "+yes);
        ok(MinecraftForge.EVENT_BUS.post(new ScreenEvent.MouseButtonPressed.Pre(table,x,y,0))==yes,"mouse region matches "+yes);
        ok((mc.f_91080_ instanceof RefitScreen)==yes,"refit screen "+yes);
        if(yes && recording){parent=table;return;}
        if(yes)mc.f_91080_.m_7379_();
        table.m_7379_();
    }
    static void client(Minecraft mc)throws Exception{
        if(done || phase==0 || mc.f_91074_==null || mc.f_91073_==null || mc.f_91065_==null)return;
        var s=mc.f_91080_;
        mc.f_91065_.m_93076_().m_93795_(false);
        mc.f_91066_.f_92062_=s==null && !(recording && (phase==7 || phase==9 || phase==10 && age<22));
        mc.f_91066_.m_231837_().m_231514_(phase==12?48:phase==14?53:36);
        for(String key:List.of("f_91507_","f_91508_")){
            var f=mc.f_91067_.getClass().getDeclaredField(key);f.setAccessible(true);f.setDouble(mc.f_91067_,8);
        }
        int now=phase;
        age++;
        record(mc,now);
        if(age<waitFor(now))return;
        if(recording && now>=31 && now<=36 && s instanceof RefitScreen refit){showRefit(mc,refit,now);return;}
        if(now==1 && s==null){
            ok(!active(mc.f_91073_,A) && !active(mc.f_91073_,B),"fresh client pair is stock");
            Ward.save(mc,"station-before");step(2);
        }else if((now==3||now==16||now==18) && s instanceof GunSmithTableScreen table){
            if(age==13){
                call(field(s,"filterList"),"setByHandSelected",false);
                table.m_6262_().requestRecipeSelection(new ResourceLocation("rf2:ammo/satchel"));
                table.m_7856_();
                var tabs=(java.util.Map<?,?>)field(s,"recipes");
                ok(tabs.values().stream().noneMatch(v->((List<?>)v).contains(guide)||((List<?>)v).contains(fuse)),
                        "all "+tabs.size()+" native categories exclude components");
                var list=(List<?>)field(s,"selectedRecipeList");
                ok(!list.contains(fuse)&&!list.contains(guide),"no native part recipe");
                int i=list.indexOf(new ResourceLocation("rf2:ammo/satchel"));
                ok(i>=0,"stock satchel remains "+field(s,"selectedType"));table.setIndexPage(i/6);table.m_7856_();
                int x=s.f_96543_/2-172+169,y=s.f_96544_/2-93+74+17*(i%6);
                s.m_6375_(x,y,0);s.m_6348_(x,y,0);return;
            }
            if(age<(recording && now!=18?(now==16?170:55):22))return;
            Ward.save(mc,now==3?"station-closed":now==16?"station-open":"station-neighbor");
            menu(mc,table,now==16);step(recording && now==16?31:now+1);
        }else if(now==5 && s instanceof CraftingScreen){
            Ward.save(mc,"core-recipe");step(6);
        }else if(now==7 && s==null && mc.f_91074_.m_21205_().m_150930_(FieldKit.CORE.get())){
            var result=mc.f_91072_.m_233732_(mc.f_91074_,InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.m_82512_(H),Direction.NORTH,H,false));
            if(recording)mc.f_91074_.m_6674_(InteractionHand.MAIN_HAND);
            log("STATION client use "+result);step(9);
        }else if((now==10||now==12||now==14||now==70) && s==null){
            ok(active(mc.f_91073_,A) && !active(mc.f_91073_,B),"correct client BE after "+now);
            Ward.save(mc,now==10?"station-after":now==12?"station-tool":now==14?"station-pair":"station-reload");
            step(now+1);
        }
    }
}
