package rf2.reticles;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Test the silhouette only after the HUD projection and range filters. */
final class RailOcclusion {
    private RailOcclusion() {}

    static boolean hidden(BlockGetter world, Vec3 camera, Vec3 center, LivingEntity mob) {
        if (world==null) return false;
        double x=center.f_82479_,y=center.f_82480_,z=center.f_82481_;
        double dx=x-camera.f_82479_,dz=z-camera.f_82481_;
        double h=mob.m_20206_(),w=mob.m_20191_().m_82362_(),r=Math.hypot(dx,dz);
        if (!(h>0 && w>0)) return false;
        double sx=r>1e-6 ? -dz*w*.39/r:w*.39,sz=r>1e-6 ? dx*w*.39/r:0;
        BlockPos.MutableBlockPos p=new BlockPos.MutableBlockPos();
        // echoPosition is at 52% of the entity height. A visible sample suppresses the whole ring.
        return blocked(world,p,camera,x,y,z) && blocked(world,p,camera,x,y+.41*h,z)
            && blocked(world,p,camera,x,y-.44*h,z) && blocked(world,p,camera,x+sx,y+.1*h,z+sz)
            && blocked(world,p,camera,x-sx,y+.1*h,z-sz)
            && (r>1e-6 || (blocked(world,p,camera,x,y,z+.39*w) && blocked(world,p,camera,x,y,z-.39*w)));
    }

    static boolean blocked(BlockGetter world, BlockPos.MutableBlockPos p, Vec3 a, double ex,double ey,double ez) {
        double x=a.f_82479_, y=a.f_82480_, z=a.f_82481_;
        double dx=ex-x, dy=ey-y, dz=ez-z;
        int i=(int)Math.floor(x),j=(int)Math.floor(y),k=(int)Math.floor(z);
        int sx=dx<0?-1:1,sy=dy<0?-1:1,sz=dz<0?-1:1;
        double ax=dx==0?Double.POSITIVE_INFINITY:Math.abs(1/dx);
        double ay=dy==0?Double.POSITIVE_INFINITY:Math.abs(1/dy);
        double az=dz==0?Double.POSITIVE_INFINITY:Math.abs(1/dz);
        double tx=dx==0?ax:(i+(sx>0?1:0)-x)/dx;
        double ty=dy==0?ay:(j+(sy>0?1:0)-y)/dy;
        double tz=dz==0?az:(k+(sz>0?1:0)-z)/dz;
        for(int step=0; step<256; step++) {
            double t=Math.min(tx,Math.min(ty,tz));
            if(!(t<1-1e-8))return false;
            if(tx<=t+1e-10){i+=sx;tx+=ax;}
            if(ty<=t+1e-10){j+=sy;ty+=ay;}
            if(tz<=t+1e-10){k+=sz;tz+=az;}
            p.m_122178_(i,j,k);
            BlockState state=world.m_8055_(p);
            if(state.m_60804_(world,p) && !(state.m_60734_() instanceof LeavesBlock))return true;
        }
        return false;
    }
}
