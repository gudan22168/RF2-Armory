package rf2.reticles.mixin;

import com.tacz.guns.block.entity.GunSmithTableBlockEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rf2.reticles.Refit;

/** TaCZ sends only the table ID to its menu. Bind its real origin on the logical server. */
@Mixin(value=GunSmithTableBlockEntity.class,remap=false)
abstract class RefitMenu {
    @Inject(method="m_7208_",at=@At("RETURN"))
    private void rf2$bind(int id,Inventory inventory,Player player,CallbackInfoReturnable<AbstractContainerMenu> result){
        Refit.open(player,(GunSmithTableBlockEntity)(Object)this,result.getReturnValue());
    }
}
