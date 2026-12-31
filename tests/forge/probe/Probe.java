package localqa;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import java.util.*;
import java.lang.reflect.*;
import rf2.reticles.*;
@Mod("localqa")
public class Probe {
    static final List<String> flags=Arrays.asList(System.getProperty("rf2.lab","").split(","));
    static int tick,clientTick;
    static volatile boolean done;
    static boolean bound;
    static void ok(boolean result,String message){if(!result)throw new AssertionError(message); log(message);}
    static void log(String s){System.out.println("RFTEST "+s);}
    static Class<?> rf(String name)throws Exception{return Class.forName("rf2.reticles."+name);}
    static Object call(Object obj,String name,Object... args)throws Exception{
        Class<?> c=obj instanceof Class<?> cl?cl:obj.getClass();
        for(Method method:c.getDeclaredMethods())if(method.getName().equals(name)&&method.getParameterCount()==args.length){
            method.setAccessible(true);
            try{return method.invoke(obj instanceof Class<?>?null:obj,args);}catch(IllegalArgumentException ex){}
        }
        throw new NoSuchMethodException(c+" "+name);
    }
    static Object field(Object obj,String name)throws Exception{
        Class<?> c=obj instanceof Class<?> cl?cl:obj.getClass();Field f=c.getDeclaredField(name);f.setAccessible(true);return f.get(obj instanceof Class<?>?null:obj);
    }
    public Probe(){
        // This is a fixture mod for a disposable world. Refuse ordinary launcher profiles.
        var dir=java.nio.file.Path.of("").toAbsolutePath().normalize();
        String nonce=System.getProperty("rf2.qa.session","");
        if(!nonce.matches("[0-9a-f]{32}") || !java.nio.file.Files.isRegularFile(dir.resolve(".rf2-"+nonce)))
            throw new IllegalStateException("Use tests/forge/run.py in an isolated RF2 test directory.");

        MinecraftForge.EVENT_BUS.addListener(this::server);
        MinecraftForge.EVENT_BUS.addListener(Balance::blasts);
        MinecraftForge.EVENT_BUS.addListener(Balance::round);
        MinecraftForge.EVENT_BUS.addListener(Live::watch);
        MinecraftForge.EVENT_BUS.addListener(Pilot::launch);
        MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST,Pilot::damage);
        MinecraftForge.EVENT_BUS.addListener(SpiderRun::damage);
        MinecraftForge.EVENT_BUS.addListener(Bank::observe);
        if(DrumTrial.enabled)MinecraftForge.EVENT_BUS.addListener(DrumTrial::render);
        if(flags.contains("bravo") && flags.contains("transfers")){
            MinecraftForge.EVENT_BUS.addListener(Viewer::remotePlayer);
            MinecraftForge.EVENT_BUS.addListener(Viewer::remoteFrame);
        }
        if(HandsTrial.enabled){
            MinecraftForge.EVENT_BUS.addListener(HandsTrial::orbit);
            MinecraftForge.EVENT_BUS.addListener(HandsTrial::player);
            MinecraftForge.EVENT_BUS.addListener(HandsTrial::film);
        }
        if(RotorTrial.enabled){MinecraftForge.EVENT_BUS.addListener(RotorTrial::render);MinecraftForge.EVENT_BUS.addListener(RotorTrial::film);}
        if(TravelTrial.enabled){MinecraftForge.EVENT_BUS.addListener(TravelTrial::birth);MinecraftForge.EVENT_BUS.addListener(FuseTrial::blast);}
        if(GuideTrial.enabled){
            MinecraftForge.EVENT_BUS.addListener(GuideTrial::observe);
            MinecraftForge.EVENT_BUS.addListener(FuseTrial::blast);
        }
        if(ImpactTrial.enabled)MinecraftForge.EVENT_BUS.addListener(ImpactTrial::damage);
        if(flags.contains("botimpact")){
            MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST,ImpactTrial::arenaBlast);
            MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST,true,ImpactTrial::arenaDamage);
        }
        if(flags.contains("lanes") || flags.contains("botimpact") || ImpactTrial.enabled)MinecraftForge.EVENT_BUS.addListener(FuseTrial::blast);
        if(flags.contains("corner"))MinecraftForge.EVENT_BUS.addListener(Elbow::veto);
        if(flags.contains("fallresume"))MinecraftForge.EVENT_BUS.addListener(FallSave::load);
        if(flags.contains("corner") || flags.contains("twins") || flags.stream().anyMatch(x->x.startsWith("fuse"))){
            MinecraftForge.EVENT_BUS.addListener(FuseTrial::seen);
            MinecraftForge.EVENT_BUS.addListener(FuseTrial::blast);
        }
        if(flags.contains("migrate")||flags.contains("revisit")){
            MinecraftForge.EVENT_BUS.addListener(UpgradeTrial::join);
            MinecraftForge.EVENT_BUS.addListener(UpgradeTrial::blast);
        }
        if(flags.contains("crowd") || flags.contains("crowdcheck"))MinecraftForge.EVENT_BUS.addListener(Crowd::render);
        if(flags.contains("fallresume")||flags.contains("contact")||flags.contains("revisit") || flags.contains("crowd") || flags.contains("crowdcheck"))MinecraftForge.EVENT_BUS.addListener(ContactTrial::detonate);
        if(flags.contains("angles"))MinecraftForge.EVENT_BUS.addListener(Angles::veto);
        MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST,Arsenal::observe);
        MinecraftForge.EVENT_BUS.addListener(this::client);
    }
    void server(TickEvent.LevelTickEvent e){
        if(done || e.phase!=TickEvent.Phase.END || !(e.level instanceof ServerLevel l) || l.m_6907_().isEmpty() || l!=l.m_7654_().m_129783_())return;
        try{
            if(flags.contains("host") && !bound){
                var addr=java.net.InetAddress.getByAddress(new byte[]{127,0,0,1});
                int port=Integer.getInteger("rf2.localport");
                if(!addr.isLoopbackAddress()||port<1024||port>65535)throw new IllegalArgumentException();
                var integrated=l.m_7654_();
                if(!(integrated instanceof net.minecraft.client.server.IntegratedServer))throw new IllegalStateException();
                integrated.m_129985_(false);integrated.m_129919_().m_9711_(addr,port);
                bound=true; log("PAIR_READY");
            }
            if(flags.contains("host")&&l.m_6907_().size()<2)return;
            ServerPlayer p=l.m_6907_().get(0);
            if(++tick==22){
                log("world ready, affiliation "+call(Combat.class,"allegiance",p));
                ok((field(rf("Arena"),"API")!=null)==(flags.contains("bot")||flags.contains("ap")),"optional bot bridge");
                ok((field(rf("Squads"),"API")!=null)==flags.contains("ftb"),"optional FTB bridge");
                if(flags.contains("ftb"))ok(call(rf("Squads"),"id",p)!=null,"FTB team lookup");
            }
            if(flags.contains("upgrade")&&tick==26){
                var v=com.tacz.guns.api.TimelessAPI.getCommonGunIndex(new net.minecraft.resources.ResourceLocation("rf2","pistol")).orElseThrow().getGunData().getBulletData().getDamageAmount();
                ok(v==7.75f,"preserved 1.0.0 override damage "+v);
            }
            if(flags.contains("settings")&&tick==26){
                for(var row:Map.of("EFFECTS",false,"SPIDERS",true,"DRONES",2,"RAIL_LOCK",23,"RAIL_ERROR",2.25,"ALL_PACKS",true,"BREAK_BLOCKS",false,
                        "IMPACT",.85,"BREACH",1.15,"RAIL_CUTS",3).entrySet()){
                    var v=((net.minecraftforge.common.ForgeConfigSpec.ConfigValue<?>)field(CombatConfig.class,row.getKey())).get();
                    ok(v.equals(row.getValue()),"Forge read editor "+row.getKey()+"="+v);
                }
            }
            if(flags.contains("pilot")){Pilot.run(l,p);return;}
            if(flags.contains("perforation")||flags.contains("oldport")||flags.contains("stockport")){
                PerforationRange.test(l,p);
                if(tick==PerforationRange.END){done=true;log("PASS");}
                return;
            }
            if(flags.contains("drill")||flags.contains("olddrill")||flags.contains("close")){
                Drill.test(l,p);
                if(tick==Drill.END){done=true;log("PASS");}
                return;
            }
            if(flags.contains("pressure")){
                Pressure.test(l,p);
                if(tick==Pressure.END){done=true;log("PASS");}
                return;
            }
            if(flags.contains("angles")){
                Angles.test(l,p);
                if(tick==100){done=true;log("PASS");}
                return;
            }
            if(flags.contains("rack")){RackTrial.server(l,p);return;}
            if(StationTrial.enabled){StationTrial.server(l,p);return;}
            if(flags.contains("modules")){ModuleTrial.server(l,p);return;}
            if(DrumTrial.enabled){DrumTrial.server(l,p);return;}
            if(RotorTrial.enabled){RotorTrial.server(l,p);return;}
            if(TravelTrial.enabled){TravelTrial.server(l,p);return;}
            if(GuideTrial.enabled){GuideTrial.run(l,p);return;}
            if(flags.contains("pocket") || flags.contains("ward") || flags.contains("compact")){Ward.server(l,p);return;}
            if(flags.contains("migrate")||flags.contains("revisit")){UpgradeTrial.run(l,p);return;}
            if(flags.contains("loadout")){LoadoutTrial.server(l,p);return;}
            if(flags.contains("kit") || flags.contains("sightline")){KitTrial.server(l,p);return;}
            if(flags.contains("contact")){ContactTrial.run(l,p);return;}
            if(flags.contains("fallstart")||flags.contains("fallresume")){FallSave.run(l,p);return;}
            if(flags.contains("botimpact")){ImpactTrial.bots(l,p);return;}
            if(ImpactTrial.enabled){ImpactTrial.run(l,p);return;}
            if(flags.contains("corner")){Elbow.test(l,p);return;}
            if(flags.contains("crowd") || flags.contains("crowdcheck")){Crowd.run(l,p);return;}
            if(flags.contains("prices") || flags.contains("rapid")){PriceTrial.run(l,p);return;}
            if(flags.contains("twins")){TwinTrial.run(l,p);return;}
            if(flags.contains("batch") || flags.contains("batchsmall") || flags.contains("dense")){BatchTrial.server(l,p);return;}
            if(flags.contains("handover")){Handover.server(l,p);return;}
            if(flags.contains("lanes")){BankFilm.run(l,p);return;}
            if(flags.contains("panels")){Panels.server(l,p);return;}
            if(flags.contains("bench")){Bench.run(l,p);return;}
            if(flags.contains("gallery")){Gallery.test(l,p);return;}
            if(flags.contains("breach")){
                Breaches.test(l,p);
                if(tick==Breaches.END){done=true;log("PASS");}
                return;
            }
            if(Balance.selected())Balance.run(l,p);
            if(flags.contains("range"))Range.run(l,p);
            if(flags.contains("cover"))Cover.test(l,p);
            if(flags.contains("tactics"))Cs.run(l,p);
            if(flags.contains("wall"))Cover.match(l,p);
            if(flags.contains("host"))Pair.run(l,p);
            if(flags.contains("live"))Live.run(l,p);
            if(flags.contains("modes"))Modes.run(l,p);
            if(flags.contains("spider"))SpiderRun.run(l,p);
            if(flags.contains("bank"))Bank.run(l,p);
            if(flags.stream().anyMatch(x->x.startsWith("fuse"))){FuseTrial.run(l,p);return;}
            if(flags.contains("arsenal"))Arsenal.run(l,p);
            int end=Balance.selected()?Balance.END:flags.contains("arsenal")?616:flags.contains("bank")?948:flags.contains("spider")?264:flags.contains("modes")?30:flags.contains("live")?665:flags.contains("host")?(flags.contains("chunks")?865:515):flags.contains("wall")?724:flags.contains("tactics")?214:flags.contains("cover")?(flags.contains("savecase")?110:flags.contains("reuse")?657:790):flags.contains("range")?170:60;
            if(tick==end){done=true;log("PASS");}
        }catch(Throwable err){log("FAIL "+err);err.printStackTrace();done=true;}
    }
    String seen="";
    void client(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.m_91087_();var screen=mc.f_91080_;
        if(screen!=null && !seen.equals(screen.getClass().getName())){
            seen=screen.getClass().getName();
            String title=screen.m_96636_().getString();
            log("SCREEN "+seen+" "+title);
            for(var el:screen.m_6702_())if(el instanceof net.minecraft.client.gui.components.Button button){
                String t=button.m_6035_().getString();
                log("BUTTON "+t);
                if(seen.endsWith("OnboardingScreen") && t.equals("以后再说")){button.m_5691_();break;}
                if((seen.contains("ConfirmExperimental") || title.contains("实验性") || title.contains("Experimental"))
                    && (t.contains("我知道") || t.contains("I know") || t.equals("继续") || t.equals("Proceed"))){
                    button.m_5691_();break;
                }
            }
        }
        if(flags.contains("pocket") || flags.contains("ward") || flags.contains("compact") || flags.contains("loadout"))mc.m_91300_().m_94919_();
        if(flags.contains("host") || flags.contains("guest"))try{Pair.view(mc);}catch(Throwable err){log("view error "+err);err.printStackTrace();done=true;}
        if(flags.contains("rack"))try{RackTrial.client(mc);}catch(Throwable err){log("FAIL "+err);err.printStackTrace();done=true;}
        if(ImpactTrial.enabled)try{ImpactTrial.client(mc);}catch(Throwable err){log("FAIL "+err);err.printStackTrace();done=true;}
        if(StationTrial.enabled)try{StationTrial.client(mc);}catch(Throwable err){log("FAIL "+err);err.printStackTrace();done=true;}
        if(flags.contains("modules"))try{ModuleTrial.client(mc);}catch(Throwable err){log("FAIL "+err);err.printStackTrace();done=true;}
        if(DrumTrial.enabled)try{DrumTrial.client(mc);}catch(Throwable err){log("FAIL "+err);err.printStackTrace();done=true;}
        if(RotorTrial.enabled)try{RotorTrial.client(mc);}catch(Throwable err){log("FAIL "+err);err.printStackTrace();done=true;}
        if(TravelTrial.enabled)try{TravelTrial.client(mc);}catch(Throwable err){log("FAIL "+err);err.printStackTrace();done=true;}
        if(GuideTrial.enabled)try{GuideTrial.client(mc);}catch(Throwable err){log("FAIL "+err);err.printStackTrace();done=true;}
        if(flags.contains("loadout"))try{LoadoutTrial.client(mc);}catch(Throwable err){log("FAIL "+err);err.printStackTrace();done=true;}
        if(flags.contains("pocket") || flags.contains("ward") || flags.contains("compact"))try{Ward.client(mc);}catch(Throwable err){log("FAIL "+err);err.printStackTrace();done=true;}
        if(flags.contains("gallery"))try{Gallery.view(mc);}catch(Throwable err){log("FAIL "+err);err.printStackTrace();done=true;}
        if(flags.contains("crowd") || flags.contains("crowdcheck"))try{Crowd.client(mc);}catch(Throwable e1){log("FAIL "+e1);done=true;}
        if(flags.contains("prices") || flags.contains("rapid"))try{PriceTrial.client();}catch(Throwable e1){log("FAIL "+e1);e1.printStackTrace();done=true;}
        if(flags.contains("batch") || flags.contains("batchsmall") || flags.contains("dense"))try{BatchTrial.client(mc);}catch(Throwable e1){log("FAIL "+e1);e1.printStackTrace();done=true;}
        if(flags.contains("handover"))try{Handover.client(mc);}catch(Throwable e1){log("FAIL "+e1);e1.printStackTrace();done=true;}
        if(flags.contains("lanes"))try{BankFilm.client(mc);}catch(Throwable e1){log("FAIL "+e1);e1.printStackTrace();done=true;}
        if(flags.contains("panels"))try{Panels.client(mc);}catch(Throwable e1){log("FAIL "+e1);e1.printStackTrace();done=true;}
        if(flags.contains("pilot"))Pilot.client(mc);
        if(flags.contains("kit") || flags.contains("sightline"))try{KitTrial.client(mc);}catch(Throwable error){log("FAIL "+error);error.printStackTrace();done=true;}
        if(flags.contains("viewer"))try{Viewer.step(mc);}catch(Throwable error){log("FAIL "+error);error.printStackTrace();done=true;}
        if(++clientTick>(flags.contains("crowd")?57000:flags.contains("crowdcheck")?5900:flags.contains("viewer")?6800:flags.contains("pilot")?4900:flags.contains("host")?4600:3250) || done)mc.m_91395_();
    }
}
