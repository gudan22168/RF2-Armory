package rf2.reticles.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.renderer.other.HumanoidOffhandRender;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rf2.reticles.DualPistols;

@Mixin(value=HumanoidOffhandRender.class,remap=false)
abstract class PairedHolster {
    @Inject(method="renderGun",at=@At("HEAD"),cancellable=true)
    private static void rf2$holster(LivingEntity entity,PoseStack pose,MultiBufferSource buffers,int light,CallbackInfo ci) {
        if(entity instanceof Player p && DualPistols.paired(p)) ci.cancel();
    }
}

// External player models already supply an animated left-hand locator. TaCZ
// skips THIRD_PERSON_LEFT_HAND, so submit that locator through its held-gun path.
@Mixin(value=ItemInHandRenderer.class,remap=false)
abstract class PairedLeftLocator {
    @Inject(method="m_269530_",at=@At("HEAD"),cancellable=true)
    private void rf2$left(LivingEntity entity,ItemStack stack,ItemDisplayContext context,boolean left,
                          PoseStack pose,MultiBufferSource buffers,int light,CallbackInfo ci) {
        if(context!=ItemDisplayContext.THIRD_PERSON_LEFT_HAND || !(entity instanceof Player p)
            || !DualPistols.paired(p) || stack!=p.m_21206_() && stack!=p.m_21205_()) return;
        ((ItemInHandRenderer)(Object)this).m_269530_(entity,stack,ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,false,pose,buffers,light);
        ci.cancel();
    }
}

// Optional bridge for the extra gun-on-body pass in Yes Steve Model 2.5.2.
@Pseudo
@Mixin(targets="com.elfmcys.yesstevemodel.ooOO0O000oOOOO00OO0OO0o0",remap=false)
abstract class YsmPairedHolster {
    @Inject(method="OooOoOO0oOo0OOO0ooO0oOoo(Lnet/minecraft/world/item/ItemStack;Lcom/elfmcys/yesstevemodel/oo0OOOo0oO0OOOOO0o0oOO0o;Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;IF)V",
        at=@At("HEAD"),cancellable=true,require=0)
    private static void rf2$holster(ItemStack off,@Coerce Object model,LivingEntity entity,PoseStack pose,int light,float partial,CallbackInfo ci) {
        if(entity instanceof Player p && DualPistols.paired(p)) ci.cancel();
    }
}
