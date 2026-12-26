package rf2.reticles.mixin;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import rf2.reticles.GunCatalog;

/** Link both ammo recipes to the base gun after TaCZ has matched the original ammo id. */
@Mixin(targets="com.tacz.guns.compat.jei.entry.GunAmmoQueryEntry",remap=false)
abstract class JeiAmmoPreview {
    @ModifyVariable(method="<init>",at=@At("HEAD"),argsOnly=true,ordinal=0,require=0)
    private static ItemStack rf2$ammoOwner(ItemStack gun) {
        return GunCatalog.preview(gun);
    }
}
