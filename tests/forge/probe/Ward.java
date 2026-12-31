package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.client.gui.GunSmithTableScreen;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import rf2.reticles.*;

/** Real client layer, native table, actual packets and screenshots from the framebuffer. */
final class Ward {
    static volatile int stage,frame;
    static boolean opened,finished;
    static final boolean pocket=flags.contains("pocket");
    static int last;
    static Screen original,refit;
    static Object recipe;
    static void setupScene(ServerLevel l,ServerPlayer actor){
        setup(l,actor);
        for(int x=-6;x<=6;x++)for(int z=-2;z<10;z++)
            l.m_46597_(new BlockPos(x,-1,z),Blocks.f_50470_.m_49966_());
        for(int x=-6;x<=6;x++)for(int y=0;y<=6;y++){
            var block=Math.abs(x)%4==3?Blocks.f_50499_:y==3?Blocks.f_152555_:Blocks.f_50494_;
            l.m_46597_(new BlockPos(x,y,7),block.m_49966_());
        }
        p.m_8999_(l,.5,0,.5,0,0);
    }
    static void server(ServerLevel l,ServerPlayer actor)throws Exception{
        if(tick==24){setupScene(l,actor);p.m_143403_(GameType.CREATIVE);Bench.clear();}
        if(stage==2 && !opened){
            opened=true;
            p.m_143403_(GameType.SURVIVAL);Bench.clear();
            var b=FuseTrial.gun(false,FireMode.SEMI).m_41777_();
            var a=FuseTrial.gun(false,FireMode.AUTO);a.m_41714_(net.minecraft.network.chat.Component.m_237113_("Alpha"));
            ((IGun)a.m_41720_()).setCurrentAmmoCount(a,3);
            p.m_150109_().m_6836_(1,b);
            int first=pocket?23:2;
            Bench.put(first,"copper_ingot",1);Bench.put(first+1,"quartz",1);Bench.put(first+2,"redstone",5);
            Bench.put(first+3,"stone_pressure_plate",4);Bench.put(first+4,"rf2_reticles:satchel",4);
            if(pocket){
                for(int i=2;i<=8;i++)Bench.put(i,"stone",64);
                p.m_150109_().m_6836_(40,p.m_150109_().m_8020_(1));Bench.put(1,"stone",64);
            }
            // Populate the previously synthetic creative inventory before opening the real survival menu.
            p.f_36095_.m_182423_();last=tick;
        }
        if(opened && stage==2 && tick-last==58){Bench.place(l,Bench.ORIGIN);Bench.open(l,Bench.ORIGIN,p);}
        if(stage==14 && !finished){
            finished=true;
            ok(NanoFuse.fitted(Bench.get(0)) && !NanoFuse.fitted(Bench.get(pocket?40:1)) && Bench.parts()==0,"client fitted Alpha only");
            ok(Bench.number(FieldKit.SENSOR.get())==4 && Bench.number(FieldKit.CHARGE.get())==0,"client converted final batch");
            if(pocket){done=true;log("PASS");return;}
            ok(l.m_7471_(Bench.ORIGIN,false) && l.m_7702_(Bench.ORIGIN)==null,"bench removed before ADS");last=tick;
        }
        if(finished && tick-last>165){ok(stage>=17,"renderer finished");if(BenchFilm.enabled)BenchFilm.flush();done=true;log("PASS");}
        if(tick>(BenchFilm.enabled?1250:780))throw new AssertionError("visual timeout "+stage);
        frame=tick;
    }
    static void save(Minecraft mc,String name)throws Exception{
        try(var shot=Screenshot.m_92279_(mc.m_91385_())){
            shot.m_85066_(Path.of(name+".png"));
            log("PHOTO "+name+" width="+shot.m_84982_());
        }
    }
    static boolean button(Screen s,String id)throws Exception{
        for(var b:(List<?>)field(s,"buttons"))if(id.equals(""+call(b,"id")) && Boolean.TRUE.equals(call(b,"enabled"))){
            int x=(int)call(b,"x")+(int)call(b,"w")/2,y=(int)call(b,"y")+(int)call(b,"h")/2;
            s.m_6375_(x,y,0);s.m_6348_(x,y,0);return true;
        }
        return false;
    }
    static void auditTab(Minecraft mc)throws Exception{
        var screen=new CreativeModeInventoryScreen(mc.f_91074_,mc.f_91073_.m_246046_(),true);
        mc.m_91152_(screen);
        var tab=GunCatalog.ARMORY.get();
        var rows=tab.m_260957_();
        var ids=new LinkedHashSet<String>();
        for(var stack:rows){
            var key=call(GunCatalog.class,"id",stack);
            ids.add(key==null?String.valueOf(BuiltInRegistries.f_257033_.m_7981_(stack.m_41720_())):key.toString());
        }
        log("CATALOG "+ids);
        ok(rows.size()==28 && ids.size()==28 && !ids.contains("rf2:nicw_gl") && !ids.contains("rf2:shotgun_fire")
                && ids.contains("rf2:armory") && ids.contains("rf2_reticles:refit_core") && ids.contains("rf2_reticles:short_fuse") && ids.contains("rf2_reticles:trajectory_module") && ids.contains("rf2_reticles:satchel_contact"),
                "dedicated tab 14 weapons, 3 ammo, 7 throwables, 2 modules, table and core");
        int other=0,search=0;
        for(var t:CreativeModeTabs.m_257478_()){
            var key=BuiltInRegistries.f_279662_.m_7981_(t);
            if(key==null || !("tacz".equals(key.m_135827_()) || "search".equals(key.m_135815_())))continue;
            for(var stack:t.m_260957_()){
                var itemId=call(GunCatalog.class,"id",stack);
                if(itemId!=null && itemId.toString().startsWith("rf2:") || FieldKit.kind(stack)!=null || stack.m_150930_(FieldKit.FUSE.get()) || stack.m_150930_(FieldKit.GUIDE.get()) || stack.m_150930_(FieldKit.CORE.get())){
                    if("search".equals(key.m_135815_()))search++;else other++;
                }
            }
        }
        ok(other==0 && search==28,"old TaCZ tabs "+other+", search "+search);
        for(var page:(List<?>)field(screen,"pages"))if(((List<?>)call(page,"getVisibleTabs")).contains(tab)){
            call(screen,"setCurrentPage",page);break;
        }
        ok(((List<?>)call(call(screen,"getCurrentPage"),"getVisibleTabs")).contains(tab),"RF2 visible on selected creative page");
        call(screen,"m_98560_",tab);
        if(flags.contains("jei"))call(Class.forName("localqa.JeiProbe"),"verify");
    }
    static int wait;
    static boolean stock,previewed;
    static void advance(){stage++;wait=0;}
    static void client(Minecraft mc)throws Exception{
        if(frame<60||mc.f_91074_==null||done)return;
        Screen s=mc.f_91080_;
        mc.m_91300_().m_94919_();mc.f_91065_.m_93076_().m_93795_(false);
        if(stage==1 || stage>=2 && stage<14){
            // Move the synthetic hover position inside this QA screen only. No OS input.
            for(String key:List.of("f_91507_","f_91508_")){
                var a=mc.f_91067_.getClass().getDeclaredField(key);a.setAccessible(true);a.setDouble(mc.f_91067_,8);
            }
        }
        BenchFilm.sample(mc,stage,wait);
        if(stage==16)wait++;
        if(stage==0){if(s!=null)return;auditTab(mc);advance();return;}
        if(stage==1 && ++wait>=(BenchFilm.enabled?43:10)){
            save(mc,"creative");
            if(flags.contains("jei")){
                call(Class.forName("localqa.JeiProbe"),"showModule");stage=80;wait=0;return;
            }
            s.m_7379_();advance();return;
        }
        if(stage==80 && ++wait>=14){
            ok(s!=null && s.getClass().getName().startsWith("mezz.jei."),"JEI refit recipe visible");
            save(mc,"jei-refit");s.m_7379_();stage=81;wait=0;return;
        }
        if(stage==81 && ++wait>=4){if(s!=null)s.m_7379_();stage=2;wait=0;return;}
        if(stage==2){
            if(!stock && s==null && opened && frame-last>=43 && frame-last<57){save(mc,"stock");stock=true;}
            if(!(s instanceof GunSmithTableScreen) || ++wait<8)return;
            if(wait==8){
                save(mc,"filtered");
                var inv=mc.f_91074_.m_150109_();
                ok(inv.m_8020_(pocket?23:2).m_41613_()==1 && inv.m_8020_(pocket?25:4).m_41613_()==5,"materials synchronized before entering refits");
                call(field(s,"filterList"),"setByHandSelected",false);
                ((GunSmithTableScreen)s).m_7856_();
                var list=(List<?>)field(s,"selectedRecipeList");
                ok(list.stream().noneMatch(k->Refit.privateRecipe((net.minecraft.resources.ResourceLocation)k)),"native list excludes both parts");
                int row=list.indexOf(new net.minecraft.resources.ResourceLocation("rf2:ammo/shock_grenade"));
                ok(row>=0,"native recipe listed at RF2 table");
                var table=(GunSmithTableScreen)s;
                table.setIndexPage(row/6);
                table.m_7856_();
                int bx=s.f_96543_/2-172+169,by=s.f_96544_/2-93+74+17*(row%6);
                s.m_6375_(bx,by,0);s.m_6348_(bx,by,0);
                return;
            }
            if(wait<(BenchFilm.enabled?45:14))return;
            save(mc,"smith");
            original=s;recipe=field(s,"selectedRecipe");
            ok(((ItemStack)call(recipe,"getOutput")).m_150930_(FieldKit.SHOCK_ITEM.get()),"native grenade row selected");
            var costs=(it.unimi.dsi.fastutil.ints.Int2IntArrayMap)field(s,"playerIngredientCount");
            log("NATIVE BEFORE "+costs);
            ok(costs.size()==3 && costs.values().intStream().sum()==6,"native table saw copper and redstone");
            log("SMITH "+field(s,"selectedType")+" "+field(s,"selectedRecipeList"));
            int x=(int)call(RefitScreen.class,"ex",s)+23,y=(int)call(RefitScreen.class,"ey",s)+8;
            ok(MinecraftForge.EVENT_BUS.post(new ScreenEvent.MouseButtonPressed.Pre(s,x,y,0)),"entry clicked");
            advance();return;
        }
        if(stage>=3 && stage<14 && s instanceof RefitScreen){
            if(refit==null)refit=s;
            if(refit!=s)throw new AssertionError("workbench layer was replaced");
            var reply=field(s,"reply");
            if(reply==null || (boolean)field(s,"pending") || ++wait<6)return;
            if(BenchFilm.enabled && wait<BenchFilm.pause(stage))return;
            if(stage==6 && !previewed){
                // Finish the zoom button click before pressing the preview.
                if(BenchFilm.enabled && wait>28)BenchFilm.drag(s,wait-29);
                if(wait==BenchFilm.pause(stage)){
                    var stack=(ItemStack)field(s,"sample");
                    ok(NanoFuse.fitted(stack) && !NanoFuse.fitted(mc.f_91074_.m_21205_()),"preview isolated from real launcher");
                    ok(button(s,"ZOOM_IN") && (float)field(s,"magnify")>1,"zoom in on model");
                    if(BenchFilm.enabled)return;
                    int x=(int)field(s,"left")+58,y=(int)field(s,"top")+56;
                    s.m_6375_(x,y,0);s.m_7979_(x-16,y+3,0,-16,3);s.m_6348_(x-16,y+3,0);
                    ok((float)field(s,"turn")<-.1f,"rotate preview");
                    return;
                }
                if(wait<(BenchFilm.enabled?84:11))return;
                ok((float)field(s,"turn")<-.1f,"drag took effect");
                save(mc,"inspect");
                ok(button(s,"ZOOM_OUT") && button(s,"RESET") && (float)field(s,"magnify")==1 && (float)field(s,"turn")==0,"preview reset");
                wait=0;previewed=true;return;
            }
            if(stage==6 && !Languages.ready(mc,"install"))return;
            if(stage==10 && !Languages.ready(mc,"convert"))return;
            if(stage==12 && !Languages.ready(mc,"handover"))return;
            String state=String.valueOf(call(reply,"status"));
            log("UI step "+stage+" "+state+" "+call(reply,"costs"));
            String action=switch(stage){
                case 3 -> "PART";case 4,6,11 -> "CONFIRM";case 5 -> "PART";
                case 7 -> "NEXT";case 8 -> "PACKS";case 9 -> "MORE";case 10 -> "MAX";case 12 -> "MOUNT";case 13 -> "BACK";default -> "";
            };
            if(stage==3)save(mc,"missing");
            if(stage==4)save(mc,"craft");
            if(pocket && stage==5){
                var inventory=mc.f_91074_.m_150109_();
                ok(inventory.m_8020_(23).m_41619_() && inventory.m_8020_(24).m_41619_()
                        && inventory.m_8020_(25).m_41613_()==4 && inventory.f_35974_.stream().filter(item->item.m_150930_(FieldKit.FUSE.get()))
                            .mapToInt(ItemStack::m_41613_).sum()==1,
                        "main inventory synced during open workbench");
            }
            if(pocket && stage==12)ok((boolean)field(s,"mountOffered"),"last in main inventory offers explicit handover");
            if(stage==5){
                ok("MATERIALS".equals(state) && "MAKE".equals(""+field(s,"op"))
                        && ((List<?>)field(s,"ingredients")).size()==3,"made a fuse, stayed on its live recipe");
                save(mc,"crafted");
            }
            if(stage==6)save(mc,"install");
            if(stage==7){
                ok("READY".equals(state) && "REMOVE".equals(""+field(s,"op")) && (boolean)field(s,"showApplied")
                        && NanoFuse.fitted(mc.f_91074_.m_21205_()),"fitted model stays visible, removal priced");
                save(mc,"installed");
            }
            if(stage==8)save(mc,"second");
            if(stage==10)save(mc,"conversion");
            if(stage==12){
                ok("MATERIALS".equals(state) && "CONVERT".equals(""+field(s,"op")) &&
                        (int)field(s,"quantity")==1 && ((List<?>)field(s,"ingredients")).size()==3 &&
                        (boolean)field(s,"mountOffered") && !button(s,"CONFIRM"),
                        "last pack offers inline switch under the bill");
                save(mc,"switch");
            }
            if(stage==13){
                ok(LoadoutTrial.choice().equals("satchel_contact") && !button(s,"MOUNT")
                    && ((List<?>)field(s,"ingredients")).size()==3,"switch preserves original controls and materials");
                save(mc,"switched");
            }
            if(stage==6 || stage==4 || stage==11)ok("READY".equals(state),"can confirm "+stage);
            if(stage==5 || stage==7 || stage==12)
                ok(refit==s && !"DONE".equals(state),"same refit screen after action "+stage);
            if(!button(s,action))throw new AssertionError("no "+action+" on "+stage);
            if(stage==13){
                ok(mc.f_91080_==original && field(original,"selectedRecipe")==recipe,"original recipe preserved on return");
                var costs=(it.unimi.dsi.fastutil.ints.Int2IntArrayMap)field(original,"playerIngredientCount");
                log("NATIVE AFTER "+costs);
                ok(costs.values().intStream().sum()==0,"native material counts refreshed on return");
                mc.f_91080_.m_7379_();
            }
            advance();
            return;
        }
        if(stage>=14 && finished && s==null){
            int t=frame-last;
            if(stage==14 && t>=35){
                log("bench after removal "+mc.f_91073_.m_8055_(Bench.ORIGIN));save(mc,"short");advance();}
            var local=com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator.fromLocalPlayer(mc.f_91074_);
            if(t>40 && t<100){
                com.tacz.guns.client.input.AimKey.setControllerAimDown(true);
                local.aim(true);
            }
            if(stage==15 && t>=86 && (local.getClientAimingProgress(1)>.95f || t>=99)){
                log("view inGame="+com.tacz.guns.util.InputExtraCheck.isInGame()+" pointer="+mc.f_91067_.m_91600_()+" focused="+mc.m_91302_());
                save(mc,"sight");
                ok(local.getClientAimingProgress(1)>.95f,"ADS physically raised "+local.getClientAimingProgress(1));
                advance();
            }
            if(t>=100 && t<106){
                com.tacz.guns.client.input.AimKey.setControllerAimDown(false);local.aim(false);
            }
            if(t>=106)mc.f_91066_.m_92157_(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            if(stage==16 && t>=136){save(mc,"third");advance();}
        }
    }
}
