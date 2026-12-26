package rf2.reticles.mixin;

import com.tacz.guns.client.input.*;
import net.minecraftforge.event.TickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.*;
import rf2.reticles.DualClient;

@Mixin(value=ShootKey.class,remap=false)
abstract class PairedShoot {
    @Inject(method="autoShoot",at=@At("HEAD"),cancellable=true)
    private static void rf2$shoot(TickEvent.ClientTickEvent event,CallbackInfo ci) {
        if (DualClient.active()) ci.cancel();
    }
}
@Mixin(value=AimKey.class,remap=false)
abstract class PairedAim {
    @Inject(method="onAimInput",at=@At("HEAD"),cancellable=true)
    private static void rf2$aim(boolean down,CallbackInfoReturnable<Boolean> ci) {
        if (DualClient.active()) ci.setReturnValue(false);
    }
}
@Mixin(value=ReloadKey.class,remap=false)
abstract class PairedReload {
    @Inject(method="onReloadPress",at=@At("HEAD"),cancellable=true)
    private static void rf2$reload(CallbackInfoReturnable<Boolean> ci) {
        if (DualClient.active()) ci.setReturnValue(true);
    }
    @Inject(method="autoReload",at=@At("HEAD"),cancellable=true)
    private static void rf2$auto(TickEvent.PlayerTickEvent event,CallbackInfo ci) {
        if (DualClient.active()) ci.cancel();
    }
}
@Mixin(value=InspectKey.class,remap=false)
abstract class PairedInspect {
    @Inject(method="onInspectPress",at=@At("HEAD"),cancellable=true)
    private static void rf2$inspect(CallbackInfoReturnable<Boolean> ci) {
        if (DualClient.active()) ci.setReturnValue(true);
    }
    // TaCZ owns input validation, key remapping and controller bindings.
    @Inject(method="onInspectPress",at=@At("RETURN"))
    private static void rf2$held(CallbackInfoReturnable<Boolean> ci) {
        if (Boolean.TRUE.equals(ci.getReturnValue())) rf2.reticles.FieldClient.inspectHeld();
    }
}
