package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import java.nio.file.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import rf2.reticles.Satchel;

final class FallSave {
    static final BlockPos shelf=new BlockPos(0,82,5);
    static final Path file=Path.of("falling.id");
    static final AABB AREA=new AABB(-2,-3,2,3,100,9);
    static Satchel c;
    static int joined;
    static boolean dropping;
    static void load(EntityJoinLevelEvent e){
        if(e.getLevel() instanceof ServerLevel && e.getEntity() instanceof Satchel s){
            c=s;joined++;
            dropping=s.contact() && s.side()<0 && s.m_20186_()>4 && s.m_20184_().f_82480_<0;
            log("LOAD FALL id="+s.m_20148_()+" face="+s.side()+" y="+s.m_20186_()+" vy="+s.m_20184_().f_82480_);
        }
    }
    static void run(ServerLevel l, ServerPlayer actor)throws Exception{
        if(flags.contains("fallstart")){
            if(tick==25){
                setup(l,actor);ContactTrial.stone(shelf);
                c=ContactTrial.place(p,true,shelf,Direction.UP);
            }
            if(tick==31)ContactTrial.air(shelf);
            if(tick==36){
                ok(c.contact() && c.side()==-1 && c.m_20184_().f_82480_<0,"fall begun before quit");
                Files.writeString(file,c.m_20148_().toString());
                log("SAVE FALL y="+c.m_20186_()+" vy="+c.m_20184_().f_82480_);
                done=true;log("PASS");
            }
            return;
        }
        if(tick==19){
            w=l;p=actor;
            ok(joined==1 && dropping && c.m_20148_().toString().equals(Files.readString(file)),"fall UUID and downward motion preserved");
            ok(c.m_19749_()==p && c.side()==-1 && ContactTrial.exploded.isEmpty(),"owner restored before landing");
        }
        if(tick==130){
            ok(joined==1 && c.side()==1 && c.contact() && l.m_45976_(Satchel.class,AREA).size()==1 && Math.abs(c.m_20186_()-.052)<.01,"one device reattached after restart");
            husk(.5,5.5);
        }
        if(tick==141){
            ok(c.m_213877_() && ContactTrial.exploded.size()==1,"one burst on new surface only");
            done=true;log("PASS");
        }
    }
}
