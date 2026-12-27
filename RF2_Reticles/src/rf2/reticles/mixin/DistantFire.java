package rf2.reticles.mixin;

import com.tacz.guns.client.sound.GunSoundInstance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Apply a second, smooth distance roll-off only to sustained RF2 gunfire.
 * TaCZ computes its own range and volume once when a voice starts. Preserve that
 * decision, including short sound ranges and the player's volume preferences. */
@Mixin(value=GunSoundInstance.class,remap=false)
abstract class DistantFire extends AbstractSoundInstance {
    protected DistantFire(SoundEvent event,SoundSource channel,RandomSource random){
        super(event,channel,random);
    }
    @Inject(method="<init>(Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFLnet/minecraft/world/entity/Entity;ILnet/minecraft/resources/ResourceLocation;ZZZ)V",
            at=@At("RETURN"),require=0)
    private void rf2$softenRemoteFire(SoundEvent sound, SoundSource channel, float volume, float pitch,
                                     Entity owner, int range, ResourceLocation asset,
                                     boolean loop, boolean relative, boolean custom, CallbackInfo ci){
        if(relative || owner==null || asset==null || !"rf2".equals(asset.m_135827_()))return;
        switch(asset.m_135815_()){
            case "hmg/fire","assault_rifle/fire","machine_pistol/fire","nano_mp/fire",
                 "silenced_smg/fire","nicw/fire" -> {}
            default -> {return;}
        }
        var listener=Minecraft.m_91087_().f_91074_;
        if(listener==null || listener==owner)return;
        double d2=listener.m_20280_(owner);
        if(d2<=36)return;
        // A smooth shoulder keeps local gunfire present. A quiet tail leaves the
        // maximum hearing distance to TaCZ without disappearing at a test radius.
        double u=(Math.sqrt(d2)-6)/9.0;
        double square=u*u;
        f_119573_*=(float)(.045+.955/(1+square*square));
    }
}
