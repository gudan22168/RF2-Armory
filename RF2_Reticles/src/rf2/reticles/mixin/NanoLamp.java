package rf2.reticles.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rf2.reticles.NanoLight;
import rf2.reticles.PrecisionAction;

@Mixin(value=BedrockPart.class,remap=false)
abstract class NanoLamp {
    @Inject(method="compile",at=@At("HEAD"),cancellable=true)
    private void rf2$illuminate(PoseStack.Pose pose,VertexConsumer buffer,
                               int light,int overlay,float r,float g,float b,float a,CallbackInfo ci) {
        var part=(BedrockPart)(Object)this;
        if (NanoLight.illuminate(part,pose,buffer,overlay,r,g,b,a)
                || PrecisionAction.illuminate(part,pose,buffer,overlay,r,g,b,a)) ci.cancel();
    }
}
