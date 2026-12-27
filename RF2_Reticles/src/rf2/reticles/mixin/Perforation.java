package rf2.reticles.mixin;

import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Constant;
import net.minecraft.world.phys.Vec3;
import java.util.BitSet;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rf2.reticles.TerrainPolicy;

@Pseudo
@Mixin(targets="dev.perforation.Impacts",remap=false)
abstract class Perforation {
    // Grid only receives an ID. Do not retain a world, bullet or owner here.
    @Unique private static final ThreadLocal<TerrainPolicy.Impact> rf2$shot=new ThreadLocal<>();
    @Inject(method="hit",at=@At("HEAD"),cancellable=true)
    private static void rf2$permission(EntityKineticBullet bullet,ClipContext ray,BlockHitResult hit,BlockState state,
                                      @Coerce Object effects,CallbackInfoReturnable<Boolean> callback){
        if(!TerrainPolicy.mayMark(bullet,hit.m_82425_())){
            rf2$shot.remove();callback.setReturnValue(null);return;
        }
        rf2$shot.set(TerrainPolicy.impact(bullet,state));
    }
    @Inject(method="hit",at=@At("RETURN"))
    private static void rf2$complete(CallbackInfoReturnable<Boolean> callback){
        rf2$shot.remove();
    }

    // Scale powerPerDamage at its source, so both drilling and the port's
    // spent-energy calculation use the same units through multiple blocks.
    @ModifyConstant(method="hit",constant=@Constant(doubleValue=1.28),require=0,allow=1)
    private static double rf2$work(double natural){
        var shot=rf2$shot.get();
        return shot==null?natural:natural*shot.work();
    }
    // Only the pressure required to start a surface chip changes here.
    // Grid still charges full material resistance for every layer it cuts.
    @ModifyArg(method="hit",at=@At(value="INVOKE",target="Ldev/perforation/BlockScar;hit("
            +"Lnet/minecraft/core/Direction;Lnet/minecraft/world/phys/Vec3;DDDD)Z"),index=5,require=0)
    private static double rf2$chip(double resistance){
        var shot=rf2$shot.get();
        return shot==null?resistance:resistance*shot.threshold();
    }

    // Once a protected block reaches the break threshold, trace through its existing holes
    // with zero cutting budget. Without this, sustained fire leaves an invisible solid block.
    @Unique private static final String RF2_CARVE="Ldev/perforation/Grid;carve("
            +"Ljava/util/BitSet;Ljava/util/BitSet;Lnet/minecraft/world/phys/Vec3;"
            +"Lnet/minecraft/world/phys/Vec3;DDIDZ)Ldev/perforation/Grid$Path;";
    @Unique private static boolean rf2$atLimit(BitSet solid,BitSet holes,int seed){
        var shot=rf2$shot.get();
        if(shot==null || !shot.preserve() || shot.bullet()!=seed || holes.cardinality()*3<solid.cardinality()*2)return false;
        BitSet lost=(BitSet)holes.clone();
        lost.and(solid);
        return lost.cardinality()*3>=solid.cardinality()*2;
    }
    @ModifyArg(method="hit",at=@At(value="INVOKE",target=RF2_CARVE),index=5)
    private static double rf2$width(double radius){
        var shot=rf2$shot.get();
        return shot==null || shot.width()==0 ? radius : Math.min(2.55,radius+shot.width());
    }
    @ModifyArg(method="hit",at=@At(value="INVOKE",target=RF2_CARVE),index=7)
    private static double rf2$budget(BitSet solid,BitSet holes,Vec3 start,Vec3 dir,double length,double radius,
                                     int seed,double budget,boolean opening){
        return rf2$atLimit(solid,holes,seed)?0:budget;
    }
    @ModifyArg(method="hit",at=@At(value="INVOKE",target=RF2_CARVE),index=8)
    private static boolean rf2$opening(BitSet solid,BitSet holes,Vec3 start,Vec3 dir,double length,double radius,
                                       int seed,double budget,boolean opening){
        return opening && !rf2$atLimit(solid,holes,seed);
    }

    @Redirect(method="hit",at=@At(value="INVOKE",
            target="Lnet/minecraft/server/level/ServerLevel;m_46953_(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;)Z"))
    private static boolean rf2$limit(ServerLevel level,BlockPos pos,boolean drop,Entity owner,
                                    EntityKineticBullet bullet,ClipContext ray,BlockHitResult hit,
                                    BlockState state,@Coerce Object effects){
        return TerrainPolicy.destroy(level,pos,drop,owner,bullet);
    }
}
