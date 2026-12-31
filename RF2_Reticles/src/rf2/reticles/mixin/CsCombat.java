package rf2.reticles.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rf2.reticles.BotTactics;

/** Let the original mod retain its own aim, difficulty, trigger, ammo, scoring and cooldown paths. */
@Pseudo
@Mixin(targets={"com.taczcsbot.entity.BotEntity","com.taczarmory.entity.BotEntity"},remap=false)
abstract class CsCombat {
    @Inject(method="setBotTeam",at=@At("RETURN"),require=0)
    private void rf2$changed(CallbackInfo ci){rf2.reticles.ChargeRound.observe();}
    @Inject(method="shootAt(Lnet/minecraft/world/entity/LivingEntity;)V",at=@At("HEAD"),cancellable=true)
    private void rf2$consider(LivingEntity target,CallbackInfo ci){
        if(BotTactics.hold((LivingEntity)(Object)this,target))ci.cancel();
    }
}
