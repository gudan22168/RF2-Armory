package rf2.reticles;

import com.tacz.guns.util.block.BlockRayTrace;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A bounded, read-only centre-line forecast. No projectile, hit event, entity query or RNG. */
public final class NanoPath {
    public static final double RANGE=96, TAIL=4.4;
    private static final int MAX_STEPS=80,MAX_TAIL_STEPS=16;
    private NanoPath(){}
    public record Trace(List<Vec3> approach,List<Vec3> departure,int tick,double length){
        public Vec3 contact(){return departure.get(0);}
    }
    private static ClipContext segment(Entity view,Vec3 from,Vec3 to){
        return new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,view);
    }
    private static boolean loaded(Level level,Vec3 from,Vec3 to){
        int a=(int)Math.floor(from.f_82479_)>>4,b=(int)Math.floor(from.f_82481_)>>4;
        int c=(int)Math.floor(to.f_82479_)>>4,d=(int)Math.floor(to.f_82481_)>>4;
        // Refuse to request chunks or extrapolate over unknown terrain.
        for(int x=Math.min(a,c);x<=Math.max(a,c);x++)
            for(int z=Math.min(b,d);z<=Math.max(b,d);z++)
                if(level.m_7726_().m_7131_(x,z)==null)return false;
        return true;
    }
    private static boolean visible(Level level,Entity viewer,Vec3 eye,Vec3 target){
        if(!loaded(level,eye,target))return false;
        return level.m_45547_(segment(viewer,eye,target)).m_6662_()==HitResult.Type.MISS;
    }
    public static Trace predict(Entity viewer,Vec3 eye,Vec3 launch,NanoGuide.Flight spec,boolean quick,boolean tail){
        if(spec==null || !spec.valid() || !Double.isFinite(eye.m_82553_()) ||
                !Double.isFinite(launch.m_82553_()) || launch.m_82553_()>128)return null;
        var level=viewer.m_9236_();
        var path=new ArrayList<Vec3>(12);
        var pos=eye;var v=launch;
        for(int t=1;t<=Math.min(MAX_STEPS,spec.life());t++){
            var end=pos.m_82549_(v);
            var delta=end.m_82546_(eye);
            boolean far=delta.m_82553_()>RANGE;
            if(far)end=pos.m_82549_(v.m_82541_().m_82490_(Math.max(0,RANGE-eye.m_82554_(pos))));
            if(!loaded(level,pos,end))return null;
            var hit=BlockRayTrace.rayTraceBlocks(level,segment(viewer,pos,end));
            if(hit!=null && hit.m_6662_()==HitResult.Type.BLOCK){
                var normal=Vec3.m_82528_(hit.m_82434_().m_122436_());
                var point=hit.m_82450_().m_82549_(normal.m_82490_(APBounce.CLEARANCE));
                if(eye.m_82554_(point)<.28 || !visible(level,viewer,eye,point))return null;
                var out=APBounce.bank(v,normal,spec.rebound());
                return departure(viewer,eye,path,point,out,t,tail?spec.duration(quick):0);
            }
            if(far)return null;
            path.add(end);
            boolean wet=level.m_6425_(BlockPos.m_274446_(pos)).m_205070_(FluidTags.f_13131_);
            v=v.m_82490_(1f-(wet?.4f:spec.drag())).m_82520_(0,-(wet?.6f:1f)*spec.gravity(),0);
            pos=end;
        }
        return null;
    }
    private static Trace departure(Entity viewer,Vec3 eye,List<Vec3> path,Vec3 p,Vec3 v,int tick,int duration){
        var level=viewer.m_9236_();
        var points=new ArrayList<Vec3>(6);
        points.add(p);
        double length=0;
        for(int i=0;i<Math.min(MAX_TAIL_STEPS,duration) && length<TAIL-.001;i++){
            double size=v.m_82553_();
            if(size<.004)break;
            var end=p.m_82549_(v.m_82490_(Math.min(1,(TAIL-length)/size)));
            if(!loaded(level,p,end))break;
            var hit=level.m_45547_(segment(viewer,p,end));
            boolean second=hit.m_6662_()==HitResult.Type.BLOCK;
            if(second){
                double distance=hit.m_82450_().m_82554_(p);
                if(distance<=.02)break;
                end=p.m_82549_(v.m_82490_((distance-.012)/size));
            }
            if(!visible(level,viewer,eye,end))break;
            length+=p.m_82554_(end);
            points.add(end);
            if(second)break;
            p=end;
            v=APBounce.airStep(v);
        }
        return new Trace(List.copyOf(path),List.copyOf(points),tick,length);
    }
}
