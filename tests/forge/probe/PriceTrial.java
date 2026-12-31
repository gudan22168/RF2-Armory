package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import static localqa.Bench.*;
import com.tacz.guns.api.item.gun.FireMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import rf2.reticles.*;

/** An actual datapack reload during a live quote, inside a disposable world. */
final class PriceTrial {
    static Object prior;
    static CompletableFuture<Void> load;
    static volatile int stage;
    static int wait;
    static volatile int check,verified;
    static void client(){
        if(check==0 || check==verified || done)return;
        var id=new net.minecraft.resources.ResourceLocation("rf2","armory");
        var guns=com.tacz.guns.api.TimelessAPI.getAllClientGunIndex().stream().filter(r->"rf2".equals(r.getKey().m_135827_())).count();
        ok(guns==16 && com.tacz.guns.api.TimelessAPI.getClientBlockIndex(id).isPresent(),"post reload client 16 profiles + table, stage "+check);
        verified=check;
    }
    static void reload(String cfg)throws Exception{
        Files.writeString(Path.of("config/rf2-armory.json"),cfg);
        var server=w.m_7654_();load=server.m_129861_(server.m_129891_().m_10523_());stage++;
    }
    static void run(ServerLevel l,ServerPlayer actor)throws Exception{
        if(tick>480)throw new AssertionError("timed out at stage "+stage);
        if(tick==24){
            setup(l,actor);clear();place(l,ORIGIN);
            var gun=FuseTrial.gun(false,FireMode.AUTO);
            p.m_150109_().m_6836_(40,gun);
            put(0,"iron_ingot",7);put(1,"diamond",5);put(2,"rf2_reticles:satchel",6);
            put(3,"gold_ingot",4);put(4,"copper_ingot",2);put(5,"redstone",4);put(6,"lapis_lazuli",4);put(7,"emerald",5);
            p.f_36095_.m_38946_();
        }
        if(tick==34){
            open(l,ORIGIN,p);
            var bill=handle(request("MAKE",-1,1),"READY");
            ok((int)call(bill,"ticks")==10 && call(bill,"costs").toString().contains("iron_ingot, need=3, have=7"),"custom craft preview "+bill);
            buy("MAKE",-1,1);buy("FIT",40,1);
            ok(parts()==0 && NanoFuse.fitted(get(40)) && number(type("iron_ingot"))==4,"custom recipe deducted once, offhand fitted");
            bill=handle(request("CONVERT",-1,2),"READY");
            ok(call(bill,"costs").toString().contains("diamond, need=4, have=5") && (int)call(bill,"limit")==2,"fixed timed input and custom amount "+bill);
            buy("MAKE_GUIDE",-1,1);buy("FIT_GUIDE",40,1);
            ok(NanoGuide.fitted(get(40)) && NanoFuse.fitted(get(40)) && number(type("lapis_lazuli"))==1,
                    "custom module cost on fused offhand");
            prior=offer("CONVERT",-1,2);
            reload("""
              {"version":1,"field":{"nano_gl":{"bounce_ticks":120}},"recipes":{
              "ammo/short_fuse":{"materials":{"minecraft:gold_ingot":2}},
              "ammo/trajectory_module":{"materials":{"minecraft:emerald":2}},
              "refit/satchel_contact":{"materials":{"minecraft:redstone":2,"minecraft:copper_ingot":1}}}}
              """);
            return;
        }
        if(load==null || !load.isDone())return;
        load.join();
        if(++wait<60 && !(flags.contains("rapid") && stage==1))return;
        check=stage;
        if(verified!=stage)return;
        wait=0;
        ok(com.tacz.guns.api.TimelessAPI.getAllCommonGunIndex().stream().filter(r->"rf2".equals(r.getKey().m_135827_())).count()==16,
                "post reload server 16 profiles, stage "+stage);
        if(stage==1){
            handle(prior,"STALE");
            ok(number(type("diamond"))==5 && number(FieldKit.CHARGE.get())==6 && NanoFuse.fitted(get(40)),"live edits invalidate old bill without touching parts");
            var bill=handle(request("REMOVE",40,1),"READY");
            ok((int)call(bill,"ticks")==120,"live 120 tick stock delay");
            ok(NanoGuide.fitted(get(40)),"reload retains module");
            buy("REMOVE",40,1);
            ok(parts()==1 && !NanoFuse.fitted(get(40)) && number(type("gold_ingot"))==4,"detach ignores current recipe");
            ok(NanoGuide.fitted(get(40)),"remove only the fuse after reload");
            buy("REMOVE_GUIDE",40,1);buy("MAKE_GUIDE",-1,1);
            ok(number(FieldKit.GUIDE.get())==2 && number(type("emerald"))==3 && number(type("lapis_lazuli"))==1,
                    "module refunded and recrafted at the new price");
            buy("MAKE",-1,1);buy("CONVERT",-1,2);
            ok(parts()==2 && number(type("gold_ingot"))==2 && number(type("redstone"))==0
                    && number(type("copper_ingot"))==0 && number(FieldKit.SENSOR.get())==2 && number(FieldKit.CHARGE.get())==4,"live bill enforced");
            reload("""
                {"version":1,"field":{"nano_gl":{"bounce_ticks":4}},"recipes":{
                "refit/satchel_contact":{"materials":{"rf2_reticles:satchel":1}}}}
                """);
        }else{
            var bill=handle(request("FIT",40,1),"READY");
            ok((int)call(bill,"ticks")==120,"invalid attempt to override fixed base rejects whole file");
            ok((int)call(handle(request("CONVERT",-1,1),"MATERIALS"),"limit")==0,"previous price still active");
            done=true;log("PASS");
        }
    }
}
