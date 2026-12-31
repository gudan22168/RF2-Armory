package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.Blocks;
import rf2.reticles.*;

final class Panels {
    static final double[] Z={3.45, -1.82, -2.22, -6.1, 3.45, 3.45};
    static final String[] NAME={"devices","near","distant","far","angled","dusk"};
    static volatile int stage=-1,taken=-1;
    static int since;
    static void server(ServerLevel l,ServerPlayer player)throws Exception{
        if(tick==30){
            setup(l,player);Bench.clear();
            for(int x=-18;x<=18;x++)for(int y=-1;y<=8;y++)
                l.m_46597_(new BlockPos(x,y,6),Blocks.f_50494_.m_49966_());
            var timer=ContactTrial.place(p,false,new BlockPos(-1,1,6),Direction.NORTH);
            var t=new CompoundTag();timer.m_7380_(t);t.m_128405_("Countdown",550);timer.m_7378_(t);
            ContactTrial.place(p,true,new BlockPos(0,1,6),Direction.NORTH);
            for(int x=-4;x<=3;x++)if(x < -1 || x > 0)ContactTrial.place(p,true,new BlockPos(x,1,6),Direction.NORTH);
        }
        if(tick>55 && stage==taken){
            if(taken==Z.length-1){done=true;log("PASS");return;}
            int next=stage+1;since=tick;
            if(next==5)l.m_8615_(17500L);
            p.m_8999_(l,next==4?2:0,0,Z[next],next==4?38:0,next==0||next>3?2.75f:1);
            stage=next;
        }
        if(tick>500)throw new AssertionError("panel view "+stage);
    }
    static int age;
    static void client(Minecraft mc)throws Exception{
        if(done || stage<0 || mc.f_91074_==null || stage==taken)return;
        mc.f_91066_.f_92062_=true;
        if(++age<(stage==5?46:18))return;
        var m=field(FieldClient.Load.class,"far");
        ok(m!=null && m!=mc.m_91304_().m_119409_(),"distance model loaded in view "+stage);
        Ward.save(mc,NAME[stage]);taken=stage;age=0;
    }
}
