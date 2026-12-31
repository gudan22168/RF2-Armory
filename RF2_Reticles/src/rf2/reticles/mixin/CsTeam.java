package rf2.reticles.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rf2.reticles.ChargeRound;

/** Observe the actual mutations. A red-blue-red switch inside one server tick
 * must invalidate the first generation even while its chunk is unloaded. */
@Pseudo
@Mixin(targets={"com.taczcsbot.server.BotWorldData","com.taczarmory.server.BotWorldData"},remap=false)
abstract class CsTeam {
    @Inject(method="setPlayerTeam",at=@At("RETURN"),require=0)
    private static void rf2$changed(CallbackInfo ci){ChargeRound.observe();}
}

@Pseudo
@Mixin(targets={"com.taczcsbot.zombie.ZombieRules","com.taczarmory.zombie.ZombieRules"},remap=false)
abstract class CsInfection {
    @Inject(method="infect",at=@At("RETURN"),require=0)
    private void rf2$changed(CallbackInfoReturnable<Boolean> ci){
        if(Boolean.TRUE.equals(ci.getReturnValue()))ChargeRound.observe();
    }
}
