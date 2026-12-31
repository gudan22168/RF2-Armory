package rf2.reticles;

import com.tacz.guns.api.entity.IGunOperator;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** One equipped slot. Client preferences select a type, never an item count or a spawn position. */
@Mod.EventBusSubscriber(modid=FieldKit.MOD)
public final class FieldKit {
    static final String MOD="rf2_reticles";
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,MOD);
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,MOD);
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,MOD);
    private static final DeferredRegister<MobEffect> EFFECTS=DeferredRegister.create(ForgeRegistries.MOB_EFFECTS,MOD);

    public enum Kind {
        FRAG("frag_grenade",56,0xffc3dd76),
        FIRE("fire_grenade",20,0xffffa14e),
        SHOCK("shock_grenade",31,0xff67cbff),
        PACK("satchel",70,0xffef8d84),
        SPIDER("spider_bomb",0,0xff79e3d1),
        DUEL("spider_bomb_pvp",0,0xffff7666),
        CONTACT("satchel_contact",0,0xffc3a1ff);
        public final String id;
        public final int fuse,color;
        Kind(String name,int time,int rgb){id=name;fuse=time;color=rgb;}
        public boolean pack(){return this==PACK || this==CONTACT;}
        public boolean pin(){return this==FRAG || this==FIRE || this==SHOCK;}
        public boolean spider(){return this==SPIDER || this==DUEL;}
        public Item item(){
            return switch(this) {
                case FRAG -> FRAG_ITEM.get(); case FIRE -> FIRE_ITEM.get();
                case SHOCK -> SHOCK_ITEM.get(); case PACK -> CHARGE.get();
                case SPIDER -> HUNTER.get(); case DUEL -> DUELIST.get();
                case CONTACT -> SENSOR.get();
            };
        }
        Component title(){return Component.m_237115_("item.rf2_reticles."+id);}
    }
    static final Kind[] TYPES_IN_ORDER=Kind.values();
    public static final RegistryObject<Item> CHARGE=item(Kind.PACK), FRAG_ITEM=item(Kind.FRAG),
            FIRE_ITEM=item(Kind.FIRE), SHOCK_ITEM=item(Kind.SHOCK),
            HUNTER=item(Kind.SPIDER), DUELIST=item(Kind.DUEL), SENSOR=item(Kind.CONTACT);
    public static final RegistryObject<Item> CORE=component("refit_core"),
            FUSE=component("short_fuse"),GUIDE=component("trajectory_module");
    private static RegistryObject<Item> component(String id){
        return ITEMS.register(id,()->new Item(new Item.Properties().m_41487_(16)){
            @Override public void m_7373_(ItemStack s,Level level,List<Component> lines,TooltipFlag flag){
                lines.add(Component.m_237115_("item.rf2_reticles."+id+".desc"));
            }
        });
    }
    static final int PULL_TICKS=11;
    public static final RegistryObject<EntityType<Satchel>> PROJECTILE=TYPES.register("satchel",()->
        EntityType.Builder.<Satchel>m_20704_(Satchel::new,MobCategory.MISC).m_20699_(.25f,.25f)
            .m_20702_(8).m_20717_(1).m_20712_(MOD+":satchel"));
    public static final RegistryObject<EntityType<Grenade>> GRENADE=TYPES.register("grenade",()->
        EntityType.Builder.<Grenade>m_20704_(Grenade::new,MobCategory.MISC).m_20699_(.21f,.21f)
            .m_20702_(8).m_20717_(1).m_20712_(MOD+":grenade"));
    public static final RegistryObject<EntityType<SpiderBomb>> SPIDER=TYPES.register("spider_bomb",()->
        EntityType.Builder.<SpiderBomb>m_20704_(SpiderBomb::new,MobCategory.MISC).m_20699_(.62f,.54f)
            .m_20702_(8).m_20717_(1).m_20712_(MOD+":spider_bomb"));
    public static final RegistryObject<MobEffect> SHOCK=EFFECTS.register("disoriented",
        ()->new MobEffect(MobEffectCategory.HARMFUL,0x478dee){});
    static final RegistryObject<SoundEvent> CAST=sound("cast"),ATTACH=sound("attach"),SKIP=sound("skip"),
        PIN=sound("pin"),ARC=sound("arc"),SWITCH=sound("select"),SPRING=sound("spring"),SERVO=sound("servo"),
        RAIL_WARNING=sound("rail_warning");
    static final ForgeConfigSpec.ConfigValue<String> EQUIPPED,TRAJECTORY;
    private static final ForgeConfigSpec CLIENT;
    static {
        var builder=new ForgeConfigSpec.Builder();
        EQUIPPED=builder.comment("Hold the RF2 throw key to change this setting. An empty selection never spends a different item.")
                .defineInList("equipped","auto",java.util.stream.Stream.concat(java.util.stream.Stream.of("auto"),
                    java.util.Arrays.stream(TYPES_IN_ORDER).map(k->k.id)).toList());
        TRAJECTORY=builder.comment("Nano GL sight with the trajectory module installed. full, contact or off.")
                .defineInList("trajectory","full",List.of("full","contact","off"));
        CLIENT=builder.build();
    }
    private static RegistryObject<Item> item(Kind k){return ITEMS.register(k.id,()->k.spider()?new SpiderItem(k):new ThrowableItem(k));}
    private static RegistryObject<SoundEvent> sound(String id) {
        return SOUNDS.register(id,()->SoundEvent.m_262824_(new ResourceLocation(MOD,id)));
    }
    public static void play(ServerLevel level,Vec3 p,RegistryObject<SoundEvent> s,float volume,float pitch) {
        level.m_6263_(null,p.f_82479_,p.f_82480_,p.f_82481_,s.get(),SoundSource.PLAYERS,volume,pitch);
    }
    public static void register(FMLJavaModLoadingContext context) {
        context.registerConfig(ModConfig.Type.CLIENT,CLIENT,"rf2-armory-client.toml");
        IEventBus bus=context.getModEventBus();
        ITEMS.register(bus);TYPES.register(bus);SOUNDS.register(bus);EFFECTS.register(bus);
        GunCatalog.register(bus);
        RefitCore.register(bus);
        bus.addListener(SpiderBomb::attributes);
        DualPistols.NET.registerMessage(4,Cast.class,(a,b)->{b.m_130068_(a.kind);b.writeBoolean(a.held);},
                b->new Cast(b.m_130066_(Kind.class),b.readBoolean()),(m,ctx)->{
            var c=ctx.get();
            c.enqueueWork(()->{
                ServerPlayer p=c.getSender();
                if(p==null)return;
                // Never fall back to an inventory stack after switching away from a held item.
                if(m.held){
                    var hand=directHand(p);
                    if(hand!=null)start(p,m.kind,hand,false);
                }else start(p,m.kind,InteractionHand.OFF_HAND,true);
            });
            c.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        DualPistols.NET.registerMessage(5,Gesture.class,(a,b)->{
            b.m_130130_(a.actor);b.m_130068_(a.kind);b.m_130068_(a.hand);b.writeBoolean(a.quick);b.writeBoolean(a.cancel);
        },b->new Gesture(b.m_130242_(),b.m_130066_(Kind.class),b.m_130066_(InteractionHand.class),b.readBoolean(),b.readBoolean()),(m,ctx)->{
            var c=ctx.get();
            c.enqueueWork(()->FieldClient.gesture(m));c.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    public record Cast(Kind kind,boolean held) {}
    public record Gesture(int actor,Kind kind,InteractionHand hand,boolean quick,boolean cancel) {}
    private record Pending(Kind kind,InteractionHand hand,boolean quick,ItemStack held,int slot,ServerLevel level,long release) {}
    // Touched by the server tick and the server's enqueued network work only.
    private static final Map<ServerPlayer,Pending> PULLING=new IdentityHashMap<>();
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void shooting(com.tacz.guns.api.event.common.GunShootEvent e) {
        if(e.getShooter() instanceof ServerPlayer p && PULLING.containsKey(p))e.setCanceled(true);
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void reload(com.tacz.guns.api.event.common.GunReloadEvent e) {
        if(e.getEntity() instanceof ServerPlayer p && PULLING.containsKey(p))e.setCanceled(true);
    }
    public static boolean compatible(Player p) {
        var id=DualPistols.gunId(p.m_21205_());
        return id!=null && "rf2".equals(id.m_135827_()) && !DualPistols.paired(p);
    }
    public static Kind kind(ItemStack stack){return stack.m_41720_() instanceof ThrowableItem it ? it.kind : null;}
    // With a gun the selected slot always wins. With two hand-held throwables
    // mirror vanilla use ordering, which gives the main hand first refusal.
    static InteractionHand directHand(Player p){
        if(kind(p.m_21205_())!=null)return InteractionHand.MAIN_HAND;
        if(kind(p.m_21206_())!=null && DualPistols.gunId(p.m_21205_())==null)return InteractionHand.OFF_HAND;
        return null;
    }
    static ItemStack find(Player p,Kind kind){
        Item item=kind.item();
        if(p.m_21206_().m_150930_(item))return p.m_21206_();
        for(var stack:p.m_150109_().f_35974_)if(stack.m_150930_(item))return stack;
        return ItemStack.f_41583_;
    }
    static boolean busy(Player p){
        return p.m_36335_().m_41519_(CHARGE.get());
    }
    private static boolean allowed(ServerPlayer p,boolean quick) {
        if(!p.m_6084_() || p.m_5833_() || p.m_213877_() || busy(p))return false;
        return !quick || (compatible(p) && !IGunOperator.fromLivingEntity(p).getSynReloadState().getStateType().isReloading());
    }
    private static void notify(ServerPlayer p,Kind k,InteractionHand h,boolean quick,boolean cancel){
        var msg=new Gesture(p.m_19879_(),k,h,quick,cancel);
        var channel=!k.pin()?PacketDistributor.PLAYER.with(()->p):PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p);
        DualPistols.NET.send(channel,msg);
    }
    private static boolean start(ServerPlayer p,Kind k,InteractionHand hand,boolean quick) {
        if(PULLING.containsKey(p) || !allowed(p,quick))return false;
        var stack=quick?find(p,k):p.m_21120_(hand);
        if(stack.m_41619_() || kind(stack)!=k || p.m_36335_().m_41519_(k.item()))return false;
        var level=(ServerLevel)p.m_9236_();
        if(!k.pin()) {
            if(!release(p,stack,k,hand))return false;
            if(quick)notify(p,k,hand,true,false);
        } else {
            ItemStack held=quick?p.m_21205_():stack;
            PULLING.put(p,new Pending(k,hand,quick,held,p.m_150109_().f_35977_,level,level.m_46467_()+PULL_TICKS));
            notify(p,k,hand,quick,false);
        }
        return true;
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p))return;
        var a=PULLING.get(p);
        if(a==null)return;
        var stack=a.quick?find(p,a.kind):p.m_21120_(a.hand);
        boolean ok=p.m_9236_()==a.level && a.slot==p.m_150109_().f_35977_
            && (a.quick?p.m_21205_():stack)==a.held && allowed(p,a.quick) && !stack.m_41619_() && kind(stack)==a.kind;
        long left=a.release-a.level.m_46467_();
        if(ok && left>0) {
            if(left==6)play(a.level,p.m_20182_(),PIN,.64f,1);
            return;
        }
        PULLING.remove(p);
        if(!ok || !release(p,stack,a.kind,a.hand))notify(p,a.kind,a.hand,a.quick,true);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p)PULLING.remove(p);
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone e){PULLING.remove(e.getOriginal());}
    @SubscribeEvent public static void stopped(ServerStoppedEvent e){PULLING.clear();}
    private static boolean release(ServerPlayer p, ItemStack item,Kind kind,InteractionHand hand) {
        if(!(p.m_9236_() instanceof ServerLevel level) || !item.m_150930_(kind.item()) ||
            item.m_41619_() || busy(p) || p.m_36335_().m_41519_(kind.item()))return false;
        if(kind.spider()){
            if(!SpiderBomb.launch(level,p,item))return false;
        } else if(kind.pack()) {
            var charge=new Satchel(PROJECTILE.get(),p,level);
            if(kind==Kind.CONTACT && !charge.configure(level,p))return false;
            charge.m_37251_(p,p.m_146909_(),p.m_146908_(),-2.4f,1.03f,.35f);
            if(!level.m_7967_(charge))return false;
        } else {
            var shot=new Grenade(GRENADE.get(),p,level,kind);
            shot.m_37251_(p,p.m_146909_(),p.m_146908_(),-3.2f,.97f,.28f);
            if(!level.m_7967_(shot))return false;
        }
        if(!p.m_150110_().f_35937_)item.m_41774_(1);
        int delay=ArmoryRules.ticks("throw",kind.pin()?"grenade_ticks":"device_ticks");
        for(Kind k:TYPES_IN_ORDER)p.m_36335_().m_41524_(k.item(),delay);
        play(level,p.m_20182_(),CAST,.89f,kind.pack()?1:1.09f);
        p.m_21011_(hand,true);
        return true;
    }
    private static class ThrowableItem extends Item {
        final Kind kind;
        ThrowableItem(Kind which){super(new Item.Properties().m_41487_(16));kind=which;}
        @Override public InteractionResultHolder<ItemStack> m_7203_(Level level,Player p,InteractionHand hand){
            var stack=p.m_21120_(hand);
            if(p instanceof ServerPlayer server && !start(server,kind,hand,false))return InteractionResultHolder.m_19100_(stack);
            return InteractionResultHolder.m_19092_(stack,false);
        }
        @Override public void m_7373_(ItemStack s,Level level,List<Component> lines,TooltipFlag flag){
            lines.add(Component.m_237115_("item.rf2_reticles."+kind.id+".desc"));
        }
    }
    // Forge calls initializeClient from the Item constructor, before 'kind' is initialized.
    private static final class SpiderItem extends ThrowableItem {
        SpiderItem(Kind k){super(k);}
        public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> out){
            out.accept(SpiderView.extension());
        }
    }
}
