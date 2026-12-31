package rf2.reticles.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.model.BedrockGunModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rf2.reticles.FieldPose;

@Mixin(value=BedrockGunModel.class,remap=false)
abstract class FieldModel {
    @Unique private static final String RF2_FIELD_RENDER="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/client/renderer/RenderType;IIFFFFLnet/minecraft/client/renderer/MultiBufferSource;)V";
    @Unique private FieldPose rf2$field;
    @Unique private boolean rf2$checked;
    @Inject(method=RF2_FIELD_RENDER,at=@At("HEAD"))
    private void rf2$applyMotion(PoseStack pose,ItemStack stack,ItemDisplayContext ctx,RenderType type,
            int light,int overlay,float r,float g,float b,float a,MultiBufferSource buffers,CallbackInfo ci) {
        if(!rf2$checked) {
            rf2$checked=true;
            rf2$field=FieldPose.create((BedrockGunModel)(Object)this,stack);
        }
        if(rf2$field!=null)rf2$field.apply(stack,ctx,pose);
    }
    @Inject(method=RF2_FIELD_RENDER,at=@At("RETURN"))
    private void rf2$restoreMotion(CallbackInfo ci) {
        if(rf2$field!=null)rf2$field.restore();
    }
}
