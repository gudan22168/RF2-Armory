package rf2.reticles.mixin;

import org.spongepowered.asm.mixin.Mixin;

/** Entry point for the version-specific attachment callback alias. */
@Mixin(value=com.tacz.guns.client.gui.GunRefitScreen.class,priority=1600,remap=false)
abstract class RefitBridge {}
