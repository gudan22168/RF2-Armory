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
import rf2.reticles.DrumGrip;
import rf2.reticles.NanoFuse;
import org.joml.Vector3f;
import com.elfmcys.yesstevemodel.oOooOoooOoo0OOOOOoOooOO0;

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
        if (!(data.O000o000O0oOo00OO00oO0oo() instanceof Player p)) return;
        var model=data.ooOoOOOOO0000Oo0o0000ooo();
        if (model==null) return;
        if (NanoFuse.launcher(p.m_21205_())){
            if (!DrumGrip.active(p))return;
            var path=model.O0oooo00OOOoO000OoOOO0oo();
            if(path==null || path.isEmpty() || !"LeftHandLocator".equals(path.get(path.size()-1).OOoOoOOo0oooOoOOooo0oO0o()))return;
            var main=model.O0OOO000OoO0OOO0ooOOooo0();
            if(main!=null && !main.isEmpty()){
                var goal=new Vector3f();
                float pull;
                pose.m_85836_();
                try{
                    oOooOoooOoo0OOOOOoOooOO0.OooOoOO0oOo0OOO0ooO0oOoo(pose,main);
                    pull=DrumGrip.support(p,pose,goal);
                }finally{pose.m_85849_();}
                if(pull>0 && goal.isFinite())rf2$reach(pose,path,goal,pull);
            }
            pose.m_85836_();
            try{
                oOooOoooOoo0OOOOOoOooOO0.OooOoOO0oOo0OOO0ooO0oOoo(pose,path);
                DrumGrip.locator(p,pose);
            }finally{pose.m_85849_();}
            return;
        }
        if(!DualPistols.paired(p))return;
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

    // While taking or seating the drum, let the support wrist meet the
    // actual latch before continuing to the foregrip. Rotate only existing
    // joints, without stretching the mesh or replacing the authored clip.
    @Unique private void rf2$reach(PoseStack pose,List<OO00oOOOoOoOOoo0O0O0OoOO> path,Vector3f goal,float amount){
        OO00oOOOoOoOOoo0O0O0OoOO upper=null,fore=null;
        for(var b:path){
            switch(b.OOoOoOOo0oooOoOOooo0oO0o()){
                case "LeftArm" -> upper=b;
                case "LeftForeArm" -> fore=b;
            }
        }
        if(upper==null || fore==null)return;
        var hand=new Vector3f();
        rf2$endpoint(pose,path,hand);
        if(!hand.isFinite() || hand.distanceSquared(goal)>2.25f)return;
        goal.lerp(hand,1-amount);
        var arm=upper;var elbow=fore;
        float x=arm.OooOoOO0oOo0OOO0ooO0oOoo(),y=arm.Oooo0o0o0o0o0O00o0oO0o0O(),z=arm.OOO0OOoo0o0O0O00o0O0ooOo();
        float e=elbow.OooOoOO0oOo0OOO0ooO0oOoo();
        rf2$restoreFrames.pop();
        rf2$restoreFrames.push(List.of(()->{
            arm.OooOoOO0oOo0OOO0ooO0oOoo(x);
            arm.Oooo0o0o0o0o0O00o0oO0o0O(y);
            arm.OOO0OOoo0o0O0O00o0O0ooOo(z);
            elbow.OooOoOO0oOo0OOO0ooO0oOoo(e);
        }));
        // Estimate the endpoint tangent in the model's coordinate system.
        // Two bounded sweeps accommodate different proportions and bone rolls.
        var change=new Vector3f();
        for(int sweep=0;sweep<2;sweep++)for(int axis=0;axis<4;axis++){
            if(hand.distanceSquared(goal)<.0008f)return;
            var joint=axis==3?elbow:arm;
            float rest=switch(axis){case 0->x;case 1->y;case 2->z;default->e;};
            float angle=switch(axis){case 1->joint.Oooo0o0o0o0o0O00o0oO0o0O();case 2->joint.OOO0OOoo0o0O0O00o0O0ooOo();default->joint.OooOoOO0oOo0OOO0ooO0oOoo();};
            rf2$turn(joint,axis,angle+.018f);
            rf2$endpoint(pose,path,change);
            change.sub(hand).mul(1/.018f);
            float arc=((goal.x-hand.x)*change.x+(goal.y-hand.y)*change.y+(goal.z-hand.z)*change.z)/(change.lengthSquared()+.005f);
            float limit=axis==3?.78f:.61f;
            float offset=Float.isFinite(arc)?Math.max(-limit,Math.min(limit,angle-rest+arc)):0;
            rf2$turn(joint,axis,rest+offset);
            rf2$endpoint(pose,path,hand);
        }
    }
    @Unique private static void rf2$turn(OO00oOOOoOoOOoo0O0O0OoOO part,int axis,float value){
        switch(axis){
            case 1->part.Oooo0o0o0o0o0O00o0oO0o0O(value);
            case 2->part.OOO0OOoo0o0O0O00o0O0ooOo(value);
            default->part.OooOoOO0oOo0OOO0ooO0oOoo(value);
        }
    }
    @Unique private static void rf2$endpoint(PoseStack pose,List<OO00oOOOoOoOOoo0O0O0OoOO> path,Vector3f point){
        pose.m_85836_();
        try{
            oOooOoooOoo0OOOOOoOooOO0.OooOoOO0oOo0OOO0ooO0oOoo(pose,path);
            pose.m_85850_().m_252922_().getTranslation(point);
        }finally{pose.m_85849_();}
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
    private void rf2$end(CallbackInfo ci) { DrumGrip.clear();rf2$restoreFrames.pop().forEach(Runnable::run); }
}
