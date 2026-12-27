package rf2.reticles;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.BitSet;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.fml.ModList;
import org.slf4j.LoggerFactory;

/**
 * Optional bridge for the Forge port's chunk masks. Special shots share the port's
 * collision trace, fracture updates, expiry and packets. No parallel saved state.
 */
final class PortScars {
    private static final String PKG="dev.perforation.";
    private static PortScars access=bind();
    private static PortScars bind(){
        if(!ModList.get().isLoaded("visceral_block_holes"))return null;
        try{return new PortScars();}
        catch(ReflectiveOperationException|RuntimeException|LinkageError e){disable(e);return null;}
    }
    static boolean available(){return access!=null;}
    private static void disable(Throwable cause){
        access=null;
        LoggerFactory.getLogger("RF2/Terrain").warn("Optional blast and rail cuts unavailable for this BLOCK-HOLES build.",cause);
    }
    private final Class<?> scar=Class.forName(PKG+"BlockScar"),grid=Class.forName(PKG+"Grid"),
            scars=Class.forName(PKG+"Scars");
    private final Constructor<?> make=scar.getDeclaredConstructor();
    private final Field entries=field(scars,"entries"), holes=field(scar,"holes"), expiry=field(scar,"recoverAt"),
            removed=field(scar,"removedState"),impulse=field(scar,"shotImpulse"),tick=field(scar,"shotTick");
    private final Method get=method(scars,"get",LevelChunk.class),
            solid=method(grid,"solid",VoxelShape.class),
            carve=method(grid,"carve",BitSet.class,BitSet.class,Vec3.class,Vec3.class,
                    double.class,double.class,int.class,double.class,boolean.class),
            detach=method(Class.forName(PKG+"Fracture"),"detach",ServerLevel.class,BlockPos.class,BitSet.class,BitSet.class,scar),
            track=method(Class.forName(PKG+"Recovery"),"track",LevelChunk.class,scar),
            changed=method(Class.forName(PKG+"ScarUpdates"),"changed",ServerLevel.class,long.class);
    private PortScars()throws ReflectiveOperationException{
        make.setAccessible(true);
        if(grid.getField("N").getInt(null)!=16)throw new IllegalStateException("Unsupported voxel size");
    }
    private static Method method(Class<?> type,String name,Class<?>... args)throws ReflectiveOperationException{
        var m=type.getDeclaredMethod(name,args);m.setAccessible(true);return m;
    }
    private static Field field(Class<?> type,String name)throws ReflectiveOperationException{
        var f=type.getDeclaredField(name);f.setAccessible(true);return f;
    }
    @FunctionalInterface
    interface Cut {
        void apply(BitSet solid,BitSet next,int capacity)throws ReflectiveOperationException;
    }
    static void bore(BitSet volume,BitSet next,Vec3 from,Vec3 dir,double len,int seed)throws ReflectiveOperationException{
        access.carve.invoke(null,volume,next,from,dir,len,1.46,seed,2.0,true);
    }
    @SuppressWarnings("unchecked")
    static void apply(ServerLevel level,LevelChunk chunk,BlockPos pos,VoxelShape shape,Vec3 push,Cut cut){
        var api=access;
        if(api==null)return;
        try{
            long key=pos.m_121878_(), now=level.m_46467_();
            var store=(Map<Long,Object>)api.entries.get(api.get.invoke(null,chunk));
            Object mark=store.get(key);
            if(mark!=null && api.removed.get(mark)!=null)return;
            if(mark==null || api.expiry.getLong(mark)>0 && api.expiry.getLong(mark)<=now)mark=api.make.newInstance();
            var original=(BitSet)api.holes.get(mark);
            var volume=(BitSet)api.solid.invoke(null,shape);
            int count=volume.cardinality(),capacity=(2*count+2)/3;
            if(count<2 || original.cardinality()>=capacity)return;
            BitSet next=(BitSet)original.clone();
            cut.apply(volume,next,capacity);
            if(next.equals(original) || next.cardinality()>capacity)return;
            // Register recovery before touching the live mask. A mismatched port can
            // never leave a permanent hole, even if fragment effects fail.
            BitSet before=(BitSet)original.clone();
            api.impulse.set(mark,push);
            api.tick.setLong(mark,now);
            api.track.invoke(null,chunk,mark);
            store.put(key,mark);
            original.or(next);
            chunk.m_8092_(true);
            api.changed.invoke(null,level,key);
            api.detach.invoke(null,level,pos,volume,before,mark);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){disable(e);}
    }
}
