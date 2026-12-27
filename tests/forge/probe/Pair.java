package localqa;
import static localqa.Probe.*;
import static localqa.Range.*;
import static localqa.Cs.*;
import java.util.*;
import rf2.reticles.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.core.BlockPos;

public final class Pair {
    static ServerPlayer q;
    static volatile boolean received,redDot;
    static boolean connected,wasHostile,wasSafe,scarReceived,scarCleared;
    static Object group;
    static int attempt,elapsed;
    static void connect(Minecraft mc){
        String url="127.0.0.1:"+Integer.getInteger("rf2.localport");
        log("loopback join "+(++attempt));
        net.minecraft.client.gui.screens.ConnectScreen.m_278792_(new net.minecraft.client.gui.screens.TitleScreen(),mc,
            net.minecraft.client.multiplayer.resolver.ServerAddress.m_171864_(url),
            new net.minecraft.client.multiplayer.ServerData("Local QA",url,false),false);
    }
    static SpiderBomb deployed;
    static Object api(String id)throws Exception{
        return call(Class.forName("dev.ftb.mods."+id+".api."+(id.equals("ftbteams")?"FTBTeamsAPI":"FTBChunksAPI")),"api");
    }
    static Object invoke(Object obj,String name,Object...args)throws Exception{
        for(var method:obj.getClass().getMethods())if(method.getName().equals(name)&&method.getParameterCount()==args.length)
            try{return method.invoke(obj,args);}catch(IllegalArgumentException ex){}
        throw new IllegalArgumentException(name);
    }
    static Object squad(ServerPlayer actor)throws Exception{return call(rf("Squads"),"id",actor);}
    static void contact(boolean hostile)throws Exception{
        var view=((Map<?,?>)field(rf("IffSync"),"VIEWS")).get(p);
        log("contact p="+p.m_21205_()+" q="+q.m_21205_()+" qID="+q.m_19879_()+" seat="+seat(q)+" server="+Combat.relation(p,q)+" active="+(view==null?"null":field(view,"active")+" sent="+Arrays.toString((int[])field(view,"sent")))+" spec="+q.m_5833_()+" god="+q.m_7500_()+" hidden="+q.m_20145_());
        ok(received && redDot==hostile,"host HUD client contact "+redDot+" expected "+hostile+" tick="+tick);
    }
    static void shot(boolean hit)throws Exception{
        q.m_21153_(q.m_21233_());float previous=q.m_21223_();q.f_19802_=0;q.m_20256_(Vec3.f_82478_);
        q.m_8999_(w,.5,0,6.5,180,0);
        var b=ammo(p,new Vec3(.5,1.15,1.6),new Vec3(0,0,10));
        b.m_8119_();
        log("actual pvp health "+q.m_21223_()+" stop="+b.m_213877_()+" vanilla="+p.m_7099_(q)+" decision="+Combat.relation(p,q));
        ok(b.m_213877_() && (q.m_21223_()<previous)==hit,"pvp impacted damage="+hit);
    }
    static void zap(boolean hit)throws Exception{
        q.m_21219_();
        grenade(p,FieldKit.Kind.SHOCK,new Vec3(.5,1.2,6.45));
        ok(q.m_21023_(FieldKit.SHOCK.get())==hit,"client disorientation "+hit);
        var slow=q.m_21124_(net.minecraft.world.effect.MobEffects.f_19597_);
        ok(hit ? slow!=null && slow.m_19564_()==0 && slow.m_19557_()==q.m_21124_(FieldKit.SHOCK.get()).m_19557_() :
            slow==null,"remote player shock slow "+hit);
        q.m_21219_();
    }
    static SpiderBomb deploy(ServerPlayer owner)throws Exception{
        var items=new ItemStack(FieldKit.DUELIST.get());
        boolean ok=(boolean)call(SpiderBomb.class,"launch",w,owner,items,new Vec3(1,0,0));
        var list=w.m_45976_(SpiderBomb.class,owner.m_20191_().m_82400_(1.2));
        ok(ok&&!list.isEmpty(),"owner deployment "+list.size());
        return list.get(list.size()-1);
    }
    static void match()throws Exception{
        world=cs("server.BotWorldData");d=call(world,"get",w);m=field(d,"match");
        var enumClass=cs("entity.BotTeam");
        R=field(enumClass,"RED");B=field(enumClass,"BLUE");N=field(enumClass,"NEUTRAL");
        Object reg=field(d,"teamSpawns");
        call(reg,"add",R,"minecraft:overworld",new BlockPos(-3,0,1),0f);
        call(reg,"add",B,"minecraft:overworld",new BlockPos(2,0,16),180f);
        call(d,"beginIndependentSession");set(m,"enabled",true);
        side(p,R);side(q,B);call(m,"enroll",p);call(m,"enroll",q);
    }
    static void run(ServerLevel l,ServerPlayer player)throws Exception{
        if(tick==25){
            setup(l,player);
            q=w.m_6907_().stream().filter(x->x!=p).findFirst().orElseThrow();
            q.m_143403_(GameType.SURVIVAL);
            q.m_8999_(w,.5,0,6.5,180,0);
            q.m_21051_(Attributes.f_22276_).m_22100_(500);q.m_21153_(500);
            equip(p,"pistol",null); equip(q,"precision_rifle",null);
            log("two pilots "+p.m_6302_()+" "+q.m_6302_());
            ok(!squad(p).equals(squad(q))&&Combat.relation(p,q)==Combat.Relation.OTHER,"initial FTB personal teams");
        }
        if(tick==36){
            q.m_143403_(GameType.CREATIVE);
            ok(Combat.relation(p,q)==Combat.Relation.BLOCKED,"temporary creative pilot correctly protected");
        }
        if(tick==46){
            q.m_143403_(GameType.SURVIVAL);
            q.m_8999_(w,.5,0,6.5,180,0);
        }
        if(tick==70){
            contact(true);shot(true);zap(true);
            var teams=invoke(api("ftbteams"),"getManager");
            group=invoke(teams,"createParty",p,"RF2QA");
            invoke(group,"invite",p,List.of(q.m_36316_()));
            invoke(group,"join",q);
            ok(squad(p).equals(squad(q)) && Combat.relation(p,q)==Combat.Relation.FRIEND,"FTB party invite and join");
        }
        if(tick==95){
            contact(false);shot(false);zap(false);
            flag("FTB",false);
            ok(Combat.relation(p,q)==Combat.Relation.OTHER,"config disable FTB");
            flag("FTB",true);
            deployed=deploy(p);
            ok(!(boolean)call(deployed,"enemy",p,q),"duel spider ignores FTB squad");
            flag("SPIDERS",false);
            ok((boolean)call(deployed,"enemy",p,q) && Combat.relation(p,q).direct(),"spider protection independently off");
            flag("SPIDERS",true);
        }
        if(tick==111){
            match();
            log("entered match "+seat(p)+" "+seat(q));
            ok(squad(p).equals(squad(q))&&Combat.relation(p,q)==Combat.Relation.OTHER,"enemy match overrides FTB");
        }
        if(tick==112)ok((boolean)field(deployed,"disarmed"),"prior outside spider safe at first tick");
        if(tick==131){
            contact(true);shot(true);zap(true);
            deployed=deploy(p);
            ok((boolean)call(deployed,"enemy",p,q),"duel spider tracks opposition");
        }
        if(tick==137){
            var bullet=ammo(p,new Vec3(.5,1.15,1.6),new Vec3(0,0,10));
            q.m_21153_(q.m_21233_());float previous=q.m_21223_();q.f_19802_=0;
            side(q,R);bullet.m_8119_();log("switched q:"+Combat.relation(p,q)+" hp="+previous+"->"+q.m_21223_()+" removed="+bullet.m_213877_());
            ok(Combat.relation(p,q)==Combat.Relation.FRIEND&&bullet.m_213877_()&&q.m_21223_()==previous,"joined same side before impact");
        }
        if(tick==152){
            contact(false);shot(false);zap(false);
            ok(!(boolean)field(deployed,"disarmed"),"target switch keeps owner device armed");
            var bullet=ammo(p,new Vec3(.5,1.15,1.6),new Vec3(0,0,10));
            q.m_21153_(q.m_21233_());float previous=q.m_21223_();q.f_19802_=0;
            side(p,B);bullet.m_8119_();
            ok(Combat.relation(p,q)==Combat.Relation.OTHER&&q.m_21223_()<previous,"shooter changed to opposition before impact");
        }
        if(tick==153)ok((boolean)field(deployed,"disarmed"),"switched owner device safely disarmed");
        if(tick==167){
            contact(true);
            side(q,N);
            ok(seat(p)!=null&&seat(q)==null&&Combat.relation(p,q)==Combat.Relation.FRIEND,"outside player falls back to FTB");
        }
        if(tick==185){
            contact(false);shot(false);zap(false);
            set(m,"enabled",false);
            side(p,N);
            ok(Combat.relation(p,q)==Combat.Relation.FRIEND,"end match party safe");
            invoke(group,"leave",q.m_20148_());
        }
        if(tick==208){contact(true);shot(true);ok(!squad(p).equals(squad(q)),"left party live");}
        if(flags.contains("chunks"))claims();
        else if(tick>=235 && tick<510)waves();
    }

    // Real remote player. Only change affiliation between blasts. Do not
    // reset the victim's immunity, velocity or HP during a measured volley.
    static float firstHp;
    static void waves()throws Exception{
        int index=(tick-235)/55,age=(tick-235)%55;
        boolean sticky=index!=4;
        boolean before=index==0 || index==1 || index==4;
        boolean after=index==0 || index==2 || index==4;
        if(age==0){
            w.m_6188_().m_6546_(p.m_6302_(),red);
            w.m_6188_().m_6546_(q.m_6302_(),before?blue:red);
            q.m_8999_(w,.5,0,6.5,180,0);q.m_21153_(500);q.m_20256_(Vec3.f_82478_);
            equip(p,"mkap97",sticky?com.tacz.guns.api.item.gun.FireMode.AUTO:com.tacz.guns.api.item.gun.FireMode.SEMI);
        }
        if(age==4){
            ok((Combat.relation(p,q)==Combat.Relation.OTHER)==before,"first wave allegiance "+index);
            for(int n=0;n<5;n++){
                var velocity=new Vec3(0,0,3);
                var b=ammo(p,new Vec3(.5,1,4.5),velocity);
                b.getRandom().m_188584_(1000L+n);b.m_20256_(velocity);
            }
        }
        if(age==(sticky?33:24)){
            firstHp=q.m_21223_();
            ok((firstHp<500)==before,"first wave allowed="+before+" hp="+firstHp);
            if(before!=after)w.m_6188_().m_6546_(q.m_6302_(),after?blue:red);
            ok((Combat.relation(p,q)==Combat.Relation.OTHER)==after,"second wave allegiance "+index);
        }
        if(age==47)ok((q.m_21223_()<firstHp)==after,
            "remote MKAP "+index+" first="+before+" second="+after+" hp="+firstHp+"->"+q.m_21223_());
    }
    static void claims()throws Exception{
        BlockPos spot=new BlockPos(24,1,5);
        if(tick==215){
            var mgr=invoke(api("ftbchunks"),"getManager");
            var data=invoke(mgr,"getOrCreateData",p);
            Object location=Class.forName("dev.ftb.mods.ftblibrary.math.ChunkDimPos").getConstructor(net.minecraft.world.level.Level.class,BlockPos.class).newInstance(w,spot);
            Object result=invoke(data,"claim",p.m_20203_(),location,false);
            log("owner claim "+result);
            ok(invoke(mgr,"getChunk",location)!=null,"registered private claim");
            Cover.build(spot);
            flag("BREAK_BLOCKS",true);
            var point=new Vec3(24.5,1.5,5);
            var incoming=new Vec3(0,0,2.1);
            Cover.mark(spot,q,"sniper_rifle",-1);
            Cover.mark(spot,q,"railgun",-1);
            Breaches.rocket(q,"wasp",point,incoming);
            ok(Cover.scar(spot)==null&&!Cover.gone(spot),"stranger denied claim terrain");
            var dummy=husk(20,.5);
            Cover.mark(spot,dummy,"sniper_rifle",-1);
            Cover.mark(spot,dummy,"railgun",-1);
            Breaches.rocket(dummy,"wasp",point,incoming);
            ok(Cover.scar(spot)==null&&!Cover.gone(spot),"mob denied claim terrain");
            var destroy=com.tacz.guns.config.common.AmmoConfig.EXPLOSIVE_AMMO_DESTROYS_BLOCK;
            boolean initial=destroy.get();
            try {
                destroy.set(true);
                satchel(q,Vec3.m_82512_(spot));
                ok(Cover.scar(spot)==null&&!Cover.gone(spot),"stranger charge denied claim terrain");
            } finally {destroy.set(initial);}
            Cover.mark(spot,p,"sniper_rifle",-1);
            ok(Cover.size(spot)>0,"owner can mark claim");
            Breaches.rocket(p,"wasp",point.m_82520_(.13,0,0),incoming);
            ok(Cover.size(spot)>900&&!Cover.gone(spot),"owner can open reversible rocket scar");
            log("owner mask "+Cover.size(spot));
        }
        if(tick==244)ok(scarReceived,"host received real surfaces");
        if(tick==842){
            ok(scarCleared && Cover.scar(spot)==null && !Cover.gone(spot),"server + local client recovered after 600t");
        }
    }
    static void view(Minecraft mc)throws Exception{
        if(mc.f_91074_!=null && mc.f_91073_!=null){
            connected=true;
            if(flags.contains("chunks")){
                var surface=call(Class.forName("dev.perforation.client.ClientScars"),"get",new BlockPos(24,1,5));
                if(!scarReceived && surface!=null){
                    int n=((BitSet)field(surface,"holes")).cardinality();
                    if(n>900){scarReceived=true;log("client mask "+n);}
                }else if(scarReceived && !scarCleared && surface==null){scarCleared=true;log("client surface restored");}
            }
            for(var e:mc.f_91073_.m_6907_())if(e!=mc.f_91074_){
                boolean foe=(boolean)call(rf("IffClient"),"hostile",mc.f_91074_,e);
                if(!received || redDot!=foe)log("HUD "+e.m_6302_()+" hostile="+foe);
                received=true;redDot=foe;
                if(foe)wasHostile=true;else wasSafe=true;
            }
        }else if(flags.contains("guest")&&mc.f_91080_ instanceof net.minecraft.client.gui.screens.TitleScreen && mc.m_91265_()==null && ++elapsed==42){
            connect(mc);
        }else if(flags.contains("guest") && mc.f_91080_!=null && mc.f_91080_.getClass().getName().endsWith("DisconnectedScreen")){
            if(!connected && attempt<4){elapsed=0;mc.m_91152_(new net.minecraft.client.gui.screens.TitleScreen());return;}
            if(!done)log(connected&&wasHostile&&wasSafe&&(!flags.contains("chunks")||scarCleared)?"PASS":"PAIR_DISCONNECTED");
            done=true;
        }
    }
}
