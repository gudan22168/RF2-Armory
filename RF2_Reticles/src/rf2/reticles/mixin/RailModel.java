package rf2.reticles.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.particle.ThirdPersonMuzzleParticleManager;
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
import rf2.reticles.RailDock;
import rf2.reticles.RailFlux;
import rf2.reticles.RailShot;

@Mixin(value=BedrockGunModel.class,remap=false)
abstract class RailModel {
    @Unique private static final String RF2_RENDER="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/client/renderer/RenderType;IIFFFFLnet/minecraft/client/renderer/MultiBufferSource;)V";
    @Unique private boolean rf2$restore;
    @Unique private RailDock rf2$dockSnapshot;
    @Unique private float rf2$oldX,rf2$oldZ,rf2$oldY,rf2$oldPitch;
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
        var root=model.getRootNode();
        if(cell==null || root==null)return;
        var op=IGunOperator.fromLivingEntity(holder);
        var reload=op.getSynReloadState();
        rf2$oldX=cell.offsetX;rf2$oldZ=cell.offsetZ;rf2$oldY=cell.offsetY;rf2$oldPitch=root.xRot;rf2$restore=true;
        rf2$dockSnapshot=RailDock.apply(model,cell,reload);
        long cooldown=op.getSynShootCoolDown();
        if(cooldown>1640 && cooldown<=2000){
            float ms=2000-cooldown;
            root.xRot-=.165f*Math.max(0,Math.min((ms-34)/66,(360-ms)/260));
        }
    }
    @Inject(method=RF2_RENDER,at=@At("RETURN"))
    private void rf2$restoreThirdPose(PoseStack pose,ItemStack stack,ItemDisplayContext ctx,RenderType type,
            int light,int overlay,float r,float g,float b,float a,MultiBufferSource buffers,CallbackInfo ci) {
        if(stack.m_41720_() instanceof IGun gun && RailShot.GUN.equals(gun.getGunId(stack)))
            RailFlux.render((BedrockGunModel)(Object)this,pose,buffers);
        if(!rf2$restore)return;
        var model=(BedrockGunModel)(Object)this;
        var cell=model.getNode("magazine");
        cell.offsetX=rf2$oldX;cell.offsetZ=rf2$oldZ;cell.offsetY=rf2$oldY;model.getRootNode().xRot=rf2$oldPitch;
        RailDock.restore(rf2$dockSnapshot);rf2$dockSnapshot=null;
        rf2$restore=false;
    }
}

