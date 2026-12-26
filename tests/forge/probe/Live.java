package localqa;
import static localqa.Probe.*;
import static localqa.Range.*;
import static localqa.Cs.*;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.entity.IGunOperator;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.common.extensions.IForgeEntity;
import rf2.reticles.*;
public class Live {
    static List<Integer> rail=new ArrayList<>();
    static List<Integer> rockets=new ArrayList<>();
    static int bullets,throwables,fired,modeChanges;
    static boolean reload;
    static String held="";
    static Object state()throws Exception{return ((Map<?,?>)field(BotTactics.class,"STATES")).get(shooter);}
    static void watch(EntityJoinLevelEvent event){
        if(shooter==null||!(event.getLevel() instanceof ServerLevel))return;
        var e=event.getEntity();
        if(e instanceof EntityKineticBullet b && b.m_19749_()==shooter){
            String type=b.getGunId().m_135815_();bullets++;
            if(type.equals("railgun")){rail.add(tick);log("real rail "+tick+" v="+b.m_20184_());}
            if(type.equals("nicw_gl")||type.equals("wasp")||type.equals("mkap97")||type.equals("nano_gl"))rockets.add(tick);
            if(bullets<=12||bullets%8==0)log("bot fired #"+bullets+" "+type+" tick="+tick);
        }else if(e instanceof Grenade g&&g.m_19749_()==shooter||e instanceof SpiderBomb){
            throwables++;log("deployed "+e.getClass().getName()+" "+tick);
        }
    }
    static void shield(boolean place){
        for(int x=-3;x<=3;x++)for(int y=0;y<=3;y++)w.m_46597_(new BlockPos(x,y,6),(place?Blocks.f_50069_:Blocks.f_50016_).m_49966_());
    }
    static void sample()throws Exception{
        var method=BotTactics.class.getDeclaredMethod("spread",Vec3.class,Vec3.class,double.class,double.class,double.class,double.class);
        method.setAccessible(true);
        var generator=new Random(123456);
        Vec3 direction=new Vec3(0,0,10), eye=new Vec3(0,1.62,0);
        for(int distance:new int[]{6,12,20,32,48,70}){
            int still=0,move=0,head=0;
            var body=new AABB(-.30,0,distance-.30,.30,1.8,distance+.30);
            var face=new AABB(-.30,1.50,distance-.30,.30,1.8,distance+.30);
            for(int i=0;i<10000;i++){
                double x=generator.nextGaussian(),y=generator.nextGaussian();
                var v=(Vec3)method.invoke(null,direction,Vec3.f_82478_,(double)distance,1.65,x,y);
                var m=(Vec3)method.invoke(null,direction,new Vec3(-.50,0,0),(double)distance,1.65,x,y);
                if(Math.abs(v.m_82553_()-10)>1e-6)throw new AssertionError("speed mismatch");
                var end=eye.m_82549_(v.m_82490_(9));
                if(body.m_82371_(eye,end).isPresent())still++;
                if(face.m_82371_(eye,end).isPresent())head++;
                if(body.m_82371_(eye,eye.m_82549_(m.m_82490_(9))).isPresent())move++;
            }
            log("MODEL n=10000 d="+distance+" standing="+still+" moving="+move+" face="+head);
        }
    }
    static void run(ServerLevel level,ServerPlayer player)throws Exception{
        if(tick==28){
            start(level,player);
            shooter.m_21557_(false);
            position(opponent,.5,24.5);position(peer,35,30);position(ally,-25,0);
            kit("railgun",FireMode.SEMI);
            for(var mob:List.of(opponent,peer,ally)){
                mob.m_8061_(net.minecraft.world.entity.EquipmentSlot.MAINHAND,net.minecraft.world.item.ItemStack.f_41583_);
                set(mob,"gunStack",net.minecraft.world.item.ItemStack.f_41583_);
            }
            shield(true);
        }
        if(tick<28)return;
        position(shooter,.5,.5);shooter.m_6710_(opponent);
        position(peer,35,30);position(ally,-25,0);
        if(opponent.m_21223_()<430)opponent.m_21153_(500);
        if(tick==48)shield(false);
        if(tick==60)shield(true);
        if(tick==68){
            ok(rail.isEmpty(),"first peek, 12t visible no rail shots");
            shield(false);
        }
        if(tick<319){
            position(opponent,tick<160?.5:.5+3*Math.sin(.09*tick),24.5);
            if(tick<85 && !rail.isEmpty())throw new AssertionError("instant rail after cover");
        }
        if(tick%30==0){
            var st=state();var op=IGunOperator.fromLivingEntity(shooter);
            try{log("live "+tick+" id="+id()+" ammo="+rounds()+" seen="+(st==null?"-":field(st,"seen")+" lock="+field(st,"visibleSince")+" next="+field(st,"nextRail"))+" now="+w.m_46467_()+" target="+(shooter.m_5448_()==opponent)+" reload="+op.getSynReloadState().getStateType());}catch(Exception ex){log("live error "+ex);}
        }
        if(tick==317){
            log("rail live shots "+rail);
            sample();
            ok(rail.size()>=2 && rail.get(0)>=85,"rail visible reacquisition and repeat fire");
            for(int i=1;i<rail.size();i++)ok(rail.get(i)-rail.get(i-1)>=70,"rail gap "+(rail.get(i)-rail.get(i-1)));
        }
        if(tick==319){
            var gun=kit("silenced_smg",FireMode.SEMI);
            IGun.getIGunOrNull(gun).setCurrentAmmoCount(gun,2);set(shooter,"gunStack",gun.m_41777_());fired=bullets;
        }
        if(tick>=319&&tick<488){
            position(opponent,.5,10);
            var op=IGunOperator.fromLivingEntity(shooter);
            if(op.getSynReloadState().getCountDown()>0)reload=true;
        }
        if(tick==488){
            log("reload="+reload+" smg shots="+(bullets-fired)+" stock "+((IForgeEntity)shooter).getPersistentData());
            ok(reload&&bullets>fired+2,"native reload after 2 rounds and resume");
            kit("nicw",FireMode.AUTO);
        }
        if(tick>=488&&tick<594){position(opponent,.5,15);position(peer,2,16);}
        if(tick>=505 && tick<590 && tick%10==0){
            var st=state();var op=IGunOperator.fromLivingEntity(shooter);
            var gun=shooter.m_21205_();
            log("launcher "+tick+" safe="+field(st,"launcherSafe")+" handle="+field(st,"handling")+" aim="+shooter.m_142582_(opponent)+" draw="+op.getSynDrawCoolDown()+" sprint="+op.getSynSprintTime()+" mode="+IGun.getIGunOrNull(gun).getFireMode(gun)+" now="+w.m_46467_()+" next="+field(st,"nextShot")+" tag="+gun.m_41783_());
        }
        if(tick==594){ok(!rockets.isEmpty(),"native launcher shots "+rockets);fired=bullets;}
        if(tick>=594){
            position(opponent,.5,5.5);
            if(tick==655){
                ok(id().equals("nicw")&&bullets>fired,"back to real rifle fire close range");
                ok(throwables>0,"natural tactical deployment");
            }
        }
    }
}
