package localqa;
import static localqa.Probe.*;
import static localqa.Range.*;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import rf2.reticles.*;
import java.util.*;

/** Apply real player keys in a disposable game, then fire via TaCZ's client API. */
final class TravelTrial {
    static final boolean enabled=flags.contains("travel");
    static final String[] kinds={"hover","left","right","up","down","diagonal","forward","walk"};
    static volatile int active=-1,attempt=-1;
    static int start,i,stage,local=-1,held,cool;
    static volatile Vec3 source,forecast,aim,centre,localMotion,predicted;
    static volatile NanoGuide.Flight spec;
    static EntityKineticBullet shell;
    static Vec3 origin,actual,smotion;
    static int fired;
    static net.minecraft.world.item.ItemStack gun;
    static void birth(EntityJoinLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel) || !(e.getEntity() instanceof EntityKineticBullet b) || b.m_19749_()!=p || !APFuse.NANO.equals(b.getGunId()))return;
        shell=b;actual=b.m_20184_();origin=b.m_20182_();smotion=p.m_20184_();fired=tick;
        log("LAUNCH "+kinds[i]+" pos="+origin+" velocity="+actual+" server="+smotion+" flying="+p.m_150110_().f_35935_+" ground="+p.m_20096_());
    }
    static void server(ServerLevel level,ServerPlayer actor)throws Exception{
        if(tick>1810)throw new AssertionError("travel timeout "+i+" "+stage+" "+held);
        if(tick==28){
            setup(level,actor);Bench.clear();
            for(int x=-26;x<=26;x++)for(int z=-16;z<=52;z++){
                var block=z%8==0||x%8==0?Blocks.f_50499_:Blocks.f_50387_;
                w.m_46597_(new BlockPos(x,-1,z),block.m_49966_());
            }
            gun=equip(p,"nano_gl",FireMode.AUTO);call(rf("NanoGuide"),"install",gun,true);
            p.m_143403_(GameType.CREATIVE);p.f_36095_.m_182423_();
        }
        if(tick<46)return;
        if(stage==0){
            if(i==kinds.length){ok(FuseTrial.blasts.size()==i,"all displaced shots detonated once");done=true;log("PASS");return;}
            boolean air=!kinds[i].equals("walk");
            p.m_8999_(w,.5,air?11:0,.5,0,air?28:5);
            p.m_150110_().f_35935_=air;p.m_6885_();
            call(rf("NanoFuse"),"install",gun,(i&1)!=0);
            IGun.getIGunOrNull(gun).setCurrentAmmoCount(gun,6);p.f_36095_.m_182423_();
            shell=null;start=tick;stage=1;return;
        }
        if(stage==1 && tick-start>=6){stage=2;active=i;}
        if(stage==2 && shell!=null && FuseTrial.bouncing(shell)){
            Vec3 hit=shell.m_20182_();
            var replay=NanoPath.predict(p,origin,actual,spec,(i&1)!=0,true);
            var axis=NanoPath.predict(p,origin,aim,spec,(i&1)!=0,true);
            var screen=NanoPath.predict(p,origin,forecast,spec,(i&1)!=0,true);
            var comoving=NanoPath.predict(p,origin,aim.m_82549_(localMotion),spec,(i&1)!=0,true);
            ok(replay!=null && axis!=null && screen!=null && comoving!=null,"replay available "+kinds[i]);
            log("MOVE "+kinds[i]+" local="+localMotion.m_82553_()+" server="+smotion.m_82553_()+" velocityDelta="+forecast.m_82554_(aim)+
                " visible="+predicted.m_82554_(hit)+" shift="+source.m_82554_(origin)+" sameEye="+screen.contact().m_82554_(hit)+
                " axis="+axis.contact().m_82554_(hit)+" withClient="+comoving.contact().m_82554_(hit)+
                " actual="+replay.contact().m_82554_(hit)+" ticks="+(tick-fired));
            ok(replay.contact().m_82554_(hit)<.001,"tracked moving shot "+kinds[i]);
            ok(forecast.m_82554_(aim)<.00001,"no added client motion "+kinds[i]);
            if(i!=0)ok(localMotion.m_82553_()>.07,"moved before firing "+kinds[i]);
            if(i>=1 && i<=6)ok(screen.contact().m_82554_(hit)<.55 &&
                    screen.contact().m_82554_(hit)<comoving.contact().m_82554_(hit),
                    "same-eye flight improvement "+kinds[i]);
            ok(predicted.m_82554_(hit)<1.5,"visible marker near contact "+kinds[i]);
            stage=3;
        }
        if(stage==2 && attempt==i && shell==null && tick-start>90)throw new AssertionError("missing round "+i);
        if(stage==3 && FuseTrial.blasts.containsKey(shell)){active=-1;stage=4;cool=tick;}
        if(stage==4 && tick-cool>=5){stage=0;i++;}
    }
    static void keys(Minecraft mc,String key){
        var o=mc.f_91066_;
        o.f_92086_.m_7249_(key.equals("left"));
        o.f_92088_.m_7249_(key.equals("right")||key.equals("diagonal"));
        o.f_92085_.m_7249_(key.equals("forward")||key.equals("diagonal"));
        o.f_92087_.m_7249_(false);
        o.f_92089_.m_7249_(key.equals("up"));
        o.f_92090_.m_7249_(key.equals("down"));
        if(key.equals("walk"))o.f_92086_.m_7249_(true);
    }
    static void client(Minecraft mc)throws Exception{
        if(done||mc.f_91074_==null||mc.f_91080_!=null)return;
        int k=active;var me=mc.f_91074_;
        if(k<0){keys(mc,"");return;}
        mc.m_91300_().m_94919_();mc.f_91065_.m_93076_().m_93795_(false);
        var op=IClientPlayerGunOperator.fromLocalPlayer(me);
        com.tacz.guns.client.input.AimKey.setControllerAimDown(true);op.aim(true);
        if(k!=local){local=k;held=0;}
        if(attempt==k){keys(mc,"");return;}
        if(op.getClientAimingProgress(1)<.97 || !NanoGuide.fitted(me.m_21205_()) || NanoFuse.fitted(me.m_21205_())!=((k&1)!=0))return;
        if(++held<=10){keys(mc,"");return;}
        String name=kinds[k];keys(mc,name);
        if(held<25)return;
        var path=(NanoPath.Trace)field(rf("NanoSight"),"path");
        if(path==null){if(held==30)log("lost sight "+me.m_20182_()+" "+me.m_20184_());return;}
        spec=(NanoGuide.Flight)field(rf("NanoSight"),"flight");
        source=(Vec3)field(rf("NanoSight"),"source");forecast=(Vec3)field(rf("NanoSight"),"initial");
        predicted=path.contact();
        var dv=me.m_20184_();
        localMotion=new Vec3(dv.f_82479_,me.m_20096_()?0:dv.f_82480_,dv.f_82481_);
        aim=me.m_20252_(1f).m_82541_().m_82490_(spec.speed());
        log("INPUT "+name+" source="+source+" position="+me.m_146892_()+" velocity="+forecast+" local="+localMotion+" mark="+predicted+" flying="+me.m_150110_().f_35935_);
        ok(me.m_150110_().f_35935_==!name.equals("walk"),"flight ability "+name);
        Ward.save(mc,"move-"+name);
        ShootResult result=op.shoot();
        ok(result==ShootResult.SUCCESS,"client trigger "+name+" "+result);
        attempt=k;
    }
}
