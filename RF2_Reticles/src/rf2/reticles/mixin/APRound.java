package rf2.reticles.mixin;

import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.util.TacHitResult;
import com.tacz.guns.config.common.AmmoConfig;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.injection.Redirect;
import rf2.reticles.Combat;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rf2.reticles.APFuse;
import rf2.reticles.APBounce;

@Mixin(value=EntityKineticBullet.class,remap=false)
abstract class APRound implements APBounce.Carrier {
    @Shadow private boolean explosion;
    @Shadow private boolean igniteEntity;
    @Shadow private int igniteEntityTime;
    @Shadow private float explosionDamage;
    @Shadow private float explosionRadius;
    @Shadow private boolean explosionKnockback;
    @Shadow private boolean explosionDestroyBlock;
    @Unique private APBounce rf2$motion;

    @Unique private APFuse.Blast rf2$blast() {
        return new APFuse.Blast(explosionDamage,explosionRadius,explosionKnockback,explosionDestroyBlock);
    }

    public void rf2$setBounce(APBounce state) { rf2$motion=state; }
    public boolean rf2$bouncing() { return rf2$motion!=null; }

    @Inject(method="m_8119_",at=@At(value="INVOKE",target="Lcom/tacz/guns/entity/EntityKineticBullet;onBulletTick()V"),cancellable=true)
    private void rf2$rebound(CallbackInfo ci) {
        if (rf2$motion==null) return;
        var bullet = (EntityKineticBullet)(Object)this;
        if (rf2$motion.step(bullet)) {
            if (bullet.m_9236_() instanceof ServerLevel)
                rf2$blast().detonate(bullet.m_19749_(),bullet,bullet.m_20182_());
            bullet.m_146870_();
        }
        ci.cancel();
    }

    // Normally the outer piercing loop disposes an explosive projectile even
    // after onHitEntity has been cancelled. Only our rebound needs to survive.
    @Inject(method="onBulletTick",at=@At(value="INVOKE",shift=At.Shift.AFTER,
        target="Lcom/tacz/guns/entity/EntityKineticBullet;onHitEntity(Lcom/tacz/guns/util/TacHitResult;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)V"),cancellable=true)
    private void rf2$stopPiercing(CallbackInfo ci) {
        if (rf2$motion!=null) ci.cancel();
    }

    // TaCZ calls onHitBlock even for MISS. Wait for its hit check and
    // cancellable AmmoHitBlockEvent before replacing the impact.
    @Inject(method="onHitBlock",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/projectile/Projectile;m_8060_(Lnet/minecraft/world/phys/BlockHitResult;)V"),cancellable=true)
    private void rf2$stickToSurface(BlockHitResult hit, Vec3 start, Vec3 end, CallbackInfo ci) {
        var bullet = (EntityKineticBullet)(Object)this;
        if (!APFuse.GUN.equals(bullet.getGunId()) && !APFuse.rebound(bullet)) return;
        Vec3 n = Vec3.m_82528_(hit.m_82434_().m_122436_());
        Vec3 p = hit.m_82450_().m_82549_(n.m_82490_(APBounce.CLEARANCE));
        if (APFuse.armed(bullet)) APFuse.attach(bullet,null,p,rf2$blast());
        else APBounce.start(bullet,p,n,false);
        ci.cancel();
    }

    @Inject(method="onHitEntity",at=@At("HEAD"),cancellable=true)
    private void rf2$stickToTarget(TacHitResult hit, Vec3 start, Vec3 end, CallbackInfo ci) {
        var bullet = (EntityKineticBullet)(Object)this;
        if (APFuse.GUN.equals(bullet.getGunId()) || APFuse.rebound(bullet)) {
            if (APFuse.armed(bullet)) APFuse.attach(bullet,hit.m_82443_(),hit.m_82450_(),rf2$blast());
            else APBounce.start(bullet,hit.m_82450_(),bullet.m_20184_().m_82541_().m_82490_(-1),true);
            ci.cancel();
            return;
        }
        if(!Combat.round(bullet) || !(bullet.m_9236_() instanceof ServerLevel))return;
        Entity victim=EntityKineticBullet.MaybeMultipartEntity.of(hit.m_82443_()).core();
        var policy=Combat.relation(bullet.m_19749_(),victim);
        if(!policy.direct())return;
        // Keep the outer TaCZ loop: it consumes one penetration or stops the projectile.
        // A protected impact must not emit an ordinary damage/kill event or reset hurt time.
        if(igniteEntity && AmmoConfig.IGNITE_ENTITY.get() && !policy.effects())victim.m_20254_(igniteEntityTime);
        if(explosion)rf2$blast().detonate(bullet.m_19749_(),bullet,hit.m_82450_());
        else Combat.contact(victim,hit.m_82450_());
        ci.cancel();
    }

    @Redirect(method="onHitEntity",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;m_20254_(I)V"))
    private void rf2$fire(Entity victim,int seconds){
        var bullet=(EntityKineticBullet)(Object)this;
        if(!Combat.round(bullet) || !Combat.relation(bullet.m_19749_(),victim).effects())victim.m_20254_(seconds);
    }
}
