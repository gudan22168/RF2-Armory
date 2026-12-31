package rf2.reticles;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;
import org.slf4j.LoggerFactory;

/** Bind the public FTB API once. Never retain a manager or a team across worlds. */
final class Squads {
    private record Api(Method api, Method ready, Method manager, Method lookup, Method id) {}
    private static final Api API=bind();
    private static boolean warned;
    private static Api bind(){
        if(!ModList.get().isLoaded("ftbteams"))return null;
        try{
            String base="dev.ftb.mods.ftbteams.api.";
            Method api=Class.forName(base+"FTBTeamsAPI").getMethod("api");
            Class<?> bridge=api.getReturnType();
            Method manager=bridge.getMethod("getManager");
            var lookup=manager.getReturnType().getMethod("getTeamForPlayerID",UUID.class);
            return new Api(api,bridge.getMethod("isManagerLoaded"),manager,lookup,
                    Class.forName(base+"Team").getMethod("getId"));
        }catch(ReflectiveOperationException | LinkageError ex){warn(ex);return null;}
    }
    private static void warn(Throwable ex){
        if(!warned)LoggerFactory.getLogger("RF2/Teams").warn("FTB Teams API unavailable. Using vanilla alliances.",ex);
        warned=true;
    }
    static UUID id(LivingEntity e){
        return e instanceof Player?byId(e.m_20148_()):null;
    }
    static UUID byId(UUID player){
        if(API==null || player==null || !CombatConfig.FTB.get())return null;
        try{
            Object api=API.api.invoke(null);
            if(api==null || !Boolean.TRUE.equals(API.ready.invoke(api)))return null;
            var team=(Optional<?>)API.lookup.invoke(API.manager.invoke(api),player);
            return team.isEmpty()?null:(UUID)API.id.invoke(team.get());
        }catch(ReflectiveOperationException | RuntimeException | LinkageError ex){warn(ex);return null;}
    }
    private Squads(){}
}
