package rf2.reticles.mixin;

import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.client.particle.ThirdPersonMuzzleParticleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rf2.reticles.DualClient;
import rf2.reticles.PrecisionAction;

/** TaCZ plays the JSON track in first person. Mirror its cycle on a held world model. */
@Mixin(value=BedrockGunModel.class,remap=false)
abstract class NanoSlide {
    @Unique private static final String RF2_NANO_RENDER="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/client/renderer/RenderType;IIFFFFLnet/minecraft/client/renderer/MultiBufferSource;)V";
    @Unique private BedrockPart rf2$tab;
    @Unique private float rf2$restZ;

    @Inject(method=RF2_NANO_RENDER,at=@At("HEAD"))
    private void rf2$startSlide(com.mojang.blaze3d.vertex.PoseStack pose,ItemStack stack,ItemDisplayContext ctx,
            net.minecraft.client.renderer.RenderType type,int light,int overlay,float r,float g,float b,float a,
            net.minecraft.client.renderer.MultiBufferSource buffers,CallbackInfo ci) {
        if (ctx!=ItemDisplayContext.THIRD_PERSON_RIGHT_HAND && ctx!=ItemDisplayContext.THIRD_PERSON_LEFT_HAND) return;
        var model=(BedrockGunModel)(Object)this;
        var tab=model.getNode("nano_slider");
        boolean machine=tab==null;
        if (machine) tab=model.getNode("mp_slider");
        boolean quill=tab==null;
        if (quill) tab=model.getNode(PrecisionAction.CARRIER);
        if (tab==null) return;
        var holder=ThirdPersonMuzzleParticleManager.currentEntity;
        var local=Minecraft.m_91087_().f_91074_;
        if (holder==null && local!=null && stack==local.m_21205_()) holder=local;
        if (holder==null) return;
        long cooldown=IGunOperator.fromLivingEntity(holder).getSynShootCoolDown();
        int duration=machine ? 150 : 100;
        if (cooldown<=0 || (!quill && cooldown>duration)) return;
        float travel=quill ? PrecisionAction.travel(holder,stack,cooldown)
                : machine ? DualClient.machineTravel(duration-cooldown) : DualClient.slideTravel(duration-cooldown);
        if (travel==0) return;
        rf2$tab=tab;
        rf2$restZ=tab.offsetZ;
        tab.offsetZ+=travel;
    }

    @Inject(method=RF2_NANO_RENDER,at=@At("RETURN"))
    private void rf2$endSlide(CallbackInfo ci) {
        if (rf2$tab!=null) {
            rf2$tab.offsetZ=rf2$restZ;
            rf2$tab=null;
        }
    }
}
