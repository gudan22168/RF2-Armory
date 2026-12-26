package rf2.reticles.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.renderer.item.ExternalGunItemVboRenderer;
import com.tacz.guns.client.renderer.item.StaticGunRenderResult;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rf2.reticles.RailShot;
import rf2.reticles.FieldPose;

@Mixin(value=ExternalGunItemVboRenderer.class,remap=false)
abstract class RailHeldRenderer {
    // A baked item mesh cannot animate the energy cell or refract the current view.
    @Inject(method="tryRender",at=@At("HEAD"),cancellable=true)
    private static void rf2$liveModel(ItemStack stack,ItemDisplayContext display,boolean lod,PoseStack pose,
            MultiBufferSource buffers,int light,int overlay,CallbackInfoReturnable<StaticGunRenderResult> ci) {
        if(!(stack.m_41720_() instanceof IGun gun))return;
        var id=gun.getGunId(stack);
        if(RailShot.GUN.equals(id) || FieldPose.moving(id,stack,display))
            ci.setReturnValue(StaticGunRenderResult.UNSUPPORTED);
    }
}

