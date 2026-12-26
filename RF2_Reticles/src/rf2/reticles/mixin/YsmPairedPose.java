package rf2.reticles.mixin;

import com.elfmcys.yesstevemodel.OO00oOOOoOoOOoo0O0O0OoOO;
import com.elfmcys.yesstevemodel.OooOOo000OoooOO00ooo0OOO;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rf2.reticles.DualPistols;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

// YSM computes the skeleton before submitting held items, then draws the body
// from the same transforms. Change both together and restore the animated pose.
@Pseudo
@Mixin(targets="com.elfmcys.yesstevemodel.oo0oOO0ooO0OOOOOOOO0O000",remap=false)
abstract class YsmPairedPose {
    private static final String RENDER="OooOoOO0oOo0OOO0ooO0oOoo(Lcom/elfmcys/yesstevemodel/OooOOo000OoooOO00ooo0OOO;Lnet/minecraft/resources/ResourceLocation;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";
    @Unique private final ArrayDeque<List<Runnable>> rf2$restoreFrames=new ArrayDeque<>();

    @Inject(method=RENDER,at=@At("HEAD"),require=0)
    private void rf2$begin(CallbackInfo ci) { rf2$restoreFrames.push(List.of()); }

    @Inject(method=RENDER,at=@At(value="INVOKE",shift=At.Shift.AFTER,
        target="Lcom/elfmcys/yesstevemodel/oo0oOO0ooO0OOOOOOOO0O000;OooOoOO0oOo0OOO0ooO0oOoo(Lcom/elfmcys/yesstevemodel/oo0OOOo0oO0OOOOO0o0oOO0o;Lcom/elfmcys/yesstevemodel/oo000oOoO0O00o00o000OO0o;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V"),require=0)
    private void rf2$pose(@Coerce Object wrapper,ResourceLocation texture,float yaw,float partial,PoseStack pose,
                          MultiBufferSource buffers,int light,CallbackInfo ci) {
        var data=(OooOOo000OoooOO00ooo0OOO<?>)wrapper;
        if (!(data.O000o000O0oOo00OO00oO0oo() instanceof Player p) || !DualPistols.paired(p)) return;
        var model=data.ooOoOOOOO0000Oo0o0000ooo();
        if (model==null) return;
        var right=model.O0OOO000OoO0OOO0ooOOooo0();
        var left=model.O0oooo00OOOoO000OoOOO0oo();
        List<Runnable> restore=new ArrayList<>(5);
        for (var target:left) {
            String name=target.OOoOoOOo0oooOoOOooo0oO0o();
            if (!name.equals("LeftArm") && !name.equals("LeftForeArm") && !name.equals("LeftHandLocator")) continue;
            String mirror="Right"+name.substring(4);
            for (var source:right) if (mirror.equals(source.OOoOoOOo0oooOoOOooo0oO0o())) {
                if (!name.equals("LeftHandLocator")) {
                    float armYaw=source.Oooo0o0o0o0o0O00o0oO0o0O();
                    float roll=source.OOO0OOoo0o0O0O00o0O0ooOo();
                    // The single pistol curls the wrist toward the support hand.
                    // Keep the animation's pitch while opening the two arm chains.
                    source.Oooo0o0o0o0o0O00o0oO0o0O(armYaw*.12f);
                    source.OOO0OOoo0o0O0O00o0O0ooOo(roll*.12f);
                    restore.add(() -> {
                        source.Oooo0o0o0o0o0O00o0oO0o0O(armYaw);
                        source.OOO0OOoo0o0O0O00o0O0ooOo(roll);
                    });
                }
                restore.add(rf2$mirror(source,target));
                break;
            }
        }
        rf2$restoreFrames.pop();
        rf2$restoreFrames.push(restore);
    }

    @Unique private static Runnable rf2$mirror(OO00oOOOoOoOOoo0O0O0OoOO src,OO00oOOOoOoOOoo0O0O0OoOO dst) {
        float x=dst.OooOoOO0oOo0OOO0ooO0oOoo(), y=dst.Oooo0o0o0o0o0O00o0oO0o0O(), z=dst.OOO0OOoo0o0O0O00o0O0ooOo();
        float dx=dst.oOOo0o0OOoO000OOo0o00oOo(), dy=dst.O0oooo00OOOoO000OoOOO0oo(), dz=dst.OooOO0OO0ooOoOoooO00o0o0();
        dst.OooOoOO0oOo0OOO0ooO0oOoo(src.OooOoOO0oOo0OOO0ooO0oOoo());
        dst.Oooo0o0o0o0o0O00o0oO0o0O(-src.Oooo0o0o0o0o0O00o0oO0o0O());
        dst.OOO0OOoo0o0O0O00o0O0ooOo(-src.OOO0OOoo0o0O0O00o0O0ooOo());
        dst.oOOo0o0OOoO000OOo0o00oOo(-src.oOOo0o0OOoO000OOo0o00oOo());
        dst.O0oooo00OOOoO000OoOOO0oo(src.O0oooo00OOOoO000OoOOO0oo());
        dst.OooOO0OO0ooOoOoooO00o0o0(src.OooOO0OO0ooOoOoooO00o0o0());
        return () -> {
            dst.OooOoOO0oOo0OOO0ooO0oOoo(x); dst.Oooo0o0o0o0o0O00o0oO0o0O(y); dst.OOO0OOoo0o0O0O00o0O0ooOo(z);
            dst.oOOo0o0OOoO000OOo0o00oOo(dx); dst.O0oooo00OOOoO000OoOOO0oo(dy); dst.OooOO0OO0ooOoOoooO00o0o0(dz);
        };
    }

    @Inject(method=RENDER,at=@At("RETURN"),require=0)
    private void rf2$end(CallbackInfo ci) { rf2$restoreFrames.pop().forEach(Runnable::run); }
}
