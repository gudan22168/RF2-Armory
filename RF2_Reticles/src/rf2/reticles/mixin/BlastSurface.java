package rf2.reticles.mixin;

import com.tacz.guns.util.ExplodeUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rf2.reticles.CoverCuts;

/** Wait until the uncancelled explosion finishes entity damage and block
 * processing. A new crater must not amplify or duplicate this explosion. */
@Mixin(value=ExplodeUtil.class,remap=false)
abstract class BlastSurface {
    @Inject(method="createExplosion",at=@At(value="INVOKE",
        target="Lcom/tacz/guns/util/block/ProjectileExplosion;m_46075_(Z)V",shift=At.Shift.AFTER),require=0)
    private static void rf2$surface(Entity owner,Entity projectile,float damage,float radius,boolean push,
                                   boolean destroy,Vec3 point,CallbackInfo ci){
        CoverCuts.blast(owner,projectile,point,radius);
    }
}
