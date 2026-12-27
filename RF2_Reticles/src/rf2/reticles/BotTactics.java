package rf2.reticles;

import com.tacz.guns.api.event.common.GunShootEvent;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.entity.EntityKineticBullet;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Tactical decisions for the two CS bot implementations. A weak key is a single life.
 * Never keep a LivingEntity, world or stack in the value, including for long-running servers. */
@Mod.EventBusSubscriber(modid=FieldKit.MOD)
public final class BotTactics {
    private BotTactics(){}
    private static final Map<LivingEntity,State> STATES=new WeakHashMap<>();
    // A group of shooters may acquire a target several ticks apart. Refresh contact
    // while any of them is still aiming. Re-arm after six quiet ticks per player.
    // The value never holds the player. Respawns and disconnects do not pin a world.
    private static final Map<ServerPlayer,Long> WARNED=new WeakHashMap<>();
    private static final int MERGE_TICKS=6;
    private static void railContact(LivingEntity target,long now,boolean acquired){
        if(!(target instanceof ServerPlayer player) || player instanceof net.minecraftforge.common.util.FakePlayer)return;
        Long last=WARNED.get(player);
        if(last!=null && last==now)return;
        WARNED.put(player,now);
        if(!acquired || last!=null && now>last && now-last<MERGE_TICKS)return;
        // ServerPlayer.playNotifySound sends only to this player's connection. No emitter
        // position or global world event: the alert cannot give away an unseen shooter.
        player.m_6330_(FieldKit.RAIL_WARNING.get(),SoundSource.PLAYERS,.52f,1f);
    }
    private static final class State {
        UUID target;
        long seen=-100,visibleSince,nextChoice,nextShot,nextRail,nextThrow,handling,sampleAt;
        double range;
        boolean launcherSafe,railWarned;
        String held="";
        Vec3 position,lag=Vec3.f_82478_;
        void observe(LivingEntity other,String gun,long now,double distance){
            if(!other.m_20148_().equals(target) || !gun.equals(held) || now-seen>2){
                target=other.m_20148_();held=gun;visibleSince=now;nextChoice=now;railWarned=false;
                position=other.m_20182_();sampleAt=now;lag=Vec3.f_82478_;
            }
            range=distance;seen=now;
            if(now-sampleAt>=4){
                var delta=position.m_82546_(other.m_20182_());
                lag=delta.m_82490_(Math.min(.45,.85/Math.max(.001,delta.m_82553_())));
                position=other.m_20182_();sampleAt=now;
            }
        }
        void lose(){seen=-100;launcherSafe=false;}
    }
    private record Scene(boolean group,boolean safe,boolean covered){}
    private static boolean explosive(String id){
        return id.equals("nicw_gl") || id.equals("nano_gl") || id.equals("wasp") || id.equals("mkap97");
    }
    private static boolean clear(LivingEntity actor,Vec3 end){
        return actor.m_9236_().m_45547_(new ClipContext(actor.m_146892_(),end,ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,actor)).m_6662_()==HitResult.Type.MISS;
    }
    private static Scene survey(LivingEntity actor,LivingEntity target,double radius,double distance){
        boolean safe=distance>radius+2,group=false;
        var bounds=target.m_20191_().m_82400_(Math.max(4,radius+1));
        for(var e:actor.m_9236_().m_45976_(LivingEntity.class,bounds)){
            if(e==actor || e==target || !e.m_6084_() || e.m_5833_() || e instanceof SpiderBomb)continue;
            double d=e.m_20280_(target);
            if(d<=(radius+1)*(radius+1) && Combat.relation(actor,e)!=Combat.Relation.OTHER)safe=false;
            else if(d<=16 && Combat.hostile(actor,e))group=true;
            if(group && !safe)break;
        }
        return new Scene(group,safe,!clear(actor,target.m_20182_().m_82520_(0,.32,0)));
    }

    /** True asks the bot to hold this trigger. Its original shootAt still decides whether it actually fires. */
    public static boolean hold(LivingEntity actor,LivingEntity target){
        if(!(actor.m_9236_() instanceof ServerLevel level) || !Arena.bot(actor))return false;
        var stack=actor.m_21205_();
        if(!(stack.m_41720_() instanceof IGun gun))return false;
        ResourceLocation key=gun.getGunId(stack);
        if(!Combat.rf2(key))return false;
        String id=key.m_135815_();
        boolean rail=RailShot.GUN.equals(key);
        if(!rail && !CombatConfig.TACTICS.get())return false;
        State state=STATES.computeIfAbsent(actor,x->new State());
        long now=level.m_46467_();
        if(target==null || !target.m_6084_() || target.m_9236_()!=level || target.m_5833_()
                || Combat.relation(actor,target)!=Combat.Relation.OTHER || !actor.m_142582_(target)){
            state.lose();return true;
        }
        double distance=actor.m_20270_(target);
        // Beyond the actual rail range a bot has no firing solution. A larger search
        // radius must not charge an invisible lock or cause a warning at 81+ blocks.
        if(rail && distance>RailShot.RANGE){state.lose();return true;}
        state.observe(target,id,now,distance);
        if(rail){
            if(now<state.nextRail || BotLoadout.busy(actor)){
                state.visibleSince=now;state.railWarned=false;return true;
            }
            int lock=CombatConfig.RAIL_LOCK.get();
            long tracking=now-state.visibleSince;
            // Alert early enough even with the shortest allowed lock. ShootAt may skip
            // a tick, so use a threshold plus a latch instead of matching only tick 5.
            int cueAt=Math.min(5,Math.max(1,lock-4));
            if(tracking>=cueAt && (state.railWarned || tracking<lock)){
                railContact(target,now,!state.railWarned);
                state.railWarned=true;
            }
            return tracking<lock;
        }
        if(now<state.handling || now<state.nextShot)return true;
        if(BotLoadout.busy(actor))return false;
        if(now>=state.nextChoice || explosive(id)){
            var seat=Arena.seat(actor);
            boolean issued=seat!=null && !seat.frozen() && !seat.session().startsWith("br/");
            double radius=BotLoadout.radius(id.equals("nicw")?"nicw_gl":id);
            var scene=survey(actor,target,Math.max(3.5,radius),distance);
            state.launcherSafe=scene.safe && distance>Math.max(6,radius+2);
            if(now>=state.nextChoice || id.equals("nicw_gl") && !state.launcherSafe){
                state.nextChoice=now+6;
                if(BotLoadout.select(actor,stack,gun,id,distance,scene.group,state.launcherSafe,scene.covered,issued)){
                    state.handling=now+3;
                    return true;
                }
                // No extra equipment in a BR inventory. Only issue a throw in a live shared match.
                if(issued && now>=state.nextThrow && now-state.visibleSince>=20 && !explosive(id)
                    && scene.safe && distance>=7 && distance<=17){
                    var other=Arena.seat(target);
                    if(other!=null && !other.safe() && seat.session().equals(other.session())){
                        state.nextThrow=now+14;
                        if(BotOrdnance.tryThrow(level,actor,target,scene.group,scene.covered)){
                            state.nextThrow=now+125;
                            state.handling=now+15;
                            return true;
                        }
                    }
                }
            }
        }
        return explosive(id) && !state.launcherSafe;
    }
    // Some modes also have separate blind-fire / native-input paths. Never let them bypass
    // the visible lock on a railgun or use an unsafe launcher as an automatic rifle.
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void trigger(GunShootEvent event){
        var actor=event.getShooter();
        if(!(actor.m_9236_() instanceof ServerLevel level) || !Arena.bot(actor))return;
        var stack=event.getGunItemStack();
        if(!(stack.m_41720_() instanceof IGun gun))return;
        var id=gun.getGunId(stack);
        if(!Combat.rf2(id))return;
        State state=STATES.get(actor);
        long now=level.m_46467_();
        boolean rail=RailShot.GUN.equals(id);
        if(!rail && !CombatConfig.TACTICS.get())return;
        if(state!=null && (now<state.handling || now<state.nextShot)){
            event.setCanceled(true);return;
        }
        String weapon=id.m_135815_();
        if(!rail && !explosive(weapon))return;
        // Recheck at the actual TaCZ trigger: the target, side, gun or line of sight may
        // have changed since shootAt. A prior safe launcher decision must not carry over.
        LivingEntity target=actor instanceof Mob mob?mob.m_5448_():null;
        if(state==null || state.seen<now-1 || !weapon.equals(state.held)
                || target==null || !target.m_6084_() || target.m_9236_()!=level
                || !target.m_20148_().equals(state.target) || !actor.m_142582_(target)
                || Combat.relation(actor,target)!=Combat.Relation.OTHER){
            if(state!=null)state.lose();
            event.setCanceled(true);return;
        }
        double distance=actor.m_20270_(target);
        if(rail){
            if(now<state.nextRail || now-state.visibleSince<CombatConfig.RAIL_LOCK.get()
                    || distance>RailShot.RANGE)event.setCanceled(true);
        }else if(!state.launcherSafe || distance<=6
                || !survey(actor,target,Math.max(3.5,BotLoadout.radius(weapon)),distance).safe()){
            event.setCanceled(true);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void launched(EntityJoinLevelEvent event){
        if(!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof EntityKineticBullet bullet)
                || !Combat.round(bullet) || !(bullet.m_19749_() instanceof LivingEntity actor) || !Arena.bot(actor))return;
        long now=level.m_46467_();
        var state=STATES.computeIfAbsent(actor,k->new State());
        if(RailShot.GUN.equals(bullet.getGunId())){
            state.nextRail=now+CombatConfig.RAIL_GAP.get();
            var velocity=bullet.m_20184_();
            var random=bullet.getRandom();
            Vec3 altered=spread(velocity,state.lag,state.range,CombatConfig.RAIL_ERROR.get(),
                    random.m_188583_(),random.m_188583_());
            bullet.m_20256_(altered);
        }else if(explosive(bullet.getGunId().m_135815_())){
            state.nextShot=now+16;
        }
    }
    /** Perturb the real projectile once, before RailRound traces it. Keep its speed and use the
     * same direction for the beam and hit tests. A short stale aim sample rewards lateral movement. */
    static Vec3 spread(Vec3 velocity,Vec3 lag,double range,double degrees,double normalX,double normalY){
        double speed=velocity.m_82553_();
        if(speed<1e-6)return velocity;
        var axis=velocity.m_82541_();
        Vec3 right=axis.m_82537_(new Vec3(0,1,0)).m_82541_();
        if(right.m_82556_()<.5)right=new Vec3(1,0,0);
        var up=right.m_82537_(axis).m_82541_();
        double distance=Math.max(4,Math.min(RailShot.RANGE,range));
        double sigma=Math.tan(Math.toRadians(degrees))*Math.sqrt(distance*distance+80);
        double x=Math.max(-2.4,Math.min(2.4,normalX))*sigma;
        double y=Math.max(-2.4,Math.min(2.4,normalY))*sigma*.73-.38;
        return axis.m_82490_(distance).m_82549_(right.m_82490_(x)).m_82549_(up.m_82490_(y))
                .m_82549_(lag).m_82541_().m_82490_(speed);
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent event){STATES.clear();WARNED.clear();}
}
