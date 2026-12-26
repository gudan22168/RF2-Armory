package rf2.reticles;

import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** One brief flash per victim, even when several pellets land together.
 * The server's TaCZ config and vanilla fire immunity govern ignition. */
@Mod.EventBusSubscriber(modid="rf2_reticles")
public final class IncendiaryImpact {
    private static final ResourceLocation GUN=new ResourceLocation("rf2","shotgun_fire");
    private static final Map<Entity,Long> LAST=new WeakHashMap<>();
    @SubscribeEvent
    public static void hit(EntityHurtByGunEvent.Post e) {
        if (e.getLogicalSide()!=LogicalSide.SERVER || !GUN.equals(e.getGunId()) || e.getAmount()<=0) return;
        Entity victim=e.getHurtEntity();
        if (victim==null || !(victim.m_9236_() instanceof ServerLevel level)) return;
        long now=level.m_46467_();
        if (now-LAST.getOrDefault(victim,-10L)<4) return;
        LAST.put(victim,now);
        var center=victim.m_20191_().m_82399_();
        for (String name:new String[]{"flame","large_smoke"}) {
            if (ForgeRegistries.PARTICLE_TYPES.getValue(new ResourceLocation("minecraft",name)) instanceof SimpleParticleType type) {
                boolean smoke=name.equals("large_smoke");
                level.m_8767_(type,center.f_82479_,center.f_82480_+(smoke?.45:0),center.f_82481_,
                    smoke?8:18,.28,.36,.28,smoke?.037:.071);
            }
        }
    }
}

