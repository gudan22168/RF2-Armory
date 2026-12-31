package rf2.reticles;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

/** Small, server-only table of active match owners, including those whose charges
 * are in unloaded chunks. Never attach a lease to a survival deployment. */
@Mod.EventBusSubscriber(modid=FieldKit.MOD)
public final class ChargeRound {
    private record Lease(ServerLevel level,UUID player,boolean human,String key,UUID token){
        boolean valid(){
            var owner=human?level.m_7654_().m_6846_().m_11259_(player):level.m_8791_(player);
            if(owner==null || owner.m_9236_()!=level)return false;
            var seat=Arena.participantSeat(owner);
            return seat!=null && key.equals(seat.key()) && !Arena.ended(level,seat);
        }
    }
    private static final Map<UUID,Lease> owners=new HashMap<>();
    private ChargeRound(){}
    static UUID bind(ServerLevel level,LivingEntity owner,Arena.Seat seat){
        UUID id=owner.m_20148_();
        var live=owners.get(id);
        if(live==null || !live.key.equals(seat.key()) || live.level!=level){
            live=new Lease(level,id,owner instanceof ServerPlayer,seat.key(),UUID.randomUUID());
            owners.put(id,live);
        }
        return live.token;
    }
    static boolean current(UUID owner,UUID token,boolean recheck){
        if(token==null)return true;
        var live=owners.get(owner);
        if(live==null || !live.token.equals(token))return false;
        if(!recheck || live.valid())return true;
        owners.remove(owner);return false;
    }
    public static void observe(){
        var server=ServerLifecycleHooks.getCurrentServer();
        if(server!=null && server.m_18695_() && !owners.isEmpty())owners.values().removeIf(lease->!lease.valid());
    }
    @SubscribeEvent public static void update(TickEvent.ServerTickEvent e){
        if(e.phase==TickEvent.Phase.START && !owners.isEmpty())observe();
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p)owners.remove(p.m_20148_());
    }
    @SubscribeEvent public static void clear(ServerStoppedEvent e){owners.clear();}
}
