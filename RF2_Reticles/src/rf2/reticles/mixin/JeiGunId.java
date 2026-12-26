package rf2.reticles.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rf2.reticles.GunCatalog;

/** TaCZ owns this optional JEI interpreter. Recipe lookup also works while the alternate mode is held. */
@Mixin(targets="com.tacz.guns.compat.jei.GunModSubtype",remap=false)
abstract class JeiGunId {
    @Inject(method="lambda$getGunSubtype$1",at=@At("RETURN"),cancellable=true,require=0)
    private static void rf2$oneId(CallbackInfoReturnable<String> ci) {
        String id=ci.getReturnValue(),base=GunCatalog.canonical(id);
        if (base!=null && !base.equals(id)) ci.setReturnValue(base);
    }
}
