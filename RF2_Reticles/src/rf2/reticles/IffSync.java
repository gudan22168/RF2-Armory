package rf2.reticles;

import com.tacz.guns.api.item.IGun;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;

/** Only send IDs the server is already tracking for that viewer. No locations, squads or extra entities. */
@Mod.EventBusSubscriber(modid=FieldKit.MOD)
public final class IffSync {
    private static final int MAX=4096;
    private static final int[] EMPTY=new int[0];
    record Contacts(int[] hostiles){}
    private static final class View {
        final Map<Integer,LivingEntity> actors=new HashMap<>();
        int[] sent=EMPTY;
        boolean changed,active;
    }
    private static final Map<ServerPlayer,View> VIEWS=new IdentityHashMap<>();
    private IffSync(){}
    static void register(){
        DualPistols.NET.registerMessage(6,Contacts.class,(m,b)->b.m_130089_(m.hostiles),
            b->new Contacts(b.m_130116_(MAX)),(m,c)->{
                var context=c.get();
                context.enqueueWork(()->IffClient.receive(m.hostiles));
                context.setPacketHandled(true);
            },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    @SubscribeEvent public static void track(PlayerEvent.StartTracking event){
        if(!(event.getEntity() instanceof ServerPlayer viewer) || !(event.getTarget() instanceof LivingEntity e)
                || !Arena.actor(e))return;
        View view=VIEWS.computeIfAbsent(viewer,key->new View());
        view.actors.put(e.m_19879_(),e);view.changed=true;
    }
    @SubscribeEvent public static void untrack(PlayerEvent.StopTracking event){
        View view=VIEWS.get(event.getEntity());
        if(view!=null && view.actors.remove(event.getTarget().m_19879_(),event.getTarget()))view.changed=true;
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event){
        if(event.phase!=TickEvent.Phase.END || !(event.player instanceof ServerPlayer viewer))return;
        View view=VIEWS.get(viewer);
        if(view==null)return;
        // No roster scans while building, crafting, or using other packs. Refresh immediately
        // on drawing an RF2 gun, and stagger periodic updates across the server tick cycle.
        var stack=viewer.m_21205_();
        boolean active=stack.m_41720_() instanceof IGun gun && Combat.rf2(gun.getGunId(stack));
        if(!active && !view.active && !view.changed)return;
        if(active && view.active && !view.changed && ((viewer.f_19797_+viewer.m_19879_())&3)!=0)return;
        view.active=active;
        view.actors.values().removeIf(e->e.m_213877_() || e.m_9236_()!=viewer.m_9236_());
        int[] next=active?view.actors.values().stream().filter(e->Combat.hostile(viewer,e))
                .mapToInt(LivingEntity::m_19879_).limit(MAX).sorted().toArray():EMPTY;
        if(view.actors.isEmpty())VIEWS.remove(viewer);
        if(!Arrays.equals(view.sent,next)){
            DualPistols.NET.send(PacketDistributor.PLAYER.with(()->viewer),new Contacts(next));
            view.sent=next;
        }
        view.changed=false;
    }
    @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent e){VIEWS.remove(e.getEntity());}
    @SubscribeEvent public static void respawn(PlayerEvent.Clone e){VIEWS.remove(e.getOriginal());}
    @SubscribeEvent public static void stop(ServerStoppedEvent e){VIEWS.clear();}
}
