package localqa;
import static localqa.Probe.*;
import static localqa.Range.*;
import static localqa.Cs.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.api.entity.*;
import com.tacz.guns.entity.EntityKineticBullet;
import rf2.reticles.*;
public final class Arsenal {
    record Scene(String id,String expected,FireMode mode,int size,boolean cluster,boolean covered,int range){}
    static final Scene[] scenes={
        new Scene("mkap97","mkap97",FireMode.AUTO,5,false,false,16),
        new Scene("mkap97","mkap97",FireMode.SEMI,5,true,false,16),
        new Scene("nano_gl","nano_gl",FireMode.AUTO,1,false,true,16),
        new Scene("nano_gl","nano_gl",FireMode.SEMI,1,false,false,16),
        new Scene("wasp","wasp",FireMode.SEMI,0,false,false,4),
        new Scene("wasp","wasp",FireMode.SEMI,0,false,false,18),
        new Scene("wasp","wasp",FireMode.SEMI,1,false,false,18),
        new Scene("shotgun","shotgun_fire",FireMode.SEMI,7,true,false,10),
        new Scene("assault_rifle","assault_rifle",FireMode.BURST,-1,false,false,22),
        new Scene("assault_rifle","assault_rifle",FireMode.AUTO,-1,false,false,7),
        new Scene("precision_rifle","precision_rifle",FireMode.SEMI,-1,false,false,16),
        new Scene("precision_rifle","precision_rifle",FireMode.AUTO,-1,false,false,8)
    };
    static final List<EntityKineticBullet> current=new ArrayList<>();
    static void observe(EntityJoinLevelEvent event){
        if(flags.contains("arsenal")&&event.getLevel() instanceof ServerLevel && event.getEntity() instanceof EntityKineticBullet b
            && b.m_19749_()==shooter)current.add(b);
    }
    static void run(ServerLevel level,ServerPlayer player)throws Exception{
        if(tick==28){start(level,player);set(d,"paused",true);}
        if(tick<30)return;
        int idx=(tick-30)/48,frame=(tick-30)%48;
        if(idx>=scenes.length)return;
        Scene scene=scenes[idx];
        if(frame==0){
            position(shooter,.5,.5);position(opponent,.5,scene.range+.5);position(peer,scene.cluster?2.5:24,scene.range+.5);
            position(ally,idx==5?1.85:-5,idx==5?scene.range:1);
            current.clear();
            var block=scene.covered?Blocks.f_50069_:Blocks.f_50016_;
            w.m_46597_(new BlockPos(0,0,scene.range-2),block.m_49966_());
            kit(scene.id,null);
            shooter.m_6710_(null);
        }
        if(frame==25||frame==30){
            set(d,"paused",false);shooter.m_6710_(opponent);
            boolean hold=BotTactics.hold(shooter,opponent);
            var st=shooter.m_21205_();var gun=IGun.getIGunOrNull(st);
            log("scene "+idx+" hold="+hold+" "+id()+" mode="+gun.getFireMode(st)+" ammo="+rounds());
            if(frame==30){
                ok(id().equals(scene.expected) && gun.getFireMode(st)==scene.mode,"situational choice "+scene.id+" "+scene.mode);
                if(scene.size>=0){
                    int before=rounds();
                    var op=IGunOperator.fromLivingEntity(shooter);
                    if(idx==6){
                        position(ally,1,scene.range+.5);
                        var denied=op.shoot(()->0f,()->0f);
                        ok(denied!=ShootResult.SUCCESS && rounds()==before && current.isEmpty(),"late ally entering splash cancels trigger");
                        position(ally,-5,1);
                    }
                    var fired=op.shoot(()->0f,()->0f);
                    log("real trigger "+fired+" hold="+hold+" projectiles="+current.size()+" spent="+(before-rounds()));
                    if(scene.size==0){ok(hold && fired!=ShootResult.SUCCESS && before==rounds() && current.isEmpty(),"unsafe launcher held, no debit");}
                    else {
                        ok(!hold && fired==ShootResult.SUCCESS,"gun can shoot "+idx);
                        ok(current.size()==scene.size,"projectile count "+current.size());
                        int expected=idx<2?5:1;
                        ok(before-rounds()==expected,"ammo debit "+expected);
                        for(var b:current){
                            if(APFuse.armed(b)!=(idx==0)||APFuse.rebound(b)!=(idx==2))throw new AssertionError("projectile state "+idx);
                            b.m_146870_();
                        }
                        if(idx<7)ok(BotTactics.hold(shooter,opponent),"fuse selector is not rapid fire");
                    }
                }
            }
            set(d,"paused",true);
        }
        if(frame==45)w.m_46597_(new BlockPos(0,0,scene.range-2),Blocks.f_50016_.m_49966_());
    }
}
