package rf2.reticles.mixin;

import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.client.input.ShootKey;
import com.tacz.guns.client.gui.overlay.GunHudOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import rf2.reticles.FieldClient;

/** TaCZ uses a second fire-mode value for the second fuse. Each trigger
 * press still launches exactly one grenade. Keep the actual stack intact. */
@Mixin(value=ShootKey.class,remap=false)
abstract class LauncherMode {
    @ModifyVariable(method="autoShoot",at=@At("STORE"),ordinal=0)
    private static FireMode rf2$trigger(FireMode mode) {
        return FieldClient.trigger(mode);
    }
}

@Mixin(value=GunHudOverlay.class,remap=false)
abstract class LauncherSymbol {
    @ModifyVariable(method="render",at=@At("STORE"),ordinal=0,require=0)
    private FireMode rf2$oneRound(FireMode mode) {
        return FieldClient.trigger(mode);
    }
}
