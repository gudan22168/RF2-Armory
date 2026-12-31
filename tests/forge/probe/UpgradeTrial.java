package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import rf2.reticles.*;

final class UpgradeTrial {
    static int first,bursts;
    static long joined,boom;
    static UUID id;
    static void join(EntityJoinLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel l) || !(e.getEntity() instanceof Satchel s) || s.contact())return;
        var tag=new CompoundTag();s.m_7380_(tag);first=tag.m_128451_("Countdown");
        id=s.m_20148_();joined=l.m_46467_();
        log("OLDLOADED "+id+" side="+s.side()+" remaining="+first+" clock="+joined);
    }
    static void blast(ExplosionEvent.Detonate e){
        if(e.getExplosion().m_253049_() instanceof Satchel s && s.m_9236_() instanceof ServerLevel l && !s.contact()){
            bursts++;boom=l.m_46467_();
            log("OLDBURST "+s.m_20148_()+" clock="+boom+" elapsed="+(boom-joined));
        }
    }
    static void run(ServerLevel l,ServerPlayer actor)throws Exception{
        boolean next=flags.contains("revisit");
        if(tick==20){
            p=actor;w=l;
            ok(!p.m_7500_(),"survival world retained");
            ok(!((net.minecraftforge.common.ForgeConfigSpec.BooleanValue)field(CombatConfig.class,"MONSTERS_ONLY")).get(),"default monstersOnly=false");
            ok(LoadoutTrial.choice().equals("satchel"),"1.1 equipped retained");
            for(int i=0;i<6;i++){
                var k=FieldKit.Kind.values()[i];
                ok(Bench.get(1+i).m_150930_(k.item()) && Bench.get(1+i).m_41613_()==1+i,"retained slot "+(1+i)+" "+k.id);
            }
            var stack=Bench.get(0);
            ok(NanoFuse.launcher(stack) && NanoFuse.fitted(stack)==next && stack.m_41786_().getString().equals("Old / Nova")
                    && ((IGun)stack.m_41720_()).getCurrentAmmoCount(stack)==3 && ((IGun)stack.m_41720_()).getFireMode(stack)==FireMode.AUTO,"mode, ammo, custom name, fitted="+next);
            var all=l.m_45976_(Satchel.class,new AABB(-9,-6,-9,10,12,14));
            if(!next){
                ok(first>16 && first<64 && all.size()==1 && all.get(0).m_20148_().equals(id) && all.get(0).side()==2
                        && !all.get(0).contact(),"1.1 timed save kept original count, wall and variant");
            }else{
                ok(all.size()==1 && all.get(0).contact() && all.get(0).side()==1 && all.get(0).m_19749_()==p
                        && all.get(0).m_20148_().toString().equals(java.nio.file.Files.readString(java.nio.file.Path.of("deployed.id"))),"survival contact persisted UUID, owner and face");
                ok(Bench.parts()==0,"no loose duplicate");
                Bench.open(w,Bench.ORIGIN,p);
                Bench.buy("REMOVE",0,1);
                ok(!NanoFuse.fitted(Bench.get(0)) && Bench.parts()==1,"persisted launcher returns one, even after restart");
                p.m_6915_();
                husk(.5,5.5);
            }
        }
        if(next && tick==34){
            ok(l.m_45976_(Satchel.class,new AABB(-9,-6,-9,10,12,14)).isEmpty() && ContactTrial.exploded.size()==1,"survival contact still active, one burst");
            done=true;log("PASS");
        }
        if(!next && tick==78){
            ok(bursts==1 && boom-joined>=first-1 && boom-joined<=first+2,"stock timer continued after upgrade");
            Bench.place(l,Bench.ORIGIN);Bench.open(l,Bench.ORIGIN,p);
            Bench.put(7,"rf2_reticles:short_fuse",1);
            ok(Bench.parts()==1,"one loose fuse before fitting");
            Bench.buy("FIT",0,1);
            ok(Bench.parts()==0 && NanoFuse.fitted(Bench.get(0)),"survival fit consumed one fuse");
            p.m_6915_();
            var c=ContactTrial.ground();
            java.nio.file.Files.writeString(java.nio.file.Path.of("deployed.id"),c.m_20148_().toString());
            log("DEPLOYED "+c.m_20148_());
        }
        if(!next && tick==92){done=true;log("PASS");}
    }
}
