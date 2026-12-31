package rf2.reticles.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.api.item.IGun;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rf2.reticles.DualClient;
import rf2.reticles.DrumGrip;
import rf2.reticles.NanoFuse;
import rf2.reticles.GrenadePose;
import rf2.reticles.DualPistols;
import rf2.reticles.RailShot;

@Mixin(value=ItemInHandLayer.class, priority=1200, remap=false)
abstract class PairedHeldItems {
    // TaCZ's two-handed rifle rig draws only the right-hand slot and cancels
    // the left pass. A left-handed railgun otherwise has no rendered muzzle.
    // Change this layer's slot selection only, never the player's inventory.
    @ModifyVariable(method="m_6494_(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
        at=@At("STORE"),ordinal=0,require=0)
    private boolean rf2$railSlot(boolean right,PoseStack pose,MultiBufferSource buffers,int light,LivingEntity actor,
                                float a,float b,float partial,float d,float e,float f) {
        if(right || !(actor instanceof Player))return right;
        var main=actor.m_21205_();
        return NanoFuse.launcher(main) || main.m_41720_() instanceof IGun gun && RailShot.GUN.equals(gun.getGunId(main));
    }

    @Inject(method="m_6494_(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
        at=@At("HEAD"),cancellable=true)
    private void rf2$bothHands(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity,
                              float a,float b,float partial,float d,float e,float f,CallbackInfo ci) {
        DrumGrip.clear();
        if (!(entity instanceof Player p)) return;
        if (NanoFuse.launcher(p.m_21205_()) && ((RenderLayer<?,?>)(Object)this).m_117386_() instanceof PlayerModel<?> player){
            DrumGrip.wrist(p,player,pose);
            return;
        }
        if (GrenadePose.active(p) && ((RenderLayer<?,?>)(Object)this).m_117386_() instanceof PlayerModel<?> model) {
            GrenadePose.draw(p,model,pose,buffers,light,partial);
            ci.cancel();return;
        }
        if (!DualPistols.paired(p)) return;
        if (((RenderLayer<?,?>)(Object)this).m_117386_() instanceof ArmedModel armed) {
            DualClient.worldHands(p,armed,pose,buffers,light);
            ci.cancel();
        }
    }

    @Inject(method="m_6494_(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
        at=@At("RETURN"))
    private void rf2$endGrip(CallbackInfo ci){DrumGrip.clear();}
}

@Mixin(value=PlayerModel.class,priority=900,remap=false)
abstract class PairedArmPose {
    @Inject(method="m_6973_(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("TAIL"))
    private void rf2$pose(LivingEntity entity,float walk,float speed,float age,float yaw,float pitch,CallbackInfo ci) {
        if (!(entity instanceof Player p) || p.m_6069_() || p.m_21255_()) return;
        var model=(PlayerModel<?>)(Object)this;
        if (GrenadePose.active(p)) {
            GrenadePose.animate(p,model);
            return;
        }
        if (NanoFuse.launcher(p.m_21205_())){
            DrumGrip.animate(p,model);
            return;
        }
        if (!DualPistols.paired(p)) return;
        var right=model.f_102811_;
        var left=model.f_102812_;
        right.f_104203_=left.f_104203_=-1.36f+model.f_102808_.f_104203_;
        right.f_104204_=model.f_102808_.f_104204_-.04f;
        left.f_104204_=model.f_102808_.f_104204_+.04f;
        right.f_104205_=left.f_104205_=0;
        model.f_103374_.m_104315_(left);
        model.f_103375_.m_104315_(right);
    }
}
