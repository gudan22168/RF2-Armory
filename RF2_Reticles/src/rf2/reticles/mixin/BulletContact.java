package rf2.reticles.mixin;

import com.tacz.guns.util.EntityUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Team;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import rf2.reticles.Combat;

/** RF2 keeps teammate hitboxes even with TaCZ IgnoreTeamFriendlyFire enabled.
 * This is the team skip only. The ignore list, owner exclusion and ray math stay native. */
@Mixin(value=EntityUtil.class,remap=false)
abstract class BulletContact {
    @Redirect(method="getHitResult",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/scores/Team;m_83536_(Lnet/minecraft/world/scores/Team;)Z"))
    private static boolean rf2$keepContact(Team own,Team other,Projectile round,Entity target,Vec3 from,Vec3 to){
        return !Combat.round(round) && own.m_83536_(other);
    }
}
