package rf2.reticles.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.particle.ThirdPersonMuzzleParticleManager;
import com.tacz.guns.client.renderer.item.GunItemTransforms;
import com.tacz.guns.client.resource.pojo.TransformScale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rf2.reticles.RailBeam;
import rf2.reticles.RailDock;
import rf2.reticles.RailFlux;
import rf2.reticles.RailShot;

@Mixin(value=BedrockGunModel.class,remap=false)
abstract class RailModel {
    @Unique private static final String RF2_RENDER="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/client/renderer/RenderType;IIFFFFLnet/minecraft/client/renderer/MultiBufferSource;)V";
    @Unique private boolean rf2$restore;
    @Unique private RailDock rf2$dockSnapshot;
    @Unique private float rf2$oldX,rf2$oldZ,rf2$oldY;
    @Inject(method=RF2_RENDER,at=@At("HEAD"))
    private void rf2$thirdPose(PoseStack pose,ItemStack stack,ItemDisplayContext ctx,RenderType type,
            int light,int overlay,float r,float g,float b,float a,MultiBufferSource buffers,CallbackInfo ci) {
        if(ctx!=ItemDisplayContext.THIRD_PERSON_RIGHT_HAND && ctx!=ItemDisplayContext.THIRD_PERSON_LEFT_HAND)return;
        if(!(stack.m_41720_() instanceof IGun gun) || !RailShot.GUN.equals(gun.getGunId(stack)))return;
        var holder=ThirdPersonMuzzleParticleManager.currentEntity;
        var local=Minecraft.m_91087_().f_91074_;
        if(holder==null && local!=null && local.m_21205_()==stack)holder=local;
        if(holder==null)return;
        var model=(BedrockGunModel)(Object)this;
        var cell=model.getNode("magazine");
        if(cell==null || model.getRootNode()==null)return;
        var op=IGunOperator.fromLivingEntity(holder);
        var reload=op.getSynReloadState();
        rf2$oldX=cell.offsetX;rf2$oldZ=cell.offsetZ;rf2$oldY=cell.offsetY;rf2$restore=true;
        rf2$dockSnapshot=RailDock.apply(model,cell,reload);
    }
    @Inject(method=RF2_RENDER,at=@At("RETURN"))
    private void rf2$restoreThirdPose(PoseStack pose,ItemStack stack,ItemDisplayContext ctx,RenderType type,
            int light,int overlay,float r,float g,float b,float a,MultiBufferSource buffers,CallbackInfo ci) {
        if(stack.m_41720_() instanceof IGun gun && RailShot.GUN.equals(gun.getGunId(stack)))
            RailFlux.render((BedrockGunModel)(Object)this,pose,buffers);
        if(!rf2$restore)return;
        var model=(BedrockGunModel)(Object)this;
        var cell=model.getNode("magazine");
        cell.offsetX=rf2$oldX;cell.offsetZ=rf2$oldZ;cell.offsetY=rf2$oldY;
        RailDock.restore(rf2$dockSnapshot);rf2$dockSnapshot=null;
        rf2$restore=false;
    }
}

// Apply before TaCZ draws the model *and* captures its third-person particle
// transform. GunItemRendererWrapper brackets both calls with push/pop.
@Mixin(value=GunItemTransforms.class,remap=false)
abstract class RailHandTransform {
    @Inject(method="apply",at=@At("TAIL"))
    private static void rf2$lineUp(ItemDisplayContext ctx,TransformScale scale,BedrockGunModel model,
                                   PoseStack pose,CallbackInfo ci) {
        if(ctx!=ItemDisplayContext.THIRD_PERSON_RIGHT_HAND && ctx!=ItemDisplayContext.THIRD_PERSON_LEFT_HAND)return;
        if(model==null || model.getNode("rf2_flux_center")==null)return;
        var holder=ThirdPersonMuzzleParticleManager.currentEntity;
        if(holder==null)holder=Minecraft.m_91087_().f_91074_;
        if(holder==null)return;
        var stack=holder.m_21205_();
        if(!(stack.m_41720_() instanceof IGun gun) || !RailShot.GUN.equals(gun.getGunId(stack)))return;
        var reload=IGunOperator.fromLivingEntity(holder).getSynReloadState();
        if(reload==null || !reload.getStateType().isReloading())RailBeam.align(pose,model,holder);
    }
}
