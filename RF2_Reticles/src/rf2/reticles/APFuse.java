package rf2.reticles;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.util.ExplodeUtil;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.common.extensions.IForgeEntity;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** A stuck bomblet has no further ballistic ticks. Keep the TaCZ damage
 * source for attribution, with a separate short fuse for each impact. */
@Mod.EventBusSubscriber(modid="rf2_reticles")
public final class APFuse {
    public static final ResourceLocation GUN = new ResourceLocation("rf2","mkap97");
    public static final ResourceLocation NANO=new ResourceLocation("rf2","nano_gl");
    private static final String BANK="rf2:rebound";
    private static final String ARMED = "rf2:sticky";
    private static final DustParticleOptions MINT = new DustParticleOptions(new Vector3f(.15f,1,.35f),.7f);
    private static final DustParticleOptions FLASH = new DustParticleOptions(new Vector3f(.82f,1,.54f),.95f);
    private static final Map<ServerLevel,List<APFuse>> ACTIVE = new HashMap<>();
    private record Volley(long tick,double angle,int count) {}
    private static final Map<LivingEntity,Volley> VOLLEYS = new WeakHashMap<>();

    /** Values resolved by TaCZ for this projectile, including the server's
     * terrain permission and damage multiplier. Both fuses use the same path. */
    public record Blast(float damage, float radius, boolean knockback, boolean destroyBlock) {
        public void detonate(Entity owner, EntityKineticBullet source, Vec3 at) {
            ExplodeUtil.createExplosion(owner,source,damage,radius,knockback,destroyBlock,at);
        }
    }

    private final EntityKineticBullet source;
    private final Entity owner, anchor;
    private final Vec3 offset, glow;
    private Vec3 pos;
    private final Blast blast;
    private int remaining = ArmoryRules.ticks("mkap97","sticky_ticks");

    private APFuse(EntityKineticBullet bullet, Entity target, Vec3 at, Blast blast) {
        source = bullet;
        owner = bullet.m_19749_();
        anchor = target;
        pos = at;
        offset = target == null ? Vec3.f_82478_ : at.m_82546_(target.m_20182_());
        // Bulky animated models can extend past the collision box.
        // Push only the fuse spark outwards, leaving the blast at the hit.
        glow = target == null ? Vec3.f_82478_ :
                bullet.m_20184_().m_82541_().m_82490_(-Math.min(.53,target.m_20205_()*.32));
        this.blast = blast;
    }

    @SubscribeEvent
    public static void launch(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel)
                || !(event.getEntity() instanceof EntityKineticBullet bullet)
                || !(GUN.equals(bullet.getGunId()) || NANO.equals(bullet.getGunId()))
                || !(bullet.m_19749_() instanceof LivingEntity shooter)) return;
        var stack = shooter.m_21205_();
        if(NANO.equals(bullet.getGunId())) {
            if (stack.m_41720_() instanceof IGun gun && NANO.equals(gun.getGunId(stack))
                    && gun.getFireMode(stack)==FireMode.AUTO)
                ((IForgeEntity)bullet).getPersistentData().m_128379_(BANK,true);
            return;
        }
        if (stack.m_41720_() instanceof IGun gun && GUN.equals(gun.getGunId(stack))
                && gun.getFireMode(stack) == FireMode.AUTO) {
            // Snapshot the mode at launch, even if the shooter swaps items.
            ((IForgeEntity)bullet).getPersistentData().m_128379_(ARMED, true);
        } else {
            // Rotate the spread for each volley. The star order also keeps
            // partial volleys separated, without overriding TaCZ aim error.
            long tick=bullet.m_9236_().m_46467_();
            var v=VOLLEYS.get(shooter);
            if (v==null || v.tick()!=tick || v.count()>=5)
                v=new Volley(tick,bullet.getRandom().m_188500_()*Math.PI*2,0);
            double angle=v.angle()+v.count()*Math.PI*.8;
            VOLLEYS.put(shooter,new Volley(tick,v.angle(),v.count()+1));
            var velocity=bullet.m_20184_();
            double speed=velocity.m_82553_();
            var axis=velocity.m_82541_();
            var across=axis.m_82537_(new Vec3(0,1,0)).m_82541_();
            if (across.m_82553_()<.1) across=new Vec3(1,0,0);
            var up=across.m_82537_(axis);
            double spread=.049+bullet.getRandom().m_188500_()*.02;
            var direction=axis.m_82549_(across.m_82490_(spread*Math.cos(angle)))
                    .m_82549_(up.m_82490_(spread*.7*Math.sin(angle)));
            bullet.m_20256_(direction.m_82541_().m_82490_(speed));
        }
    }

    public static boolean rebound(EntityKineticBullet bullet) {
        return NANO.equals(bullet.getGunId()) && bullet.m_9236_() instanceof ServerLevel
                && ((IForgeEntity)bullet).getPersistentData().m_128471_(BANK);
    }

    public static boolean armed(EntityKineticBullet bullet) {
        return GUN.equals(bullet.getGunId()) && bullet.m_9236_() instanceof ServerLevel
                && ((IForgeEntity)bullet).getPersistentData().m_128471_(ARMED);
    }

    public static void attach(EntityKineticBullet bullet, Entity target, Vec3 point, Blast blast) {
        ServerLevel level = (ServerLevel)bullet.m_9236_();
        if (!bullet.m_213877_()) {
            var fuse = new APFuse(bullet,target,point,blast);
            ACTIVE.computeIfAbsent(level,k -> new ArrayList<>()).add(fuse);
            bullet.m_146870_();
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        var list = ACTIVE.get(level);
        if (list == null) return;
        for (int i = list.size()-1; i >= 0; --i) {
            APFuse f = list.get(i);
            if (f.anchor != null && f.anchor.m_9236_() == level && f.anchor.m_6084_())
                f.pos = f.anchor.m_20182_().m_82549_(f.offset);
            Vec3 p = f.pos;
            if (--f.remaining == 0) {
                list.remove(i);
                f.blast.detonate(f.owner,f.source,p);
            } else if (f.remaining % 3 == 2 || f.remaining <= 4) {
                boolean bright = f.remaining <= 4 || f.remaining % 9 == 2;
                var spark = p.m_82549_(f.glow);
                level.m_8767_(bright ? FLASH : MINT,spark.f_82479_,spark.f_82480_,spark.f_82481_,1,.008,.008,.008,0);
            }
        }
        if (list.isEmpty()) ACTIVE.remove(level);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) ACTIVE.remove(level);
    }
}
