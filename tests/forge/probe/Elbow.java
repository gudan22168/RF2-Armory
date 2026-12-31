package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import com.tacz.guns.api.event.server.AmmoHitBlockEvent;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.phys.Vec3;

/** Same block corner and stationary targets. Offsets sample both sides of the centre line.
 * Control in-game launch conditions and count actual damage separately from crossing the target. */
final class Elbow {
    static EntityKineticBullet b;
    static Husk near,far,other;
    static boolean cancel;
    static int hits,first,release;
    static double x0,z0;
    static final int[] close=new int[2],distant=new int[2],over=new int[2],early=new int[2];
    static void veto(AmmoHitBlockEvent e){
        if(cancel && e.getLevel()==w){hits++;e.setCanceled(true);}
    }
    static boolean onBody(EntityKineticBullet shell,Husk h){
        // Check on the detonation tick, before knockback moves the husks.
        return h.m_20191_().m_82400_(1e-5).m_82390_(shell.m_20182_());
    }
    static boolean touched;
    static void clear(){
        if(near!=null)near.m_146870_();
        if(far!=null)far.m_146870_();
        if(other!=null)other.m_146870_();
        near=far=other=null;
    }
    static void test(ServerLevel level,ServerPlayer actor)throws Exception{
        if(tick==23){
            setup(level,actor);p.m_8999_(level,-2.5,0,-2.5,0,0);
            // One solid turning face and one low barrier hiding the two markers in the next lane.
            for(int y=0;y<6;y++){
                for(int z=1;z<9;z++)ContactTrial.stone(new BlockPos(2,y,z));
                for(int x=-11;x<0;x++)ContactTrial.stone(new BlockPos(x,y,5));
            }
        }
        if(tick<32)return;
        int i=(tick-32)/52,k=(tick-32)%52;
        int now=(int)w.m_46467_();
        // Preserve the original two targets. The second layout covers the next pair of doorways.
        if(i<20){
            int part=i%2;
            if(k==0){
                clear();
                FuseTrial.gun(part==1,FireMode.AUTO);
                if(i<10){near=husk(-4.0,12.0);far=husk(-8.2,17.4);}
                else {near=husk(-4.55,15.65);far=husk(-8,19.50);}
                b=ammo(p,new Vec3(-1.5,1.55,.5),new Vec3(.9+(i%10/2-2)*.014,.35,1.08));
                first=-1;release=now;touched=false;
            }
            if(first<0 && FuseTrial.bouncing(b)){
                first=now;x0=b.m_20185_();z0=b.m_20189_();
                ok(Math.abs(x0-1.902)<.01 && b.m_20186_()>1,"corner first contact was side wall");
            }
            if(FuseTrial.blasts.getOrDefault(b,-1)==now)touched=onBody(b,near) || onBody(b,far);
            if(k==48){
                double x=b.m_20185_(),z=b.m_20189_();
                int burst=FuseTrial.blasts.getOrDefault(b,-1);
                float a=500-near.m_21223_(),d=500-far.m_21223_();
                int delay=part==1?20:38;
                ok(b.m_213877_() && first>release && burst>first &&
                    (touched ? burst-first<=delay && (a>0 || d>0) : burst-first==delay),
                    "only body contact may shorten fuse "+i+" at="+b.m_20182_()+" age="+(burst-first)+" target="+touched);
                if(z>near.m_20189_()+1)over[part]++;
                if(z<far.m_20189_()-1)early[part]++;
                if(a>0)close[part]++;
                if(d>0)distant[part]++;
                log("ELBOW "+i+" quick="+part+" fired="+release+" first="+first+" burst="+burst+" reach="+Math.hypot(x-x0,z-z0)+" x="+x+" z="+z+" damage="+a+"/"+d+" body="+touched);
                if(i%10==9){
                    log("CORNER layout="+(i/10)+" count=5 overshoot="+over[0]+"/"+over[1]+" early="+early[0]+"/"+early[1]+" near="+close[0]+"/"+close[1]+" far="+distant[0]+"/"+distant[1]);
                    for(int[] counts:new int[][]{over,early,close,distant})java.util.Arrays.fill(counts,0);
                }
                clear();
            }
            return;
        }
        if(i==20){
            if(k==0){
                FuseTrial.gun(true,FireMode.AUTO);
                other=husk(6.5,5.5);
                b=ammo(p,new Vec3(6.5,1.2,1.5),new Vec3(0,0,1.2));first=-1;
            }
            if(k==4){
                ok(!FuseTrial.bouncing(b) && b.m_213877_() && FuseTrial.blasts.getOrDefault(b,-1)==now
                    && other.m_21223_()<500 && b.m_20186_()>.5 && Math.abs(b.m_20189_()-5.20)<.01,
                    "entity first contact in air detonated immediately");
            }
            if(k==37)clear();
            return;
        }
        if(i==21){
            if(k==0){
                FuseTrial.gun(false,FireMode.AUTO);
                b=ammo(p,new Vec3(6.5,.114,1.5),new Vec3(0,-.022,.36));first=-1;
            }
            if(first<0 && FuseTrial.bouncing(b))first=now;
            if(k==48)ok(first>0 && FuseTrial.blasts.getOrDefault(b,-1)-first==38,"low slide kept 38 ticks");
            return;
        }
        if(k==0){
            FuseTrial.gun(true,FireMode.AUTO);cancel=true;
            b=ammo(p,new Vec3(6.5,.308,2.0),new Vec3(0,-.45,.5));
        }
        if(k==2){
            ok(hits>0 && !FuseTrial.bouncing(b) && !FuseTrial.blasts.containsKey(b),"cancelled hit did not start a timer");
            cancel=false;b.m_146870_();
        }
        if(k==6){
            ok(FuseTrial.blasts.size()==22,"no extra blasts on replay or cancellation");
            done=true;log("PASS");
        }
    }
}
