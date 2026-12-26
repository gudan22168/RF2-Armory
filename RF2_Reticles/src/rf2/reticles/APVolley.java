package rf2.reticles;

import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Server-only. A volley belongs to one trigger pull. Only overlapping hits
 * share a clock. No damage or immunity state is changed on the victim. */
final class APVolley {
    // Values never hold a shooter, projectile, victim or level. A round lost
    // to another mod or despawned without impact can be garbage-collected.
    private static final Map<LivingEntity,APVolley> LAST=new WeakHashMap<>();
    private static final Map<EntityKineticBullet,APVolley> FLIGHT=new WeakHashMap<>();
    private final List<Cluster> hits=new ArrayList<>(5);
    private final long tick;
    private final boolean sticky;
    private final double angle;
    private final int gap=ArmoryRules.ticks("mkap97","wave_gap_ticks");
    private int count;

    private APVolley(long tick,boolean sticky,double angle){
        this.tick=tick;
        this.sticky=sticky;
        this.angle=angle;
    }

    static double launch(LivingEntity shooter,EntityKineticBullet bullet,boolean sticky){
        long now=bullet.m_9236_().m_46467_();
        APVolley v=LAST.get(shooter);
        if(v==null || v.tick!=now || v.sticky!=sticky || v.count>=5){
            v=new APVolley(now,sticky,sticky ? 0 : bullet.getRandom().m_188500_()*Math.PI*2);
            LAST.put(shooter,v);
        }
        if(v.gap>0)FLIGHT.put(bullet,v);
        return v.angle+v.count++*Math.PI*.8;
    }

    private static final class Cluster {
        final int anchor;
        final Vec3 at;
        final long second;
        boolean delayNext=true;
        Cluster(int anchor,Vec3 at,long second){
            this.anchor=anchor;
            this.at=at;
            this.second=second;
        }
        boolean overlaps(int id,Vec3 point){
            // Follow a direct attachment even when its target moves. Do not
            // delay the first direct hit on a different actor in a crowd.
            if(anchor!=0 && id!=0)return anchor==id;
            return at.m_82557_(point)<=4; // two blocks from the first impact
        }
    }

    static int fuse(EntityKineticBullet bullet,Entity target,Vec3 point,int base){
        APVolley v=FLIGHT.remove(bullet);
        if(v==null)return base;
        long now=bullet.m_9236_().m_46467_();
        int id=target==null ? 0 : target.m_19879_();
        for(var hit:v.hits){
            if(!hit.overlaps(id,point))continue;
            // Even a partial pair gets a follow-up. The first, third and
            // fifth rounds retain their native timer including bounce jitter.
            boolean delay=hit.delayNext;
            hit.delayNext=!delay;
            return delay ? (int)Math.max(base,hit.second-now) : base;
        }
        v.hits.add(new Cluster(id,point,now+base+v.gap));
        return base;
    }
}
