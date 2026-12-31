package rf2.reticles;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Query the vanilla spatial index once per moving actor, never once per idle charge.
 * Test an actor's whole path against the octagonal body, including glancing hits. */
@Mod.EventBusSubscriber(modid=FieldKit.MOD)
public final class ContactField {
    // Model units from field_satchel, rendered at 0.56. The attachment point is
    // the centre of the item model, not the block centre or the actor's feet.
    static final double SCALE=.56/16, BACK=(8-6.555)*SCALE, FRONT=(10.246-8)*SCALE;
    private static final double R=6.78*SCALE,DIAGONAL=R*Math.sqrt(2);
    private static final Map<ServerLevel,ContactField> levels=new IdentityHashMap<>();
    private final ArrayList<LivingEntity> actors=new ArrayList<>();
    private final Map<LivingEntity,Vec3> previous=new IdentityHashMap<>();
    private long active;
    private double lo,hi;
    private ContactField(){}
    static void watch(ServerLevel l){
        levels.computeIfAbsent(l,key->new ContactField()).active=l.m_46467_();
    }
    @SubscribeEvent public static void loaded(net.minecraftforge.event.entity.EntityJoinLevelEvent e){
        if(e.getLevel() instanceof ServerLevel l && e.getEntity() instanceof Satchel s && s.contact() && s.side()>=0)watch(l);
    }
    @SubscribeEvent public static void actor(LivingEvent.LivingTickEvent e){
        var a=e.getEntity();
        if(!(a.m_9236_() instanceof ServerLevel l) || levels.isEmpty())return;
        var field=levels.get(l);
        if(field==null || !(a instanceof Enemy || Arena.actor(a)) || a.m_5833_())return;
        field.actors.add(a);
    }
    @SubscribeEvent public static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel l))return;
        var f=levels.get(l);
        if(f!=null)f.previous.remove(e.getEntity());
    }
    @SubscribeEvent public static void teleport(EntityTeleportEvent e){
        if(!(e.getEntity().m_9236_() instanceof ServerLevel l))return;
        var field=levels.get(l);
        if(field!=null)field.previous.remove(e.getEntity());
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload e){if(e.getLevel() instanceof ServerLevel l)levels.remove(l);}
    @SubscribeEvent public static void closed(ServerStoppedEvent e){levels.clear();}
    @SubscribeEvent public static void after(TickEvent.LevelTickEvent e){
        if(e.phase!=TickEvent.Phase.END || !(e.level instanceof ServerLevel l))return;
        var field=levels.get(l);
        if(field==null)return;
        if(field.active!=l.m_46467_()){levels.remove(l);return;}
        for(var actor:field.actors)field.check(l,actor);
        field.actors.clear();
    }
    private void check(ServerLevel l,LivingEntity a){
        if(a.m_213877_() || a.m_9236_()!=l || !a.m_6084_())return;
        Vec3 at=a.m_20182_();
        Vec3 before=previous.put(a,at);
        if(a.m_20147_() || a.m_5833_() || a instanceof Player p && p.m_7500_())return;
        if(CombatConfig.MONSTERS_ONLY.get() && Arena.actor(a))return;
        // Do not trace long jumps between unrelated positions after a teleport.
        var back=before==null || before.m_82557_(at)>36?Vec3.f_82478_:before.m_82546_(at);
        var box=a.m_20191_();
        for(var s:l.m_45976_(Satchel.class,box.m_82369_(back).m_82400_(.0001))){
            if(s.armed(l) && touches(l,s,box,back) && s.triggers(a))s.activate(l);
            if(!a.m_6084_())return;
        }
    }
    static AABB bounds(int side,Vec3 p){
        int axis=side/2;
        double low=(side&1)==0?FRONT:BACK,high=(side&1)==0?BACK:FRONT;
        double x=p.f_82479_,y=p.f_82480_,z=p.f_82481_;
        return new AABB(x-(axis==2?low:R),y-(axis==0?low:R),z-(axis==1?low:R),
                x+(axis==2?high:R),y+(axis==0?high:R),z+(axis==1?high:R));
    }
    private boolean clip(double point,double motion,double min,double max){
        if(Math.abs(motion)<1e-8)return point>=min && point<=max;
        double a=(min-point)/motion,b=(max-point)/motion;
        lo=Math.max(lo,Math.min(a,b));hi=Math.min(hi,Math.max(a,b));return lo<=hi;
    }
    private boolean panel(double u,double v,double n,double du,double dv,double dn,double hu,double hv,double hn){
        lo=0;hi=1;
        double a=hu+R,b=hv+R,d=hu+hv+DIAGONAL;
        return clip(n,dn,-BACK-hn,FRONT+hn) && clip(u,du,-a,a) && clip(v,dv,-b,b)
                && clip(u+v,du+dv,-d,d) && clip(u-v,du-dv,-d,d);
    }
    private boolean touches(ServerLevel l,Satchel s,AABB box,Vec3 back){
        var origin=s.m_20182_();
        var center=box.m_82399_();
        double x=center.f_82479_-origin.f_82479_,y=center.f_82480_-origin.f_82480_,z=center.f_82481_-origin.f_82481_;
        double u=back.f_82479_,v=back.f_82480_,w=back.f_82481_;
        double a=box.m_82362_()/2,b=box.m_82376_()/2,c=box.m_82385_()/2;
        int side=s.side(),sign=(side&1)==0?-1:1;
        boolean hit=switch(side/2){
            case 0->panel(x,z,y*sign,u,w,v*sign,a,c,b);
            case 1->panel(x,y,z*sign,u,v,w*sign,a,b,c);
            default->panel(y,z,x*sign,v,w,u*sign,b,c,a);
        };
        if(!hit)return false;
        // A panel overhanging a thin neighbouring partition must not sense through it.
        var point=center.m_82549_(back.m_82490_((lo+hi)*.5));
        return l.m_45547_(new ClipContext(origin,point,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,s))
                .m_6662_()==HitResult.Type.MISS;
    }
}
