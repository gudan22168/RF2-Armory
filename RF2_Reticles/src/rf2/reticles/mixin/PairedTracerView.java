package rf2.reticles.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.renderer.entity.EntityBulletRenderer;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rf2.reticles.DualClient;
import rf2.reticles.PairedTracer;

@Mixin(value=EntityBulletRenderer.class,remap=false)
abstract class PairedTracerView {
    @Inject(method="render(Lcom/tacz/guns/entity/EntityKineticBullet;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",at=@At("HEAD"),cancellable=true)
    private void rf2$hideRailProjectile(EntityKineticBullet bullet,float yaw,float partial,PoseStack pose,
            net.minecraft.client.renderer.MultiBufferSource buffers,int light,CallbackInfo ci) {
        if(rf2.reticles.RailShot.GUN.equals(bullet.getGunId()))ci.cancel();
    }
    @Inject(method="renderTracerAmmo",at=@At("HEAD"))
    private void rf2$origin(EntityKineticBullet bullet,float[] rgba,float partial,PoseStack pose,int light,CallbackInfo ci) {
        byte side=((PairedTracer)bullet).rf2$side();
        var owner=bullet.m_19749_();
        if (side==0 || owner==null) return;
        var mc=Minecraft.m_91087_();
        if (owner==mc.f_91074_ && mc.f_91066_.m_92176_().m_90612_()) {
            if (bullet.getFirstPersonRenderOffset()==null) {
                var muzzle=DualClient.muzzle(side);
                if (muzzle==null) return;
                var cam=mc.f_91063_.m_109153_();
                bullet.setCameraXRot(cam.m_90589_());
                bullet.setCameraYRot(cam.m_90590_());
                bullet.setFirstPersonRenderOffset(muzzle);
            }
        } else {
            // TaCZ's world tracer uses the physical shot line. Blend the near
            // segment from the visible arm into that line over its first blocks.
            var eye=owner.m_20299_(partial);
            double fade=Math.max(0,1-bullet.m_20318_(partial).m_82554_(eye)/30);
            double yaw=Math.toRadians(owner.m_146908_());
            Vec3 offset=owner.m_20154_().m_82490_(.56).m_82520_(-Math.cos(yaw)*.28*side,-.21,-Math.sin(yaw)*.28*side);
            pose.m_85836_();
            pose.m_85837_(offset.f_82479_*fade,offset.f_82480_*fade,offset.f_82481_*fade);
        }
    }
    @Inject(method="renderTracerAmmo",at=@At("RETURN"))
    private void rf2$restore(EntityKineticBullet bullet,float[] rgba,float partial,PoseStack pose,int light,CallbackInfo ci) {
        var mc=Minecraft.m_91087_();
        if (((PairedTracer)bullet).rf2$side()!=0 && bullet.m_19749_()!=null
            && !(bullet.m_19749_()==mc.f_91074_ && mc.f_91066_.m_92176_().m_90612_())) pose.m_85849_();
    }
}
