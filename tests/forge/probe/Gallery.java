package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import static localqa.PerforationRange.*;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** A fixed camera and real projectiles. Save the unedited renderer output in the disposable world folder. */
final class Gallery {
    private static volatile int frame;
    private static volatile boolean saved;
    private static final Vec3 EYE=new Vec3(.5,1.62,.5);
    static void test(ServerLevel l,ServerPlayer actor)throws Exception{
        if(tick==24){
            setup(l,actor);p.m_143403_(GameType.CREATIVE);
            for(int x=-4;x<=4;x++)for(int y=-1;y<=5;y++){
                block(new BlockPos(x,y,4),Math.abs(x)>1 ?
                        (y==1?Blocks.f_50494_:Blocks.f_152555_) :
                        y==1?Blocks.f_50497_:y==0?Blocks.f_50499_:Blocks.f_152555_);
                block(new BlockPos(x,y,6),Blocks.f_50386_);
            }
            for(int z=0;z<=4;z++)for(int x=-4;x<=4;x++)block(new BlockPos(x,-1,z),Blocks.f_50470_);
        }
        if(tick==60){
            equip(p,"hmg",null);
            double[][] points={{.49,.5},{.35,.43},{.36,.61},{.47,.36},{.61,.58},{.59,.44}};
            for(var q:points){
                Vec3 delta=new Vec3(1+q[0],1+q[1],4).m_82546_(EYE);
                fire(p,EYE,delta.m_82541_().m_82490_(5.1));
            }
        }
        if(tick==65)Breaches.rocket(p,"nano_gl",new Vec3(.5,1.5,4),new Vec3(0,0,2.1));
        if(tick==72)Breaches.rocket(p,"wasp",new Vec3(-.5,1.5,4),new Vec3(0,0,2.1));
        if(tick==115){
            log("PHOTO hmg6="+Cover.size(new BlockPos(1,1,4))+" nano_gl="+Cover.size(new BlockPos(0,1,4))+" wasp="+Cover.size(new BlockPos(-1,1,4)));
        }
        frame=tick;
        if(tick>=125&&saved){done=true;log("PASS");}
        if(tick>=300&&!saved)throw new AssertionError("gallery missed frame");
    }
    static void view(Minecraft mc)throws Exception{
        if(frame<20||mc.f_91074_==null||mc.f_91080_!=null)return;
        mc.f_91066_.f_92062_=true;
        mc.f_91066_.m_231837_().m_231514_(36);
        if(frame>=120&&!saved){
            try(var shot=Screenshot.m_92279_(mc.m_91385_())){
                shot.m_85066_(Path.of("gallery.png"));
                log("PHOTO width="+shot.m_84982_());
            }
            saved=true;
        }
    }
}
