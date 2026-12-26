package rf2.reticles.mixin;

import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rf2.reticles.PairedTracer;

@Mixin(value=EntityKineticBullet.class,remap=false)
public abstract class TracerSide implements PairedTracer {
    @Unique private static final EntityDataAccessor<Byte> rf2$hand = SynchedEntityData.m_135353_(EntityKineticBullet.class, EntityDataSerializers.f_135027_);
    @Unique private SynchedEntityData rf2$data() { return ((EntityKineticBullet)(Object)this).m_20088_(); }
    @Inject(method="m_8097_",at=@At("RETURN"))
    private void rf2$define(CallbackInfo ci) { rf2$data().m_135372_(rf2$hand,(byte)0); }
    public byte rf2$side() { return rf2$data().m_135370_(rf2$hand); }
    public void rf2$side(byte side) { rf2$data().m_135381_(rf2$hand,side); }
}
