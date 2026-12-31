package localqa;
import static localqa.Probe.*;
import static localqa.Range.*;
import static localqa.Cs.*;
import java.util.*;
import java.lang.reflect.*;
import com.tacz.guns.api.item.gun.FireMode;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.extensions.IForgeEntity;
import rf2.reticles.*;
@SuppressWarnings("unchecked")
public final class Modes {
    static Object create(Class<?> cls,Object...args)throws Exception{
        for(var c:cls.getDeclaredConstructors())if(c.getParameterCount()==args.length){
            c.setAccessible(true);try{return c.newInstance(args);}catch(IllegalArgumentException ex){}
        }
        throw new IllegalStateException("missing "+cls);
    }
    static Map<Object,Object> map(Object x,String name)throws Exception{return (Map<Object,Object>)field(x,name);}
    static Set<Object> setOf(Object x,String name)throws Exception{return (Set<Object>)field(x,name);}
    static void value(Object x,String key,String v)throws Exception{
        Class<?> cls=x.getClass().getDeclaredField(key).getType();
        set(x,key,field(cls,v));
    }
    static UUID key(LivingEntity actor)throws Exception{return (UUID)call(m.getClass(),"identity",actor);}
    static void check(LivingEntity a,LivingEntity v,Combat.Relation expected,String label)throws Exception{
        var x=Combat.relation(a,v);
        if(x!=expected)log("unexpected "+seat(a)+" vs "+seat(v)+" result="+x+" expected "+expected);
        ok(x==expected,label);
    }
    static SpiderBomb drop(LivingEntity owner,int stage)throws Exception{
        var item=new ItemStack(FieldKit.DUELIST.get());
        if(!(boolean)call(SpiderBomb.class,"launch",w,owner,item,new Vec3(0,0,1)))throw new AssertionError("launch");
        var list=w.m_45976_(SpiderBomb.class,owner.m_20191_().m_82400_(1.2));
        var sp=list.get(list.size()-1);
        sp.m_6034_(owner.m_20185_()+1.2,stage==SpiderBomb.LEAP?1.3:0,owner.m_20189_());
        sp.m_20256_(stage==SpiderBomb.LEAP?new Vec3(0,.14,.4):Vec3.f_82478_);
        call(sp,"phase",stage);if(stage!=SpiderBomb.WAIT)set(sp,"quarry",opponent);
        return sp;
    }
    static void failSafe(SpiderBomb sp,String label)throws Exception{
        sp.m_8119_();
        ok((boolean)field(sp,"disarmed") && !(boolean)field(sp,"spent") && field(sp,"quarry")==null
           && (sp.phase()==SpiderBomb.WAIT || sp.m_213877_()),label);
        sp.m_146870_();
    }
    static Satchel pad(LivingEntity owner)throws Exception{
        ContactTrial.stone(ContactTrial.FACE);
        return ContactTrial.place(owner,true,ContactTrial.FACE,net.minecraft.core.Direction.NORTH);
    }
    static boolean active(Satchel c)throws Exception{return (boolean)call(c,"current",true);}
    static boolean trips(Satchel c,LivingEntity actor)throws Exception{return (boolean)call(c,"triggers",actor);}
    static void chargeTeams()throws Exception{
        var mine=pad(p);
        ok(trips(mine,opponent) && !trips(mine,shooter) && !trips(mine,p),"contact bot affiliations");
        side(opponent,R);ok(!trips(mine,opponent) && active(mine),"target changes team only");side(opponent,B);
        flag("MONSTERS_ONLY",true);ok(!trips(mine,opponent),"exclude hostile bots in mob-only mode");flag("MONSTERS_ONLY",false);
        set(d,"paused",true);ok(active(mine) && !trips(mine,opponent),"pause preserves and suspends panel");set(d,"paused",false);
        ok(trips(mine,opponent),"resumed panel");
        for(boolean direct:List.of(true,false))for(boolean blast:List.of(true,false)){
            flag("DIRECT",direct);flag("BLAST",blast);
            var test=pad(p);
            ok(trips(test,shooter)!=blast && test.strike(shooter)!=direct && test.m_213877_()!=direct,"bot direct="+direct+" blast="+blast);
            test.m_146870_();
        }
        flag("DIRECT",true);flag("BLAST",true);
        var tag=mine.m_20240_(new net.minecraft.nbt.CompoundTag());
        mine.m_146870_();var keep=pad(shooter);
        var flying=ContactTrial.launch(p,true,new Vec3(4,5,5),new Vec3(0,-.2,0));
        side(p,B);side(p,R);
        var restored=new Satchel(FieldKit.PROJECTILE.get(),w);restored.m_20258_(tag);
        ok(!active(restored) && !active(flying) && active(keep),"same-tick switch invalidates unloaded and airborne only");
        var next=pad(p);ok(active(next),"new generation after return");
        side(shooter,B);side(shooter,R);
        ok(!active(keep) && active(next),"bot owner same-tick return");
        next.m_146870_();
    }
    static void switchTeam()throws Exception{
        chargeTeams();
        var window=cs("server.TeamSpawnProtection");
        call(window,"grant",opponent);check(shooter,opponent,Combat.Relation.BLOCKED,"spawn protection");
        call(window,"clear",opponent);check(shooter,opponent,Combat.Relation.OTHER,"immunity ends");
        set(d,"paused",true);check(shooter,opponent,Combat.Relation.BLOCKED,"manual pause");set(d,"paused",false);
        for(int k:new int[]{SpiderBomb.WAIT,SpiderBomb.RUN,SpiderBomb.WIND,SpiderBomb.LEAP}){
            var sp=drop(p,k);
            ok((boolean)call(sp,"enemy",p,opponent)&&!(boolean)call(sp,"enemy",p,shooter),"pre-switch device "+k);
            if(k==SpiderBomb.WAIT){
                flag("SPIDERS",false);ok((boolean)call(sp,"enemy",p,shooter),"spider protection independent");
                flag("SPIDERS",true);
                var tag=new net.minecraft.nbt.CompoundTag();
                sp.m_7380_(tag);ok(tag.m_128441_("RF2Allegiance"),"new owner marker present");
            }
            side(p,B);failSafe(sp,"owner switch disarmed stage "+k);side(p,R);
        }
        for(int k:new int[]{SpiderBomb.WAIT,SpiderBomb.LEAP}){
            var sp=drop(shooter,k);
            side(shooter,B);failSafe(sp,"bot changed side while "+k);side(shooter,R);
        }
        set(m,"enabled",false);
        if(!flags.contains("ap")){
            Object pop=field(d,"population");set(pop,"freeRunning",true);
            for(var actor:List.of(p,shooter,opponent))call(m,"enroll",actor);
            check(p,shooter,Combat.Relation.FRIEND,"original practice same side");
            check(p,opponent,Combat.Relation.OTHER,"original practice enemy");
            set(pop,"freeRunning",false);
        }
    }
    static void zombie()throws Exception{
        Object z=field(d,"zombie"),r=field(z,"rules");
        value(r,"phase","PREPARING");
        for(var actor:List.of(p,shooter,opponent)){
            var id=call(z.getClass(),"identity",actor);
            Object member=create(cs("zombie.ZombieRules$Member"),id,actor!=p,100L);
            value(member,"role",actor==opponent?"ZOMBIE":"HUMAN");set(member,"alive",true);
            map(r,"members").put(id,member);
        }
        check(p,opponent,Combat.Relation.BLOCKED,"infection preparing");
        value(r,"phase","LIVE");
        check(p,shooter,Combat.Relation.FRIEND,"human players and bots friendly");
        check(p,opponent,Combat.Relation.OTHER,"infected enemy");
        var other=call(z,"member",opponent);
        set(other,"protectionTicks",6);
        check(p,opponent,Combat.Relation.BLOCKED,"infection respawn grace");
        set(other,"protectionTicks",0);
        var sp=drop(p,SpiderBomb.LEAP);
        var contact=pad(p);
        ok((boolean)call(r,"infect",call(z,"member",p)),"live infection API");
        check(shooter,p,Combat.Relation.OTHER,"old squad now hostile after infection");
        check(opponent,p,Combat.Relation.FRIEND,"new infection team");
        failSafe(sp,"infection interrupted leap");
        ok(!active(contact),"infection removed contact");
        var human=pad(shooter);value(r,"phase","BETWEEN");
        ok(!active(human),"infection between-round removal");value(r,"phase","LIVE");
        var next=drop(shooter,SpiderBomb.WAIT);
        set(r,"round",(int)field(r,"round")+1);failSafe(next,"new infection round safe");
        value(r,"phase","OFF");map(r,"members").clear();
    }
    static void free()throws Exception{
        Object f=field(d,"ffa"),r=field(f,"rules");
        set(f,"enabled",true);call(r,"start",22,420,4);
        for(var e:List.of(p,shooter,opponent))call(r,"enroll",key(e),e.m_6302_(),e==p);
        check(p,shooter,Combat.Relation.BLOCKED,"FFA preparation");
        value(r,"phase","LIVE");
        check(p,shooter,Combat.Relation.OTHER,"FFA different identities even red/red");
        check(opponent,shooter,Combat.Relation.OTHER,"FFA another bot");
        ok(seat(peer)==null,"unenrolled actor outside FFA");
        set(f,"enabled",false);
    }
    static void demolition()throws Exception{
        var dm=field(d,"demolition");
        value(dm,"phase","LIVE");
        for(var actor:List.of(p,shooter,opponent)){
            var id=key(actor);map(dm,"participants").put(id,actor==opponent?B:R);setOf(dm,"alive").add(id);
        }
        check(p,shooter,Combat.Relation.FRIEND,"demolition same team");
        check(p,opponent,Combat.Relation.OTHER,"demolition opposing team");
        setOf(dm,"alive").remove(key(opponent));
        check(p,opponent,Combat.Relation.BLOCKED,"demolition eliminated actor");
        var sp=drop(shooter,SpiderBomb.WAIT);
        var timed=pad(shooter);
        setOf(dm,"alive").remove(key(shooter));ok(active(timed),"elimination preserves panel until round settlement");
        setOf(dm,"alive").add(key(shooter));
        value(dm,"phase","SETTLING");ok(!active(timed),"demolition settlement removal");value(dm,"phase","LIVE");
        set(dm,"round",(int)field(dm,"round")+1);failSafe(sp,"new bomb round disarmed previous device");
        value(dm,"phase","OFF");map(dm,"participants").clear();setOf(dm,"alive").clear();
    }
    static Class<?> bt(String type)throws Exception{return cs("battleroyale.BrTypes$"+type);}
    static void placeBot(Object engine,Mob bot,int team,UUID session)throws Exception{
        Object id=null,pos=null;
        for(Object member:(List<?>)call(engine,"members")){
            if(!(boolean)call(member,"human")&&(int)call(member,"team")==team){
                id=call(member,"id");pos=call(member,"position");break;
            }
        }
        if(id==null)throw new IllegalStateException("no BR slots");
        var landing=create(bt("Landing"),pos,true,true,true);
        var interest=create(bt("Interest"),List.of(),Set.of(id),true);
        var lease=((Optional<?>)call(engine,"beginMaterialize",id,landing,interest)).orElseThrow();
        ok((boolean)call(engine,"commitMaterialize",lease,bot.m_20148_(),landing,interest),"materialized physical bot "+team);
        call(bot,"restoreParticipant",id,"");
        var data=((IForgeEntity)bot).getPersistentData();
        data.m_128362_("tacz_armory_br_session",session);
        data.m_128356_("tacz_armory_br_incarnation",(Long)call(lease,"incarnation"));
    }
    static void royale()throws Exception{
        Object br=field(d,"br");
        var session=UUID.randomUUID();
        var conf=call(bt("Config"),"development");
        var bounds=create(bt("Bounds"),"minecraft:overworld",-400d,-5d,-400d,400d,200d,400d);
        var human=create(bt("HumanSeat"),p.m_20148_(),p.m_6302_(),1,0);
        var game=call(cs("battleroyale.BrMatch"),"create",conf,bounds,session,426L,List.of(human));
        try{
            set(br,"engine",game);set(br,"enabled",true);map(br,"backups").put(p.m_20148_(),null);
            placeBot(game,shooter,1,session);placeBot(game,opponent,2,session);
            check(p,opponent,Combat.Relation.BLOCKED,"BR preparation protection");
            ok((boolean)call(game,"begin"),"BR live");
            check(p,shooter,Combat.Relation.FRIEND,"BR human and bot same squad");
            check(p,opponent,Combat.Relation.OTHER,"BR opposing squad");
            check(shooter,opponent,Combat.Relation.OTHER,"BR bot versus bot");
            Object state=field(br,"downed");var table=map(state,"downed");
            table.put(key(opponent),create(cs("server.BrDownedService$State"),opponent.m_20148_(),100L,p.m_20148_()));
            check(p,opponent,Combat.Relation.BLOCKED,"BR downed during rescue");
            table.clear();check(p,opponent,Combat.Relation.OTHER,"BR revived fighter");
            ok(seat(ally)==null,"BR unseated bystander");
        }finally{set(br,"enabled",false);map(br,"backups").clear();set(br,"engine",null);}
    }
    static void run(ServerLevel level,ServerPlayer player)throws Exception{
        if(tick!=28)return;
        start(level,player);
        switchTeam();zombie();free();demolition();if(flags.contains("ap"))royale();
        set(d,"paused",true);
    }
}
