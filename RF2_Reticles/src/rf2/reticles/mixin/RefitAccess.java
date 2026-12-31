package rf2.reticles.mixin;

import com.tacz.guns.crafting.GunSmithTableRecipe;
import com.tacz.guns.inventory.GunSmithTableMenu;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.crafting.RecipeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rf2.reticles.Refit;
import rf2.reticles.RefitCore;

/** Native menu sync is per viewer. No effect on the slots of non-RF2 tables. */
@Mixin(value=GunSmithTableMenu.class,remap=false)
abstract class RefitAccess extends AbstractContainerMenu implements RefitCore.Access {
    protected RefitAccess(){super(null,0);}
    @Unique private RefitCore.Permit rf2$upgrade;
    @Inject(method="<init>",at=@At("RETURN"))
    private void rf2$init(int id,Inventory inv,ResourceLocation block,CallbackInfo ci){
        if(Refit.armory(block)){
            rf2$upgrade=new RefitCore.Permit();
            m_38895_(rf2$upgrade);
        }
    }
    @Override public RefitCore.Permit rf2$permit(){return rf2$upgrade;}

    // Both canSelectRecipe (incl. JEI transfer) and doCraft use this resolver,
    // including on a default TaCZ workbench with table filtering turned off.
    @Inject(method="getRecipe",at=@At("HEAD"),cancellable=true)
    private void rf2$reserve(ResourceLocation id,RecipeManager recipes,CallbackInfoReturnable<GunSmithTableRecipe> ci){
        if(Refit.privateRecipe(id))ci.setReturnValue(null);
    }
}
