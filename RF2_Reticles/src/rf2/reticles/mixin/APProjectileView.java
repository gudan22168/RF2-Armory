package rf2.reticles.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.renderer.entity.EntityBulletRenderer;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rf2.reticles.APFuse;
import rf2.reticles.APTrail;

@Mixin(value=EntityBulletRenderer.class,remap=false)
abstract class APProjectileView {
    @Inject(method="render(Lcom/tacz/guns/entity/EntityKineticBullet;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",at=@At("HEAD"),cancellable=true)
    private void rf2$startCluster(EntityKineticBullet bullet,float yaw,float partial,PoseStack pose,
            MultiBufferSource buffers,int light,CallbackInfo ci) {
        if (APFuse.NANO.equals(bullet.getGunId())) {
            APTrail.nano(bullet,partial,pose,buffers);
            ci.cancel();
            return;
        }
        if (!APFuse.GUN.equals(bullet.getGunId())) return;
        if (!APTrail.begin(bullet,partial,pose,buffers)) ci.cancel();
    }

    @Inject(method="render(Lcom/tacz/guns/entity/EntityKineticBullet;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",at=@At("RETURN"))
    private void rf2$endCluster(EntityKineticBullet bullet,float yaw,float partial,PoseStack pose,
            MultiBufferSource buffers,int light,CallbackInfo ci) {
        if (APFuse.GUN.equals(bullet.getGunId())) pose.m_85849_();
    }
}
