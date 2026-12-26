package rf2.reticles.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Limit the alternate-ID filter to actual equipment lists, not damage lookup, prices of
 * existing stacks or TaCZ's global registry. Implementations include both static and instance methods. */
@Pseudo
@Mixin(targets={
    "com.taczcsbot.entity.BotEntity","com.taczcsbot.server.PlayerLoadout",
    "com.taczcsbot.zombie.ZombieLoadout","com.taczcsbot.zombie.ZombiePrices",
    "com.taczarmory.entity.BotEntity","com.taczarmory.server.PlayerLoadout",
    "com.taczarmory.server.BrWeaponPool","com.taczarmory.network.ModeWeaponPoolPacket",
    "com.taczarmory.zombie.ClassicDemolitionShopConfig","com.taczarmory.zombie.ZombieLoadout",
    "com.taczarmory.zombie.ZombiePrices","com.taczarmory.zombie.ZombieRandomLoadout"
},remap=false)
abstract class CsCatalog {}
