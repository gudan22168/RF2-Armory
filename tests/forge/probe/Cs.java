package localqa;
import static localqa.Probe.*;
import static localqa.Range.*;
import java.lang.reflect.*;
import java.util.*;
import com.tacz.guns.api.entity.*;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.api.TimelessAPI;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.common.extensions.IForgeEntity;
import net.minecraftforge.registries.RegistryObject;
import rf2.reticles.*;
public class Cs {
    static String root=flags.contains("ap")?"com.taczarmory.":"com.taczcsbot.";
    static Class<?> cs(String s)throws Exception{return Class.forName(root+s);}
    static Object d,m,R,B,N;
    static Mob shooter,opponent,peer,ally;
    static EntityType<?> type;
    static Class<?> world;
    static void set(Object x,String key,Object val)throws Exception{
        Field f=x.getClass().getDeclaredField(key);f.setAccessible(true);f.set(x,val);
    }
    static void side(LivingEntity actor,Object team)throws Exception{
        if(actor instanceof ServerPlayer)call(world,"setPlayerTeam",actor,team);
        else call(actor,"setBotTeam",team);
    }
    static Mob spawn(Object team,double x,double z)throws Exception{
        Mob e=(Mob)type.m_20615_(w);e.m_6034_(x,0,z);
        side(e,team);call(e,"setRosterEpoch",call(field(d,"roster"),"epoch"));
        e.m_21557_(true);
        e.m_21051_(Attributes.f_22276_).m_22100_(500);e.m_21153_(500);
        if(!w.m_7967_(e))throw new IllegalStateException("bot refused");
        return e;
    }
    static Object seat(LivingEntity actor)throws Exception{return call(rf("Arena"),"seat",actor);}
    static void start(ServerLevel level,ServerPlayer player)throws Exception{
        setup(level,player);world=cs("server.BotWorldData");d=call(world,"get",w);
        m=field(d,"match");
        type=(EntityType<?>)((RegistryObject<?>)field(cs("TaczCsBot"),"CS_BOT")).get();
        var enumClass=cs("entity.BotTeam");
        R=field(enumClass,"RED");B=field(enumClass,"BLUE");N=field(enumClass,"NEUTRAL");
        side(p,R);
        shooter=spawn(R,.5,.5);opponent=spawn(B,.5,16.5);peer=spawn(B,2.5,16.5);ally=spawn(R,-4.5,.5);
        p.m_8999_(w,-7,0,1.5,0,0);
        ok(seat(shooter)==null&&seat(p)==null,"no arena from idle red tags");
        Object reg=field(d,"teamSpawns");
        call(reg,"add",R,"minecraft:overworld",new BlockPos(-3,0,1),0f);
        call(reg,"add",B,"minecraft:overworld",new BlockPos(2,0,16),180f);
        call(d,"beginIndependentSession");
        set(m,"enabled",true);
        for(var x:List.of(p,shooter,opponent,peer,ally))call(m,"enroll",x);
        log("arena "+seat(p)+" "+seat(shooter)+" "+seat(opponent));
        ok(seat(shooter)!=null && seat(opponent)!=null,"real bot seats");
        ok(Combat.relation(shooter,p)==Combat.Relation.FRIEND && Combat.relation(p,shooter)==Combat.Relation.FRIEND,"same side player and bot");
        ok(Combat.relation(shooter,opponent)==Combat.Relation.OTHER,"opposing bots");
        ok(Combat.relation(shooter,ally)==Combat.Relation.FRIEND,"bot teammate");
        side(opponent,R);ok(Combat.relation(shooter,opponent)==Combat.Relation.FRIEND,"live side switch");
        side(opponent,B);ok(Combat.relation(shooter,opponent)==Combat.Relation.OTHER,"live side restore");
        side(p,N);ok(seat(p)==null,"outsider neutral");side(p,R);
        long index=BotCatalog.choices().stream().filter(x->Combat.rf2(x.getKey())).count();
        long raw=TimelessAPI.getAllCommonGunIndex().stream().filter(x->Combat.rf2(x.getKey())).count();
        ok(index==14 && raw==16,"14 bot choices and 16 TaCZ profiles");
        kit("nicw",FireMode.AUTO);
    }
    static ItemStack kit(String id,FireMode fm)throws Exception{
        var stack=equip(shooter,id,fm);
        var gun=(IGun)stack.m_41720_();
        gun.setMaxDummyAmmoAmount(stack,999);gun.setDummyAmmoAmount(stack,100);
        set(shooter,"gunStack",stack.m_41777_());set(shooter,"gunId",gun.getGunId(stack).toString());
        shooter.m_6710_(opponent);
        shooter.m_146922_(0);shooter.m_146926_(0);
        return stack;
    }
    static String id(){return IGun.getIGunOrNull(shooter.m_21205_()).getGunId(shooter.m_21205_()).m_135815_();}
    static int rounds(){return IGun.getIGunOrNull(shooter.m_21205_()).getCurrentAmmoCount(shooter.m_21205_());}
    static void position(Mob mob,double x,double z){mob.m_6034_(x,0,z);mob.m_20256_(Vec3.f_82478_);}
    static void aim()throws Exception{
        shooter.m_6710_(opponent);
        call(shooter,"shootAt",opponent);
        var gun=IGun.getIGunOrNull(shooter.m_21205_());var st=shooter.m_21205_();
        var op=IGunOperator.fromLivingEntity(shooter);
        log("aim "+tick+" "+id()+" mode="+gun.getFireMode(st)+" magazine="+rounds()+" reserve="+gun.getDummyAmmoAmount(st)+" tag="+st.m_41783_()+" draw="+op.getSynDrawCoolDown()+" reload="+op.getSynReloadState().getStateType()+" visible="+shooter.m_142582_(opponent)+" side="+seat(shooter));
    }
    static void run(ServerLevel level,ServerPlayer player)throws Exception{
        if(tick==28)start(level,player);
        if(tick>=28)set(d,"paused",false);
        try{
        if(tick==52){
            position(shooter,.5,.5);position(opponent,.5,16.5);position(peer,2.5,16.5);position(ally,-5,.5);
            aim();ok(id().equals("nicw_gl")&&rounds()>0,"bot native shootAt selected NICW GL");
            var st=shooter.m_21205_();IGun.getIGunOrNull(st).setCurrentAmmoCount(st,2);
        }
        if(tick==61){
            position(opponent,.5,5);aim();
            ok(id().equals("nicw")&&rounds()==48,"close range rifle and original magazine");
            var st=shooter.m_21205_();IGun.getIGunOrNull(st).setCurrentAmmoCount(st,27);
        }
        if(tick==70){
            position(opponent,.5,16.5);aim();
            ok(id().equals("nicw_gl")&&rounds()==2,"alternate magazine retained");
            var st=shooter.m_21205_();IGun.getIGunOrNull(st).setCurrentAmmoCount(st,0);
        }
        if(tick==78){
            aim();ok(id().equals("nicw")&&rounds()==27,"empty launcher -> stored 27 rounds");
            kit("shotgun",FireMode.AUTO);position(opponent,.5,10.5);position(peer,2,10);
        }
        if(tick==100){
            aim();ok(id().equals("shotgun_fire")&&rounds()==8,"select incendiary shells for group");
            position(ally,1.8,11);
        }
        if(tick==109){
            aim();ok(id().equals("shotgun")&&rounds()==8,"ally near target -> standard shells");
            position(ally,-4,.5);position(opponent,.5,9.5);position(peer,6,13);
            kit("silenced_smg",FireMode.SEMI);
        }
        if(tick==132){
            aim();var st=shooter.m_21205_();
            ok(IGun.getIGunOrNull(st).getFireMode(st)==FireMode.AUTO,"close SMG auto");
            position(opponent,.5,22);
        }
        if(tick==142){
            aim();var st=shooter.m_21205_();
            ok(IGun.getIGunOrNull(st).getFireMode(st)==FireMode.SEMI,"long SMG semi");
            position(opponent,.5,10.5);position(peer,8,16);
            position(ally,1.5,11.5);
        }
        if(tick==150){
            Class<?> ord=rf("BotOrdnance");
            var data=((IForgeEntity)shooter).getPersistentData();
            ok(!(boolean)call(ord,"tryThrow",w,shooter,opponent,true,false) && !data.m_128441_("rf2:grenades_used"),"ally risk no grenade debit");
            position(ally,-4,.5);
            for(int y=0;y<6;y++)w.m_46597_(new BlockPos(0,y,4),Blocks.f_50069_.m_49966_());
            ok(!(boolean)call(ord,"tryThrow",w,shooter,opponent,true,false)&& !data.m_128441_("rf2:grenades_used"),"blocked trajectory no debit");
            for(int y=0;y<6;y++)w.m_46597_(new BlockPos(0,y,4),Blocks.f_50016_.m_49966_());
            ok((boolean)call(ord,"tryThrow",w,shooter,opponent,true,false)&&data.m_128451_("rf2:grenades_used")==1,"one frag debit");
            var unit=w.m_45976_(Grenade.class,shooter.m_20191_().m_82400_(4));
            ok(unit.size()==1&&unit.get(0).m_19749_()==shooter,"exactly one grenade and right owner");unit.get(0).m_146870_();
            ok((boolean)call(ord,"tryThrow",w,shooter,opponent,false,false)&&data.m_128451_("rf2:spiders_used")==1,"one spider debit");
            var spiders=w.m_45976_(SpiderBomb.class,shooter.m_20191_().m_82400_(4));
            ok(spiders.size()==1 && call(spiders.get(0),"thrower")==shooter,"one spider and bot owner");
            ok((boolean)call(spiders.get(0),"enemy",shooter,opponent) && !(boolean)call(spiders.get(0),"enemy",shooter,p),"versus spider ignores ally, targets opposing bot");
            ok((boolean)call(ord,"tryThrow",w,shooter,opponent,true,true) && data.m_128451_("rf2:grenades_used")==2,"second grenade debit");
            ok(!(boolean)call(ord,"tryThrow",w,shooter,opponent,true,true),"grenade stock exhausted");
        }
        if(tick==206){
            log("outcome target="+opponent.m_21223_()+" ally="+ally.m_21223_()+" shooter="+shooter.m_21223_());
            ok(ally.m_21223_()==500&&shooter.m_21223_()==500,"splash protected bot allies");
        }
        }finally{if(tick>=28)set(d,"paused",true);}
    }
}
