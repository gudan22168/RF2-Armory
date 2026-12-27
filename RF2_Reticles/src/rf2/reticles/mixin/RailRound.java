package rf2.reticles.mixin;

import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.util.EntityUtil;
import com.tacz.guns.util.TacHitResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rf2.reticles.RailShot;
import java.util.Comparator;
import java.util.HashSet;
import java.util.ArrayList;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value=EntityKineticBullet.class,remap=false)
abstract class RailRound {
    @Shadow protected abstract void onHitEntity(TacHitResult hit,Vec3 start,Vec3 end);

    @Unique private ArrayList<TacHitResult> rf2$players;
    @Unique private Vec3 rf2$from,rf2$to;
    @Unique private int rf2$lead;

    @Inject(method="m_8119_",at=@At("HEAD"),cancellable=true)
    private void rf2$discharge(CallbackInfo ci) {
        var bullet=(EntityKineticBullet)(Object)this;
        if(!RailShot.GUN.equals(bullet.getGunId()))return;
        if(bullet.m_9236_() instanceof ServerLevel level) {
            // Keep the launch-time intersections. A short visual lead is
            // confined to players, without another raycast or a second packet.
            if (rf2$players!=null) {
                if (--rf2$lead<=0) {
                    for (var h:rf2$players) {
                        var target=h.m_82443_();
                        if (target.m_9236_()==level && target.m_6084_() && !target.m_213877_() && !target.m_5833_())
                            onHitEntity(h,rf2$from,rf2$to);
                    }
                    rf2$players.clear();
                    bullet.m_146870_();
                }
                ci.cancel();return;
            }
            if (((net.minecraftforge.common.extensions.IForgeEntity)bullet).getPersistentData().m_128471_("rf2:resolved")) {
                bullet.m_146870_();ci.cancel();return;
            }
            Vec3 start=bullet.m_20182_(), velocity=bullet.m_20184_();
            Vec3 span=velocity.m_82541_().m_82490_(RailShot.RANGE), end=start.m_82549_(span);
            // TaCZ uses the projectile velocity for the broad phase, and the two
            // endpoints for exact hitboxes, including headshots and moving targets.
            bullet.m_20256_(span);
            var hits=EntityUtil.findEntitiesOnPath(bullet,start,end);
            bullet.m_20256_(velocity);
            var owner=bullet.m_19749_();
            int lead=rf2.reticles.ArmoryRules.railLead();
            rf2.reticles.CoverCuts.rail(level,bullet,start,end);
            new RailShot(owner==null ? -1:owner.m_19879_(),start,end,lead).broadcast(level);
            if(hits!=null) {
                hits.sort(Comparator.comparingDouble(h->start.m_82557_(h.getHitPos())));
                var damaged=new HashSet<Integer>();
                for(var hit:hits) {
                    var entity=hit.getEntity();
                    var core=EntityKineticBullet.MaybeMultipartEntity.of(entity).core();
                    if(core==bullet.m_19749_() || (core instanceof LivingEntity living
                        && !RailShot.inRange(start,RailShot.echoPosition(living,1))))continue;
                    if(!RailShot.inRange(start,hit.getHitPos()) || !damaged.add(core.m_19879_()))continue;
                    if(core instanceof ServerPlayer && entity==core) {
                        if(rf2$players==null)rf2$players=new ArrayList<>();
                        rf2$players.add(new TacHitResult(hit));
                    } else onHitEntity(new TacHitResult(hit),start,end);
                }
            }
            if(rf2$players!=null){
                rf2$from=start;rf2$to=end;rf2$lead=lead;
                ((net.minecraftforge.common.extensions.IForgeEntity)bullet).getPersistentData().m_128379_("rf2:resolved",true);
                ci.cancel();return;
            }
        }
        bullet.m_146870_();
        ci.cancel();
    }
}
