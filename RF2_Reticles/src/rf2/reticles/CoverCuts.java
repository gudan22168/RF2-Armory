package rf2.reticles;

import com.tacz.guns.entity.EntityKineticBullet;
import java.util.Arrays;
import java.util.BitSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The rail and TaCZ explosives bypass the port's ordinary kinetic impact.
 * Record only geometry here. No new projectiles, explosions, damage or drops. */
public final class CoverCuts {
    private CoverCuts(){}
    private record Surface(BlockPos pos,BlockState state,LevelChunk chunk,VoxelShape shape,BlockHitResult hit){}
    private static LevelChunk loaded(ServerLevel level,BlockPos pos){
        return level.m_7726_().m_7131_(pos.m_123341_()>>4,pos.m_123343_()>>4);
    }
    private static boolean allowed(ServerLevel level,Surface s,Entity owner){
        var state=s.state();
        if(state.m_155947_() || state.m_60799_()!=RenderShape.MODEL || !level.m_6857_().m_61937_(s.pos()))return false;
        float hardness=state.m_60800_(level,s.pos());
        return hardness>=0 && hardness<20 && TerrainPolicy.mayModify(level,owner,s.pos());
    }

    /** Traverse only loaded chunks. Stop the cosmetic trace at any protected
     * surface, without shortening, delaying or redirecting the actual rail shot. */
    public static void rail(ServerLevel level,EntityKineticBullet bullet,Vec3 start,Vec3 end){
        int limit=CombatConfig.RAIL_CUTS.get();
        if(limit<=0 || !PortScars.available())return;
        Vec3 direction=end.m_82546_(start).m_82541_();
        if(!(direction.m_82556_()>.5))return;
        int[] remaining={limit};
        BlockGetter.m_151361_(start,end,level,(world,pos)->{
            LevelChunk chunk=loaded(world,pos);
            if(chunk==null)return Boolean.TRUE;
            var state=chunk.m_8055_(pos);
            if(state.m_60795_())return null;
            VoxelShape shape=state.m_60812_(world,pos);
            if(shape.m_83281_())return null;
            BlockHitResult hit=shape.m_83220_(start,end,pos);
            if(hit==null)return null;
            var wall=new Surface(pos.m_7949_(),state,chunk,shape,hit);
            if(!allowed(world,wall,bullet.m_19749_()))return Boolean.TRUE;
            Vec3 contact=hit.m_82450_();
            Vec3 from=contact.m_82546_(Vec3.m_82528_(pos));
            PortScars.apply(world,chunk,wall.pos(),shape,direction.m_82490_(.41),
                    (solid,next,max)->PortScars.bore(solid,next,from,direction,Math.min(2,contact.m_82554_(end)),bullet.m_19879_()));
            return --remaining[0]<=0?Boolean.TRUE:null;
        },world->Boolean.FALSE);
    }

    // Nominal mouth radius and axial depth against concrete. An explosion
    // near a wall spends less work on the surface than a direct contact.
    private record Crater(double radius,double depth){}
    private static Crater profile(Entity projectile){
        if(projectile instanceof Satchel)return new Crater(.565,1.62);
        if(!(projectile instanceof EntityKineticBullet b) || !Combat.round(b))return null;
        return switch(b.getGunId().m_135815_()){
            case "wasp" -> new Crater(.54,1.40);
            case "nano_gl" -> new Crater(.42,1.21);
            case "nicw_gl" -> new Crater(.355,.92);
            case "mkap97" -> new Crater(.235,.64);
            default -> null;
        };
    }
    private static Surface first(ServerLevel level,Vec3 a,Vec3 b){
        // Empty result for an unloaded section. Never ask a blast to load terrain.
        return BlockGetter.m_151361_(a,b,level,(world,pos)->{
            var chunk=loaded(world,pos);
            if(chunk==null)return MISSING;
            var state=chunk.m_8055_(pos);
            if(state.m_60795_())return null;
            var shape=state.m_60812_(world,pos);
            var hit=shape.m_83220_(a,b,pos);
            return hit==null?null:new Surface(pos.m_7949_(),state,chunk,shape,hit);
        },world->MISSING);
    }
    private static final Surface MISSING=new Surface(null,null,null,null,null);
    public static void blast(Entity owner,Entity source,Vec3 at,float radius){
        if(owner==null || !(source.m_9236_() instanceof ServerLevel level) || !(radius>0))return;
        Crater c=profile(source);
        if(c==null)return;
        double scale=CombatConfig.BREACH.get();
        if(scale<=0 || !PortScars.available())return;
        double reach=Math.min(.82,radius*.30);
        Surface main=MISSING;
        double distance=reach;
        // TaCZ hits lie exactly on the face. Starting slightly outside avoids
        // reporting a parallel ray inside that wall as the nearest surface.
        for(Direction face:Direction.values()){
            Vec3 normal=Vec3.m_82528_(face.m_122436_());
            Surface s=first(level,at.m_82549_(normal.m_82490_(.015)),at.m_82549_(normal.m_82490_(-reach)));
            if(s==MISSING || s.hit().m_82436_() || s.hit().m_82434_()!=face)continue;
            double d=at.m_82554_(s.hit().m_82450_());
            if(d<distance){main=s;distance=d;}
        }
        if(main==MISSING || !allowed(level,main,owner))return;
        Direction face=main.hit().m_82434_();
        Vec3 normal=Vec3.m_82528_(face.m_122436_());
        Vec3 center=main.hit().m_82450_();
        double use=scale*Math.min(1,Math.max(0,(reach-distance)/Math.max(.01,reach-.115)));
        int axis=face.m_122429_()!=0?0:face.m_122430_()!=0?1:2;
        int sign=-(face.m_122429_()+face.m_122430_()+face.m_122431_());
        int u=(axis+1)%3,v=(axis+2)%3;
        int[] offset=new int[3];
        // A hit on a seam can take chips out of both sides. Visit only the
        // exposed plane, checked one block at a time, never the next layer.
        for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){
            offset[u]=i;offset[v]=j;
            var pos=main.pos().m_7918_(offset[0],offset[1],offset[2]);
            Vec3 rel=center.m_82546_(Vec3.m_82528_(pos));
            double[] point={rel.f_82479_,rel.f_82480_,rel.f_82481_};
            double dx=outside(point[u]),dy=outside(point[v]);
            double r=c.radius()*Math.sqrt(use);
            if(dx*dx+dy*dy>r*r)continue;
            Surface s=main;
            if(i!=0 || j!=0){
                Vec3 outward=center.m_82549_(normal.m_82490_(.032));
                double[] sample={point[0],point[1],point[2]};
                sample[u]=Math.min(.96,Math.max(.04,point[u]));
                sample[v]=Math.min(.96,Math.max(.04,point[v]));
                sample[axis]+=sign*.012;
                Vec3 to=Vec3.m_82528_(pos).m_82520_(sample[0],sample[1],sample[2]);
                s=first(level,outward,to);
                if(s==MISSING || !pos.equals(s.pos()) || s.hit().m_82434_()!=face || !allowed(level,s,owner))continue;
            }
            float hard=s.state().m_60800_(level,pos);
            double factor=TerrainPolicy.timber(s.state())?1.35:Math.min(1.45,30/(12+10*hard));
            double width=16*r*Math.min(1.05,Math.sqrt(factor)),depth=16*use*c.depth()*factor;
            if(width<.5 || depth<1)continue;
            PortScars.apply(level,s.chunk(),pos,s.shape(),normal.m_82490_(-.48),
                (solid,next,max)->scoop(solid,next,max,point,axis,sign,width,depth));
        }
    }
    private static double outside(double value){return Math.max(0,Math.max(-value,value-1));}

    // Work outwards from the center, so a crater near the protection limit
    // leaves a usable firing channel. Existing holes cost no material.
    private static void scoop(BitSet solid,BitSet next,int cap,double[] p,int axis,int sign,double width,double depth){
        int u=(axis+1)%3,v=(axis+2)%3;
        long[] columns=new long[256];
        int n=0;
        for(int uv=0;uv<256;uv++){
            double a=(uv&15)+.5-16*p[u],b=(uv>>4)+.5-16*p[v];
            double d=(a*a+b*b)/(width*width);
            if(d<1)columns[n++]=((long)(d*1_000_000)<<8)|uv;
        }
        Arrays.sort(columns,0,n);
        int room=cap-next.cardinality();
        int stride=1<<(4*axis);
        for(int k=0;k<n&&room>0;k++){
            int uv=(int)columns[k]&255;
            int base=((uv&15)<<(4*u))|((uv>>4)<<(4*v));
            double work=depth*(1-(columns[k]>>8)/1_000_000.0);
            int budget=(int)Math.floor(work+.5);
            for(int j=sign>0?0:15;j>=0&&j<16&&budget>0&&room>0;j+=sign){
                if(sign*(j+.5-p[axis]*16)<-.01)continue;
                int cell=base+j*stride;
                if(!solid.get(cell)||next.get(cell))continue;
                next.set(cell);budget--;room--;
            }
        }
    }
}
