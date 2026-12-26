package rf2.reticles.mixin;

import com.tacz.guns.item.ModernKineticGunScriptAPI;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import rf2.reticles.DualPistols;
import rf2.reticles.PairedShot;

@Mixin(value=ModernKineticGunScriptAPI.class,remap=false)
public abstract class OffhandShot implements PairedShot {
    @Unique private boolean rf2$offhand;

    @Unique private byte rf2$side;
    public void rf2$hand(boolean offhand, byte side) { rf2$offhand=offhand; rf2$side=side; }

    @org.spongepowered.asm.mixin.injection.ModifyArg(method="lambda$shootOnce$2",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;m_7967_(Lnet/minecraft/world/entity/Entity;)Z"),index=0)
    private net.minecraft.world.entity.Entity rf2$mark(net.minecraft.world.entity.Entity entity) {
        if (rf2$side!=0 && entity instanceof rf2.reticles.PairedTracer tracer) tracer.rf2$side(rf2$side);
        return entity;
    }

    // The delayed TaCZ shot verifies the original stack is still equipped.
    // For an explicitly marked secondary shot, make that check against its own slot.
    @Redirect(method="lambda$shootOnce$2", at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;m_21205_()Lnet/minecraft/world/item/ItemStack;"), require=2)
    private ItemStack rf2$selectedHand(LivingEntity shooter) {
        if (!rf2$offhand) return shooter.m_21205_();
        return shooter instanceof Player p && DualPistols.paired(p) ? p.m_21206_() : ItemStack.f_41583_;
    }
}
