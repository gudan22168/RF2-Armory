package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import static localqa.PerforationRange.*;
import java.util.Arrays;
import java.util.Locale;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Eight synthetic lines of fire in one loaded area, followed by a quiet recovery period.
 * Times cover only synchronous operations on the firing tick, not GPU cost or network latency. */
final class Pressure {
    static final int BEGIN=50,DURATION=180,END=BEGIN+DURATION+618;
    static final Random directions=new Random(137);
    static final long[] times=new long[DURATION/3];
    static long start;
    static int rounds,blasts;
    static void test(ServerLevel level,ServerPlayer actor)throws Exception{
        if(tick==24){
            setup(level,actor);
            for(int x=-4;x<4;x++)for(int y=1;y<=3;y++)
                block(new BlockPos(x,y,9),Blocks.f_50497_);
            equip(p,"hmg",null);
        }
        int age=tick-BEGIN;
        if(age==0)start=System.nanoTime();
        if(age>=0&&age<DURATION&&age%3==0){
            long before=System.nanoTime();
            for(int x=-4;x<4;x++){
                double y=1+(age/3)%3+.12+directions.nextDouble()*.76;
                double u=x+.12+directions.nextDouble()*.76;
                fire(p,new Vec3(u,y,1.5),new Vec3(0,0,16.75));
                rounds++;
            }
            if(age%18==0){
                int k=age/18;
                Breaches.rocket(p,k%2==0?"wasp":"nano_gl",new Vec3(k%8-3.52,k/8+1.5,9),new Vec3(0,0,2.1));
                blasts++;
                equip(p,"hmg",null);
            }
            times[age/3]=System.nanoTime()-before;
        }
        if(age==DURATION||tick==END){
            long elapsed=System.nanoTime()-start;
            int marked=0,volume=0;
            for(int x=-4;x<4;x++)for(int y=1;y<=3;y++){
                var pos=new BlockPos(x,y,9);
                if(!w.m_8055_(pos).m_60713_(Blocks.f_50497_))throw new AssertionError("altered block "+pos);
                int n=Cover.size(pos);
                if(n==4096)throw new AssertionError("entire mask "+pos);
                if(Cover.scar(pos)!=null)marked++;
                volume+=n;
            }
            int drops=w.m_45976_(ItemEntity.class,new AABB(-6,-2,0,6,8,14)).size();
            log("PRESSURE rounds="+rounds+" blasts="+blasts+" marked="+marked+" volume="+volume+" drops="+drops);
            if(tick==END){
                ok(marked==0&&volume==0&&drops==0,"all stressed cover recovered");
            }else{
                ok(rounds==480&&blasts==10&&marked==24&&volume>24000&&drops==0,"stress kept all 24 blocks");
                Arrays.sort(times);
                log(String.format(Locale.ROOT,"PRESSURE burstMs median=%.3f p95=%.3f max=%.3f elapsedMs=%.1f",
                    (times[29]+times[30])/2e6,times[56]/1e6,times[59]/1e6,elapsed/1e6));
            }
        }
    }
}
