package rf2.reticles;

import com.tacz.guns.entity.EntityKineticBullet;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.fml.ModList;
import org.slf4j.LoggerFactory;

/** The port shares one voxel mask per block. Evaluate the projectile which actually crosses
 * the destruction threshold, without replacing the mask, fragment data or recovery clock. */
public final class TerrainPolicy {
    private TerrainPolicy(){}
    private static final boolean HAS_CLAIMS=ModList.get().isLoaded("ftbchunks");
    private static final Claims CLAIMS=claims();
    private static boolean warned;

    private record Claims(Method api,Method ready,Method manager,Method prevent,Object edit,
                          Constructor<?> location,Method claim){}
    private static Claims claims(){
        if(!HAS_CLAIMS)return null;
        try{
            String path="dev.ftb.mods.ftbchunks.api.";
            Method api=Class.forName(path+"FTBChunksAPI").getMethod("api");
            Method manager=api.getReturnType().getMethod("getManager");
            Class<?> policy=Class.forName(path+"Protection");
            Class<?> location=Class.forName("dev.ftb.mods.ftblibrary.math.ChunkDimPos");
            return new Claims(api,api.getReturnType().getMethod("isManagerLoaded"),manager,
                    manager.getReturnType().getMethod("shouldPreventInteraction",Entity.class,
                        InteractionHand.class,BlockPos.class,policy,Entity.class),
                    policy.getField("EDIT_BLOCK").get(null),location.getConstructor(Level.class,BlockPos.class),
                    manager.getReturnType().getMethod("getChunk",location));
        }catch(ReflectiveOperationException | LinkageError ex){warn(ex);return null;}
    }
    private static void warn(Throwable error){
        if(!warned)LoggerFactory.getLogger("RF2/Terrain").warn("Cannot check FTB claims. Denying terrain changes.",error);
        warned=true;
    }
    private static boolean claimAllows(ServerLevel level,BlockPos pos,Entity actor){
        if(!HAS_CLAIMS)return true;
        if(CLAIMS==null)return false;
        try{
            Object api=CLAIMS.api.invoke(null);
            if(!(boolean)CLAIMS.ready.invoke(api))return false;
            Object manager=CLAIMS.manager.invoke(api);
            if(actor instanceof Player)return !(boolean)CLAIMS.prevent.invoke(manager,actor,InteractionHand.MAIN_HAND,
                    pos,CLAIMS.edit,null);
            // Bots are not permission-bearing players. Never grant them the owner's privileges.
            return CLAIMS.claim.invoke(manager,CLAIMS.location.newInstance(level,pos))==null;
        }catch(ReflectiveOperationException | RuntimeException | LinkageError ex){warn(ex);return false;}
    }
    /** Keep the port's own damage and distance falloff. Only the conversion of
     * that damage into material work changes. Costs still accumulate along one ray. */
    public record Impact(int bullet,boolean preserve,double work,double threshold,double width){}
    public static Impact impact(EntityKineticBullet b,BlockState state){
        if(!(b.m_9236_() instanceof ServerLevel level))return null;
        boolean keep=preserve(level,b);
        double boost=Combat.round(b)?CombatConfig.IMPACT.get():0;
        if(boost>0){
            String id=b.getGunId().m_135815_();
            // Full RF2 setting. A spread over different panels still costs extra shots.
            return switch(id){
                case "nano_mp","silenced_smg","machine_pistol" -> tune(b,keep,state,boost,2.60,.77,.07);
                case "pistol" -> tune(b,keep,state,boost,2.10,.78,.12);
                case "shotgun","shotgun_fire" -> tune(b,keep,state,boost,3.30,.72,.06);
                case "nicw" -> tune(b,keep,state,boost,3.32,.66,.25);
                case "assault_rifle" -> tune(b,keep,state,boost,3.42,.64,.33);
                case "precision_rifle" -> tune(b,keep,state,boost,3.06,.66,.46);
                case "hmg" -> tune(b,keep,state,boost,5.12,.63,.83);
                case "sniper_rifle" -> tune(b,keep,state,boost,2.12,.78,.65);
                default -> keep?new Impact(b.m_19879_(),true,1,1,0):null;
            };
        }
        return keep?new Impact(b.m_19879_(),true,1,1,0):null;
    }
    static boolean timber(BlockState state){
        return state.m_204336_(BlockTags.f_13090_) || state.m_204336_(BlockTags.f_13106_);
    }
    private static Impact tune(EntityKineticBullet b,boolean keep,BlockState state,double scale,
                               double work,double threshold,double width){
        // Vanilla gives planks more mining hardness than concrete. Account for
        // wood here rather than changing how the port handles hard-surface ricochets.
        if(timber(state))work*=1.54;
        return new Impact(b.m_19879_(),keep,1+(work-1)*scale,1-(1-threshold)*Math.min(1,scale),width*scale);
    }

    public static boolean mayMark(EntityKineticBullet bullet,BlockPos pos){
        if(!(bullet.m_9236_() instanceof ServerLevel level))return true;
        Entity actor=bullet.m_19749_();
        if(!Combat.round(bullet) && !CombatConfig.ALL_PACKS.get() && !Arena.protectedMap(level))return true;
        return mayModify(level,actor,pos);
    }
    static boolean mayModify(ServerLevel level,Entity actor,BlockPos pos){
        if(actor==null || actor.m_9236_()!=level)return false;
        if(actor instanceof Player p){
            if(!p.m_36326_() || !level.m_7966_(p,pos))return false;
        }else if(level.m_7654_().m_129783_()==level){
            int r=level.m_7654_().m_6396_();
            BlockPos spawn=level.m_220360_();
            if(r>0 && Math.max(Math.abs(pos.m_123341_()-spawn.m_123341_()),
                    Math.abs(pos.m_123343_()-spawn.m_123343_()))<=r)return false;
        }
        return claimAllows(level,pos,actor);
    }
    public static boolean preserve(ServerLevel level,EntityKineticBullet bullet){
        return Arena.protectedMap(level) || (Combat.round(bullet) || CombatConfig.ALL_PACKS.get())
                && !CombatConfig.BREAK_BLOCKS.get();
    }
    public static boolean destroy(ServerLevel level,BlockPos pos,boolean drop,Entity actor,EntityKineticBullet bullet){
        if(preserve(level,bullet))return false;
        if(Combat.round(bullet) || CombatConfig.ALL_PACKS.get()){
            if(!mayMark(bullet,pos))return false;
            if(actor instanceof Player p){
                var state=level.m_8055_(pos);
                if(MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level,pos,state,p))
                        || state!=level.m_8055_(pos))return false;
            }else if(actor==null || !ForgeEventFactory.getMobGriefingEvent(level,actor))return false;
        }
        return level.m_46953_(pos,drop,actor);
    }
}
