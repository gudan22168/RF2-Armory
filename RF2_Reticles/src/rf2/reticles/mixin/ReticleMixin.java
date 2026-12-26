package rf2.reticles.mixin;

import com.mojang.blaze3d.platform.Window;
import com.tacz.guns.client.event.RenderCrosshairEvent;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rf2.reticles.ReticleHud;

@Mixin(value = RenderCrosshairEvent.class, remap = false)
public abstract class ReticleMixin {
    @Inject(method = "onRenderOverlay", at = @At("HEAD"))
    private static void rf2$observe(RenderGuiOverlayEvent.Pre event, CallbackInfo callback) {
        ReticleHud.sawTaCZ(event);
    }

    @Inject(method = "renderCrosshair", at = @At(value = "INVOKE",
        target = "Lcom/mojang/blaze3d/platform/Window;m_85445_()I", ordinal = 0), cancellable = true)
    private static void rf2$defer(GuiGraphics graphics, Window window, CallbackInfo callback) {
        if (ReticleHud.queue()) callback.cancel();
    }
}
