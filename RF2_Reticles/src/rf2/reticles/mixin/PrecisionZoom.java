package rf2.reticles.mixin;

import com.tacz.guns.client.resource.GunDisplayInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rf2.reticles.PrecisionScope;

/** Feed the same zoom into TaCZ's FOV dynamics and mouse sensitivity calculation. */
@Mixin(value=GunDisplayInstance.class,remap=false)
abstract class PrecisionZoom {
    @Inject(method="getIronZoom()F",at=@At("HEAD"),cancellable=true)
    private void rf2$quillZoom(CallbackInfoReturnable<Float> ci) {
        if (PrecisionScope.ID.equals(((GunDisplayInstance)(Object)this).getDisplayId()))
            ci.setReturnValue(PrecisionScope.zoom());
    }
}
