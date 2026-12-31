package rf2.reticles;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import com.tacz.guns.item.ModernKineticGunScriptAPI;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.resource.pojo.data.gun.GunReloadTime;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;

@Mod.EventBusSubscriber(modid="rf2_reticles")
public final class DualPistols {
    static final ResourceLocation PISTOL = new ResourceLocation("rf2","pistol");
    static final ResourceLocation MACHINE = new ResourceLocation("rf2","machine_pistol");
    static final ResourceLocation NANO = new ResourceLocation("rf2","nano_mp");
    enum Action { FIRE, RELOAD, INSPECT, DRY }
    record Move(InteractionHand hand, Action action) {}
    record Motion(InteractionHand hand, Action action, int ticks) {}
    static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(new ResourceLocation("rf2_reticles","paired"),
        () -> "13", "13"::equals, "13"::equals);
    private static final Map<ServerPlayer,EnumMap<InteractionHand,HandState>> ACTIVE = new IdentityHashMap<>();

    private static final class HandState {
        final ItemStack stack;
        final ShooterDataHolder holder = new ShooterDataHolder();
        long available;
        boolean inspecting;
        long feedAt = -1;
        HandState(ItemStack stack) {
            this.stack = stack;
            holder.currentGunItem = () -> stack;
            holder.currentGunId = gunId(stack);
        }
    }

    public static void register() {
        NET.registerMessage(0, Move.class, (m,b) -> { b.m_130068_(m.hand); b.m_130068_(m.action); },
            b -> new Move(b.m_130066_(InteractionHand.class), b.m_130066_(Action.class)), (m,ctx) -> {
                var context=ctx.get();
                context.enqueueWork(() -> act(context.getSender(),m));
                context.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NET.registerMessage(1, Motion.class, (m,b) -> { b.m_130068_(m.hand); b.m_130068_(m.action); b.m_130130_(m.ticks); },
            b -> new Motion(b.m_130066_(InteractionHand.class),b.m_130066_(Action.class),b.m_130242_()), (m,ctx) -> {
                var context=ctx.get();
                context.enqueueWork(() -> DualClient.accept(m));
                context.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static boolean paired(Player player) {
        if (player==null) return false;
        var id=gunId(player.m_21205_());
        return (PISTOL.equals(id) || MACHINE.equals(id) || NANO.equals(id)) && id.equals(gunId(player.m_21206_()));
    }

    static ResourceLocation gunId(ItemStack stack) {
        return stack.m_41720_() instanceof IGun gun ? gun.getGunId(stack) : null;
    }

    private static ModernKineticGunScriptAPI api(ServerPlayer player,HandState hand) {
        var api=new ModernKineticGunScriptAPI();
        api.setItemStack(hand.stack);
        api.setShooter(player);
        hand.holder.cacheProperty=IGunOperator.fromLivingEntity(player).getCacheProperty();
        api.setDataHolder(hand.holder);
        api.setPitchSupplier(player::m_146909_);
        api.setYawSupplier(player::m_146908_);
        return api;
    }

    private static int ticks(GunReloadTime time, boolean empty) {
        return Math.max(1, Math.round(20*(empty ? time.getEmptyTime() : time.getTacticalTime())));
    }

    private static void act(ServerPlayer p, Move move) {
        if (!paired(p) || !p.m_6084_() || p.m_5833_() || move.action==Action.DRY) return;
        if (IGunOperator.fromLivingEntity(p).getSynReloadState().getStateType().isReloading()) return;
        var index=TimelessAPI.getCommonGunIndex(gunId(p.m_21205_()));
        if (index.isEmpty() || IGunOperator.fromLivingEntity(p).getCacheProperty()==null) return;
        var hands=ACTIVE.computeIfAbsent(p,player -> new EnumMap<>(InteractionHand.class));
        ItemStack stack=p.m_21120_(move.hand);
        var state=hands.get(move.hand);
        if (state==null || state.stack!=stack) {
            state=new HandState(stack);
            hands.put(move.hand,state);
        }
        long now=p.m_9236_().m_46467_();
        if (state.feedAt>=0 || (now<state.available && (!state.inspecting || move.action==Action.INSPECT))) return;
        GunData data=index.get().getGunData();
        var api=api(p,state);
        Action action=move.action;
        int duration;
        switch(action) {
            case FIRE -> {
                duration=Math.max(1,(int)Math.ceil(data.getShootInterval(p,((IGun)stack.m_41720_()).getFireMode(stack),stack)/50.0));
                if (api.getAmmoCountInMagazine()<=0 && api.isShootingNeedConsumeAmmo()) action=Action.DRY;
                else {
                    boolean off=move.hand==InteractionHand.OFF_HAND;
                    boolean right=(p.m_5737_()==net.minecraft.world.entity.HumanoidArm.RIGHT)!=off;
                    ((PairedShot)(Object)api).rf2$hand(off,(byte)(right ? 1 : -1));
                    api.shootOnce(api.isShootingNeedConsumeAmmo());
                }
            }
            case RELOAD -> {
                if (api.getNeededAmmoAmount()<=0 || !api.hasAmmoToConsume()) return;
                boolean empty=api.getAmmoCountInMagazine()==0;
                duration=ticks(data.getReloadData().getCooldown(),empty);
                state.feedAt=now+Math.min(duration,ticks(data.getReloadData().getFeed(),empty));
            }
            case INSPECT -> duration=38;
            default -> { return; }
        }
        state.inspecting=action==Action.INSPECT;
        state.available=now+duration;
        NET.send(PacketDistributor.PLAYER.with(() -> p),new Motion(move.hand,action,duration));
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        var hands=ACTIVE.get(p);
        if (hands==null) return;
        if (!paired(p) || !p.m_6084_() || p.m_5833_()) { ACTIVE.remove(p); return; }
        hands.entrySet().removeIf(e -> p.m_21120_(e.getKey())!=e.getValue().stack);
        long now=p.m_9236_().m_46467_();
        for (HandState hand:hands.values()) {
            if (hand.feedAt<0 || now<hand.feedAt) continue;
            hand.feedAt=-1;
            var api=api(p,hand);
            int need=api.getNeededAmmoAmount();
            if (need<=0) continue;
            int loaded=api.isReloadingNeedConsumeAmmo() ? api.consumeAmmoFromPlayer(need) : need;
            api.putAmmoInMagazine(loaded);
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { ACTIVE.remove(event.getEntity()); }
}
