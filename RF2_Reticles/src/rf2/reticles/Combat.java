package rf2.reticles;

import com.tacz.guns.config.common.AmmoConfig;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.util.block.ProjectileExplosion;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

/** All decisions run on the server, at the instant a particular victim is affected. */
@Mod.EventBusSubscriber(modid=FieldKit.MOD)
public final class Combat {
    private Combat(){}
    public enum Relation {
        OTHER, FRIEND, BLOCKED;
        public boolean direct(){return this==BLOCKED || this==FRIEND && CombatConfig.DIRECT.get();}
        boolean blast(){return this==BLOCKED || this==FRIEND && CombatConfig.BLAST.get();}
        public boolean effects(){return this==BLOCKED || this==FRIEND && CombatConfig.EFFECTS.get();}
        boolean spider(){return this==BLOCKED || this==FRIEND && CombatConfig.SPIDERS.get();}
    }
    public static boolean rf2(ResourceLocation id){return id!=null && "rf2".equals(id.m_135827_());}
    public static boolean round(Entity e){return e instanceof EntityKineticBullet b && rf2(b.getGunId());}

    static String allegiance(LivingEntity owner){
        Arena.Seat seat=Arena.seat(owner);
        if(seat!=null)return seat.key();
        var team=owner.m_5647_();
        var squad=Squads.id(owner);
        return "outside/"+(squad==null?"":squad)+"/"+(team==null?"":team.m_5758_());
    }

    public static Relation relation(Entity owner,Entity target){
        if(!(target instanceof LivingEntity victim))return Relation.OTHER;
        if(victim.m_5833_() || victim instanceof Player p && p.m_7500_())return Relation.BLOCKED;
        if(owner==target || !(owner instanceof LivingEntity source))return Relation.OTHER;
        if(source instanceof Player a && victim instanceof Player b && !a.m_7099_(b))return Relation.BLOCKED;
        if(victim instanceof SpiderBomb device){
            LivingEntity operator=device.thrower();
            if(operator==source)return Relation.FRIEND;
            if(operator!=null && !(operator instanceof SpiderBomb))return relation(source,operator);
        }
        var from=Arena.seat(source);
        var to=Arena.seat(victim);
        if(to!=null && to.safe() || from!=null && from.frozen())return Relation.BLOCKED;
        if(from!=null && to!=null && from.session().equals(to.session())){
            return from.team().equals(to.team())?Relation.FRIEND:Relation.OTHER;
        }
        // A bystander or a participant in a different session uses the outside rule.
        if(source instanceof Player && victim instanceof Player){
            var squad=Squads.id(source);
            if(squad!=null && squad.equals(Squads.id(victim)))return Relation.FRIEND;
        }
        if(source.m_7307_(victim)){
            if(AmmoConfig.IGNORE_TEAM_FRIENDLY_FIRE.get() && source.m_5647_()!=null
                    && !source.m_5647_().m_6260_())return Relation.BLOCKED;
            return Relation.FRIEND;
        }
        return Relation.OTHER;
    }
    static boolean hostile(LivingEntity owner,LivingEntity other){
        if(other==owner || !other.m_6084_() || other.m_20147_() || other.m_5833_())return false;
        if(Arena.bot(other) && Arena.seat(other)==null)return false;
        return (other instanceof Enemy || Arena.actor(other)) && relation(owner,other)==Relation.OTHER;
    }

    // Forge invokes this before TaCZ computes exposure, impulse and its player knockback packet.
    // Do not cancel the explosion, clear previous debuffs or modify hostile victims.
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void blast(ExplosionEvent.Detonate event){
        var explosion=event.getExplosion();
        if(!(explosion instanceof ProjectileExplosion) || !(explosion.m_253049_() instanceof Projectile source)
                || !(source.m_9236_() instanceof ServerLevel level))return;
        // Map protection is independent of gun-pack scope and of the friendly-fire switches.
        boolean protectedMap=Arena.protectedMap(level);
        if(protectedMap)event.getAffectedBlocks().clear();
        if(!round(source) && !(source instanceof Satchel))return;
        var owner=source.m_19749_();
        if(!protectedMap && !event.getAffectedBlocks().isEmpty()){
            event.getAffectedBlocks().removeIf(pos->!TerrainPolicy.mayModify(level,owner,pos));
        }
        if(source instanceof Satchel charge && charge.contact())
            event.getAffectedEntities().removeIf(charge::protects);
        else event.getAffectedEntities().removeIf(e->shieldBlast(owner,e));
    }
    static boolean shieldBlast(Entity source,Entity target){
        var policy=relation(source,target);
        return policy.blast() || target instanceof SpiderBomb && policy.spider();
    }
    private static final Map<Entity,Long> LAST=new WeakHashMap<>();
    private static final DustParticleOptions SPARK=new DustParticleOptions(new Vector3f(.41f,.9f,1),.75f);
    public static void contact(Entity target,Vec3 at){
        if(!(target.m_9236_() instanceof ServerLevel level))return;
        long now=level.m_46467_();
        if(now-LAST.getOrDefault(target,-10L)<3)return;
        LAST.put(target,now);
        level.m_8767_(SPARK,at.f_82479_,at.f_82480_,at.f_82481_,4,.045,.045,.045,0);
        FieldKit.play(level,at,FieldKit.SKIP,.34f,1.48f);
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent event){LAST.clear();Arena.clear();}
}
