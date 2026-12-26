package rf2.reticles;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.Comparator;
import java.util.UUID;

/** A player-deployed trap. Both liveries use exactly the same physics, stats and rig.
 * Navigation and targeting live on the server. No attack goal runs while airborne. */
public final class SpiderBomb extends PathfinderMob {
    public static final int THROWN=0, WAIT=1, RUN=2, WIND=3, LEAP=4, TRACK=5, SURFACE=6;
    private static final int PVP=8, WIND_TICKS=4, FLIGHT=9;
    // The low three bits identify the phase, bit 3 is the livery. High bits encode
    // the settled pose, so a joining observer sees the correct height immediately.
    static final int DEPTH=5;
    private static final int FOLDED=DEPTH+1;
    private static final EntityDimensions[] SIZE=new EntityDimensions[FOLDED+1];
    static {
        for(int i=0;i<=DEPTH;i++){
            float t=sink(i);
            SIZE[i]=EntityDimensions.m_20395_(.62f-.06f*t,.54f-.385f*t);
        }
        SIZE[FOLDED]=EntityDimensions.m_20395_(.56f,.415f);
    }
    private static float sink(int step){
        if(step==FOLDED)return 0;
        float u=step/(float)DEPTH;
        return u*u*(3-2*u);
    }
    private static final double LEASH=18;
    private static double reachSquared(){
        double reach=ArmoryRules.value("spider_bomb","reach");
        return reach*reach;
    }
    private static final byte BROKEN=67, BURST=68;
    private static final EntityDataAccessor<Byte> STATE=SynchedEntityData.m_135353_(SpiderBomb.class,EntityDataSerializers.f_135027_);
    private UUID owner;
    private String allegiance="";
    private boolean disarmed,botOwned;
    private int abandoned;
    private LivingEntity quarry;
    private int cooldown,scan,route,wind,flight,contactTick,depth;
    private float oldDepth,visibleDepth,oldTuck,tuck;
    private Vec3 start,end,routeAnchor;
    private int stalledTicks,stalledId;
    private long retryAt;
    private double lift;
    // Zero means the normal eye-level attack. A fallback stores a fraction of
    // the victim's height, never a world point for the eventual hit test.
    private double contactHeight;
    private static final double[] EXPOSED={.60,.40,.22};
    private boolean spent,freePlacement;
    private ItemStack stored;
    // Client presentation only. No animation packets, and a resting bomb stays still.
    private float fold,oldFold,rise,oldRise,stride,oldStride;
    public SpiderBomb(EntityType<? extends SpiderBomb> type,Level level){
        super(type,level);
        m_20225_(true);
        m_21530_();
    }
    static void attributes(EntityAttributeCreationEvent event){
        event.put(FieldKit.SPIDER.get(),Mob.m_21552_()
            .m_22268_(Attributes.f_22276_,1).m_22268_(Attributes.f_22277_,LEASH)
            .m_22268_(Attributes.f_22279_,.34).m_22265_());
    }
    @Override protected void m_8097_(){
        super.m_8097_();m_20088_().m_135372_(STATE,(byte)THROWN);
    }
    public int phase(){return m_20088_().m_135370_(STATE)&7;}
    public boolean versus(){return (m_20088_().m_135370_(STATE)&PVP)!=0;}
    private void pose(int mode,int step){
        byte bits=(byte)(mode|(versus()?PVP:0)|(step<<4));
        if(m_20088_().m_135370_(STATE)!=bits)m_20088_().m_135381_(STATE,bits);
    }
    private void phase(int value){pose(value,depth);}
    @Override public EntityDimensions m_6972_(Pose pose){
        return SIZE[depth];
    }
    @Override public void m_7350_(EntityDataAccessor<?> key){
        super.m_7350_(key);
        if(STATE.equals(key)){
            int step=Math.min(FOLDED,(m_20088_().m_135370_(STATE)&0xff)>>>4);
            if(step!=depth){
                depth=step;
                // Only change the box above the feet. Vanilla's generic resize can
                // move the entire entity sideways or up when the box expands.
                Vec3 feet=m_20182_();
                m_6210_();
                if(!feet.equals(m_20182_()))m_6034_(feet.f_82479_,feet.f_82480_,feet.f_82481_);
            }
        }
    }
    float buried(float t){return oldDepth+(visibleDepth-oldDepth)*t;}
    float tucked(float t){return oldTuck+(tuck-oldTuck)*t;}
    boolean committedTo(LivingEntity target){
        return !spent && !m_213877_() && quarry==target && m_9236_()==target.m_9236_()
            && (phase()==WIND || phase()==LEAP);
    }
    float fold(float t){return oldFold+(fold-oldFold)*t;}
    float rise(float t){return oldRise+(rise-oldRise)*t;}
    float stride(float t){return oldStride+(stride-oldStride)*t;}
    static boolean launch(ServerLevel level,ServerPlayer p,ItemStack item){
        return launch(level,p,item,p.m_20154_());
    }
    static boolean launch(ServerLevel level,LivingEntity p,ItemStack item,Vec3 direction){
        var kind=FieldKit.kind(item);
        if(kind==null || !kind.spider() || item.m_41619_())return false;
        boolean versus=kind==FieldKit.Kind.DUEL;
        var bot=new SpiderBomb(FieldKit.SPIDER.get(),level);
        bot.owner=p.m_20148_();
        bot.allegiance=Combat.allegiance(p);
        bot.botOwned=Arena.bot(p);
        bot.freePlacement=bot.botOwned || p instanceof ServerPlayer player && player.m_150110_().f_35937_;
        if(!bot.freePlacement)bot.stored=item.m_255036_(1);
        bot.m_20088_().m_135381_(STATE,(byte)(THROWN|(versus?PVP:0)));
        if(!bot.positionForThrow(level,p)){
            if(p instanceof ServerPlayer player)player.m_5661_(Component.m_237115_("message.rf2_reticles.throw_blocked"),true);
            return false;
        }
        bot.m_20256_(direction.m_82541_().m_82490_(.71).m_82520_(0,.115,0));
        return level.m_7967_(bot);
    }

    // The flying bomb is 0.62 blocks wide. A player (0.60) can stand flush
    // against a wall or beam that clips just the outer 0.01 of the bomb.
    // Try single axes first, then inside corners. Never project past a wall.
    private static final int[][] THROW_OFFSETS={
        {1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}
    };
    private boolean positionForThrow(ServerLevel level,LivingEntity p){
        Vec3 origin=p.m_146892_().m_82520_(0,-.43,0);
        float yaw=p.m_146908_();
        m_7678_(origin.f_82479_,origin.f_82480_,origin.f_82481_,yaw,0);
        var box=m_20191_();
        if(level.m_45756_(this,box))return true;

        // A crawling player's eye is only 0.40 above the floor.
        double up=Math.min(.031,Math.max(0,p.m_20191_().f_82289_-box.f_82289_));
        if(up>0 && level.m_45756_(this,box.m_82386_(0,up,0))){
            m_7678_(origin.f_82479_,origin.f_82480_+up,origin.f_82481_,yaw,0);
            return true;
        }
        double pad=Math.min(.0101,(m_20205_()-p.m_20205_())*.5+1e-5);
        if(pad<=0)return false;
        for(int[] offset:THROW_OFFSETS){
            double dx=pad*offset[0],dz=pad*offset[1];
            if(!level.m_45756_(this,box.m_82386_(dx,up,dz)))continue;
            m_7678_(origin.f_82479_+dx,origin.f_82480_+up,origin.f_82481_+dz,yaw,0);
            return true;
        }
        return false;
    }
    @Override public boolean m_142535_(float fall,float scale,DamageSource source){return false;}
    @Override public boolean m_6094_(){return false;}
    @Override public boolean m_6063_(){return false;}
    @Override public boolean m_6573_(Player p){return false;}
    @Override public void m_7334_(Entity other){}
    @Override protected void m_6138_(){}
    @Override public void m_7380_(CompoundTag tag){
        super.m_7380_(tag);
        if(owner!=null)tag.m_128362_("RF2Owner",owner);
        if(!allegiance.isEmpty())tag.m_128359_("RF2Allegiance",allegiance);
        if(disarmed)tag.m_128379_("RF2Safe",true);
        if(botOwned)tag.m_128379_("RF2Bot",true);
        tag.m_128379_("RF2Versus",versus());
        if(freePlacement)tag.m_128379_("RF2Free",true);
        else if(stored!=null)tag.m_128365_("RF2Item",stored.m_41739_(new CompoundTag()));
        tag.m_128379_("RF2Placed",phase()!=THROWN);
        tag.m_128379_("RF2Buried",phase()==WAIT && depth==DEPTH);
    }
    @Override public void m_7378_(CompoundTag tag){
        super.m_7378_(tag);
        owner=tag.m_128403_("RF2Owner")?tag.m_128342_("RF2Owner"):null;
        allegiance=tag.m_128461_("RF2Allegiance");
        disarmed=tag.m_128471_("RF2Safe");
        botOwned=tag.m_128471_("RF2Bot");
        // A saved chase or leap must reacquire and recheck line of sight after loading.
        int state=tag.m_128471_("RF2Placed")?WAIT:THROWN;
        int savedDepth=state==WAIT && tag.m_128471_("RF2Buried")?DEPTH:0;
        m_20088_().m_135381_(STATE,(byte)(state|(tag.m_128471_("RF2Versus")?PVP:0)|(savedDepth<<4)));
        freePlacement=tag.m_128471_("RF2Free");
        stored=null;
        if(!freePlacement && tag.m_128425_("RF2Item",10)){
            var s=ItemStack.m_41712_(tag.m_128469_("RF2Item"));
            if(!s.m_41619_() && FieldKit.kind(s)==model())stored=s.m_255036_(1);
        }
        scan=m_19879_()&7;
    }
    private FieldKit.Kind model(){return versus()?FieldKit.Kind.DUEL:FieldKit.Kind.SPIDER;}
    // Use vanilla entity interaction and its reach checks. Keep the selected
    // slot empty so holding Use cannot immediately throw the recovered item.
    private static int destination(ServerPlayer p,ItemStack stack){
        var inv=p.m_150109_();
        int merge=inv.m_36050_(stack);
        if(merge>=0)return merge;
        for(int i=0;i<inv.f_35974_.size();i++){
            if(i!=inv.f_35977_ && inv.f_35974_.get(i).m_41619_())return i;
        }
        return -1;
    }
    @Override protected InteractionResult m_6071_(Player player,InteractionHand hand){
        if(hand!=InteractionHand.MAIN_HAND || !player.m_21205_().m_41619_() || player.m_5833_()
                || phase()!=WAIT || spent || m_213877_())return InteractionResult.PASS;
        if(!(m_9236_() instanceof ServerLevel level))return InteractionResult.SUCCESS;
        if(!(player instanceof ServerPlayer p) || !p.m_6084_() || p!=thrower() || !m_20096_()
                || quarry!=null || !p.m_142582_(this)
                || !((net.minecraftforge.common.extensions.IForgePlayer)p).canReach(this,0))return InteractionResult.FAIL;
        // Old saves have the owner and variant but no stack. Always reconstruct
        // exactly one device of the matching type, never loot or a foreign item.
        if(!freePlacement){
            ItemStack refund=stored==null?new ItemStack(model().item()):stored.m_255036_(1);
            int target=destination(p,refund);
            if(target<0 || !p.m_150109_().m_36040_(target,refund)){
                p.m_5661_(Component.m_237115_("message.rf2_reticles.no_room"),true);
                return InteractionResult.FAIL;
            }
            p.m_150109_().m_6596_();
        }
        spent=true;
        level.m_6263_(null,m_20185_(),m_20186_(),m_20189_(),SoundEvents.f_12019_,SoundSource.PLAYERS,.42f,1.24f);
        m_146870_();
        return InteractionResult.CONSUME;
    }
    LivingEntity thrower(){
        if(owner!=null && m_9236_() instanceof ServerLevel s && s.m_8791_(owner) instanceof LivingEntity e
                && (e instanceof ServerPlayer || Arena.bot(e)))return e;
        return null;
    }
    private void checkOwner(){
        LivingEntity p=thrower();
        if(!disarmed && p!=null){
            String current=Combat.allegiance(p);
            // Legacy saves predate allegiance tracking. Capture the first known owner once.
            if(allegiance.isEmpty())allegiance=current;
            else if(!allegiance.equals(current))disarmed=true;
        }
        if(p==null || disarmed){
            if(phase()!=WAIT && phase()!=THROWN)rest(10);
            if(botOwned && m_20096_() && (disarmed || ++abandoned>200))m_146870_();
        }else abandoned=0;
    }
    private boolean enemy(LivingEntity p,LivingEntity e){
        if(disarmed || p==null || e==null || e==this || e.m_9236_()!=m_9236_()
                || e.m_20148_().equals(owner) || e.m_20147_())return false;
        if(Arena.actor(e)){
            if(!versus() || Arena.bot(e) && Arena.seat(e)==null)return false;
        }else if(!(e instanceof Enemy))return false;
        return Grenade.allowed(p,e) && !Combat.relation(p,e).spider();
    }
    private boolean open(Vec3 from,Vec3 to){
        return m_9236_().m_45547_(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this))
            .m_6662_()==HitResult.Type.MISS;
    }
    private Vec3 body(){return m_20182_().m_82520_(0,depth==FOLDED?.2075:.27-.19*sink(depth),0);}
    private boolean supported(){
        // Sink the rig, never the actual feet. Only bury over terrain at the centre
        // of the chassis, not over a gap, in water, or on a thin floating cover.
        if(!m_20096_() || m_20072_() || m_20077_())return false;
        var feet=m_20182_();
        var ground=BlockPos.m_274446_(feet.m_82520_(0,-.012,0));
        var shape=m_9236_().m_8055_(ground).m_60812_(m_9236_(),ground);
        if(shape.m_83281_())return false;
        double y=feet.f_82480_-Math.floor(feet.f_82480_-.012);
        double z=feet.f_82481_-Math.floor(feet.f_82481_),x=feet.f_82479_-Math.floor(feet.f_82479_);
        double top=shape.m_83290_(Direction.Axis.Y,z,x);
        return Math.abs(y-top)<.02 && top-shape.m_83288_(Direction.Axis.Y)>.15;
    }
    private boolean room(){
        return depth==0 || m_9236_().m_45756_(this,SIZE[0].m_20393_(m_20182_()));
    }
    private Vec3 arc(double t){
        return start.m_165921_(end,t).m_82520_(0,lift*4*t*(1-t),0);
    }
    // Direct sight alone misses low ceilings and the inside corner of doorways.
    // Sample the entire collision box and use the same curve for actual movement.
    private boolean aim(LivingEntity e){
        if(m_20280_(e)>reachSquared())return false;
        start=m_20182_();
        Vec3 eye=e.m_146892_();
        if(aimAt(e,eye,0))return true;
        // Do not turn a low doorway into a reason to dive at the feet of
        // someone standing in the open. Crawl out first. Only lower our aim
        // if the head itself cannot accommodate the shell.
        if(!covered(eye))return false;
        for(double fraction:EXPOSED){
            Vec3 point=exposed(e,fraction);
            if(point.f_82480_<eye.f_82480_-.15 && aimAt(e,point,fraction))return true;
        }
        return false;
    }
    private boolean covered(Vec3 eye){
        return !m_9236_().m_45756_(this,SIZE[0].m_20393_(eye.m_82520_(0,-.30,0)));
    }
    private static Vec3 exposed(LivingEntity e,double fraction){
        return e.m_20182_().m_82520_(0,e.m_20206_()*fraction,0);
    }
    private Vec3 contactPoint(LivingEntity e){
        return contactHeight==0?e.m_146892_():exposed(e,contactHeight);
    }
    private boolean aimAt(LivingEntity e,Vec3 eye,double height){
        if(Math.abs(eye.f_82480_-start.f_82480_)>3.15 || !open(start.m_82520_(0,.27,0),eye))return false;
        // A short, capped horizontal lead. Recomputed at takeoff, then frozen:
        // sidestepping a launched spider remains a valid way to dodge.
        double dx=e.m_20185_()-e.f_19854_,dz=e.m_20189_()-e.f_19856_;
        double travel=dx*dx+dz*dz;
        if(travel>.0001 && travel<.16){
            double lead=Math.min(8,1.24/Math.sqrt(travel));
            var next=eye.m_82520_(lead*dx,0,lead*dz);
            if(open(eye,next))eye=next;
        }
        var box=depth==0?m_20191_():SIZE[0].m_20393_(start);
        var toward=eye.m_82546_(start).m_82542_(1,0,1).m_82541_();
        // Small slimes and silverfish have an eye below the radius of the chassis.
        double drop=Math.min(.30,Math.max(0,eye.f_82480_-e.m_20186_()-.015));
        end=eye.m_82520_(0,-drop,0).m_82546_(toward.m_82490_(.25));
        for(int attempt=0;attempt<2;attempt++){
            lift=attempt==0?.55:.13;
            boolean clear=true;
            contactTick=FLIGHT;
            for(int j=1;j<=FLIGHT*2;j++){
                Vec3 point=arc(j/(FLIGHT*2.0));
                if(!m_9236_().m_45756_(this,box.m_82383_(point.m_82546_(start)))){clear=false;break;}
                if(j%2==0 && j>=6 && j/2<contactTick && point.m_82520_(0,.27,0).m_82557_(eye)<.46*.46)
                    contactTick=j/2;
            }
            if(clear){
                contactHeight=height;
                return true;
            }
        }
        return false;
    }
    private void halt(){
        m_21573_().m_26573_();
        m_21564_(0);m_21570_(0);m_6862_(false);
        m_20334_(0,Math.min(0,m_20184_().f_82480_),0);
    }
    private void rest(int delay){
        halt();quarry=null;phase(WAIT);scan=delay;route=0;
    }
    private void face(LivingEntity e){
        double dx=e.m_20185_()-m_20185_(),dz=e.m_20189_()-m_20189_();
        if(dx*dx+dz*dz<.001)return;
        float yaw=(float)Math.toDegrees(Math.atan2(-dx,dz));
        m_146922_(yaw);m_5616_(yaw);m_5618_(yaw);
    }
    private void followUp(){
        halt();face(quarry);phase(TRACK);
    }
    private void brace(){
        // The first step of the flight happens on the tick the wind-up ends.
        if(!SpiderVolley.reserve(this,quarry,WIND_TICKS+contactTick-1)){followUp();return;}
        halt();face(quarry);phase(WIND);wind=WIND_TICKS;
        if(m_9236_() instanceof ServerLevel level)FieldKit.play(level,body(),FieldKit.SPRING,.65f,1);
    }
    // A path may be valid to the navigator yet impossible to walk, for example
    // when the destination is occupied. Back off for this target only. A newly
    // available pounce and other targets never have to wait for a retry.
    private boolean stalled(){
        if(routeAnchor==null || m_20238_(routeAnchor)>.55*.55){
            routeAnchor=m_20182_();stalledTicks=0;
        }
        if(++stalledTicks<30)return false;
        stalledId=quarry.m_19879_();
        retryAt=m_9236_().m_46467_()+40;
        rest(4);
        return true;
    }
    private Path approach(LivingEntity e){
        if(e.m_19879_()==stalledId && m_9236_().m_46467_()<retryAt)return null;
        Path path=m_21573_().m_6570_(e,0);
        if(path==null || path.m_77392_())return null;
        // Stand next to a target the navigator cannot occupy (e.g. a wide mob).
        if(path.m_77403_())return path;
        var n=path.m_77395_();
        if(n==null || path.m_77398_()<2)return null;
        var point=n.m_77288_().m_252807_();
        if(e.m_20238_(point)>=reachSquared())return null;
        if(open(point,e.m_146892_()))return path;
        if(covered(e.m_146892_())){
            for(double fraction:EXPOSED)if(open(point,exposed(e,fraction)))return path;
        }
        return null;
    }
    private boolean pursue(LivingEntity e){
        var path=approach(e);
        if(path==null || !m_21573_().m_26536_(path,1.12))return false;
        if(phase()!=RUN || quarry!=e){routeAnchor=m_20182_();stalledTicks=0;}
        quarry=e;phase(RUN);route=8;return true;
    }
    private void wake(LivingEntity e){
        halt();quarry=e;phase(SURFACE);
    }
    private void scan(LivingEntity p){
        if(disarmed || p==null){scan=12;return;}
        double detect=ArmoryRules.value("spider_bomb","detect");
        var candidates=m_9236_().m_6443_(LivingEntity.class,m_20191_().m_82400_(detect),
                e->m_20280_(e)<=detect*detect && enemy(p,e));
        if(candidates.isEmpty()){scan=7+(m_19879_()&3);return;}
        candidates.sort(Comparator.comparingDouble(this::m_20280_));
        // Limit pathfinder work in crowded rooms. Always check close, exposed targets.
        int probes=0;
        for(var e:candidates){
            if(depth>0){
                if(aim(e) || probes++<3 && approach(e)!=null){wake(e);return;}
            }else{
                if(cooldown==0 && aim(e)){quarry=e;brace();return;}
                if(probes++<3 && pursue(e))return;
            }
        }
        scan=17+(m_19879_()&3);
    }
    @Override protected void m_8024_(){
        super.m_8024_();
        if(spent || !(m_9236_() instanceof ServerLevel))return;
        int mode=phase();
        if(cooldown>0)cooldown--;
        if(mode==THROWN){
            if(m_20096_())rest(1);
            return;
        }
        if(mode==LEAP)return;
        if(mode==WAIT){
            if(!m_20096_()){
                if(depth>0)pose(WAIT,0);
                return;
            }
            boolean check=--scan<=0;
            if(check){
                if(room())scan(thrower());
                else scan=8;
                if(phase()!=WAIT)return;
            }
            // A settled trap does not poll block shapes or send pose data every tick.
            if(depth<DEPTH || check){
                boolean floor=supported();
                if(floor && depth!=DEPTH)pose(WAIT,depth==FOLDED?1:depth+1);
                else if(!floor && depth!=FOLDED && room())pose(WAIT,FOLDED);
            }
            return;
        }
        var p=thrower();
        if(!enemy(p,quarry) || m_20280_(quarry)>LEASH*LEASH){rest(3);return;}
        if(mode==SURFACE){
            if(!room()){rest(6);return;}
            if(depth>0)pose(SURFACE,depth==FOLDED?0:depth-1);
            if(depth>0)return;
            if(m_20096_() && cooldown==0 && aim(quarry))brace();
            else if(!pursue(quarry))rest(4);
            return;
        }
        if(mode==WIND){
            face(quarry);
            if(--wind>0)return;
            if(m_20096_() && aim(quarry)){
                if(!SpiderVolley.onTime(this,quarry,contactTick-1)){followUp();return;}
                halt();flight=0;phase(LEAP);return;
            }
            if(!pursue(quarry))rest(4);
            return;
        }
        if(m_20096_() && cooldown==0 && m_20280_(quarry)<=reachSquared()){
            if(SpiderVolley.busy(this,quarry) && (open(body(),quarry.m_146892_()) || aim(quarry))){
                if(mode!=TRACK)followUp();else face(quarry);
                return;
            }
            if(aim(quarry)){brace();return;}
        }
        if(mode==RUN && stalled())return;
        if((mode==TRACK || --route<=0 || m_21573_().m_26571_()) && m_20096_() && !pursue(quarry))rest(5);
    }
    @Override public void m_7023_(Vec3 input){
        if(!(m_9236_() instanceof ServerLevel level)){super.m_7023_(input);return;}
        int mode=phase();
        if(mode!=LEAP){
            if(mode==WAIT || mode==WIND || mode==TRACK || mode==SURFACE){
                m_20334_(0,Math.min(0,m_20184_().f_82480_),0);
                input=Vec3.f_82478_;
            }
            super.m_7023_(input);return;
        }
        var p=thrower();
        if(spent || !enemy(p,quarry)){miss();return;}
        var step=arc(++flight/(double)FLIGHT);
        var delta=step.m_82546_(m_20182_());
        if(!level.m_45756_(this,m_20191_().m_82383_(delta))){miss();return;}
        m_20256_(Vec3.f_82478_);m_6478_(MoverType.SELF,delta);
        if(m_20238_(step)>.0001){miss();return;}
        face(quarry);
        var eyes=contactPoint(quarry);
        // Follow the selected body region for contact only. Flight stays ballistic.
        double contact=flight>=FLIGHT?.75:.46;
        if(flight>=3 && body().m_82557_(eyes)<contact*contact && open(body(),eyes)){
            if(SpiderVolley.onTime(this,quarry,0)){explode(level,p);return;}
        }
        // Additional damage during flight can reopen the immunity window.
        // Keep the device alive on a rejected contact instead of spending it.
        if(flight>=FLIGHT)miss();
    }
    private void miss(){
        cooldown=10;rest(3);
    }
    @Override public void m_6453_(double x,double y,double z,float yaw,float pitch,int steps,boolean teleport){
        // A leap lasts nine ticks. Normal mob interpolation would leave the target
        // looking at a spider a metre behind the server when it detonates.
        super.m_6453_(x,y,z,yaw,pitch,phase()==LEAP?1:steps,teleport);
    }
    @Override public void m_8119_(){
        if(m_9236_() instanceof ServerLevel){
            checkOwner();
            if(m_213877_())return;
        }
        super.m_8119_();
        if(!m_9236_().f_46443_)return;
        oldFold=fold;oldRise=rise;oldStride=stride;
        oldDepth=visibleDepth;visibleDepth=sink(depth);
        int state=phase();
        float tucked=depth==FOLDED?1:visibleDepth;
        float target=state==LEAP || state==THROWN?1:state==WIND?.18f:state==TRACK?.12f:tucked;
        oldTuck=tuck;
        if(f_19797_==1){oldFold=fold=target;oldDepth=visibleDepth;oldTuck=tuck=tucked;}
        tuck+=Math.max(-.30f,Math.min(.30f,tucked-tuck));
        fold=depth>0?Math.max(tuck,fold-.25f):fold+Math.max(-.23f,Math.min(.37f,target-fold));
        float height=state==RUN?1:state==WIND?-.5f:state==TRACK?-.16f:0;
        rise+=Math.max(-.3f,Math.min(.3f,height-rise));
        if(state==RUN)stride+=Math.min(1.37f,(float)Math.hypot(m_20185_()-f_19854_,m_20189_()-f_19856_)*3.1f);
    }
    @Override public boolean m_6469_(DamageSource cause,float amount){
        if(spent || !(amount>0) || !(m_9236_() instanceof ServerLevel level) || m_213877_() || m_6673_(cause))return false;
        // The splash loop already excludes all spider chassis. Also reject a
        // forwarded blast carrying another spider as its direct source.
        if(cause.m_7640_() instanceof SpiderBomb && cause.m_269533_(DamageTypeTags.f_268415_))return false;
        if(cause.m_7639_() instanceof LivingEntity attacker && Combat.relation(attacker,this).spider())return false;
        // Even a light hit shorts the device. Never route this through the explosion path.
        spent=true;
        FieldKit.play(level,body(),FieldKit.ARC,.84f,1.28f);
        level.m_7605_(this,BROKEN);
        m_146870_();
        return true;
    }
    private void explode(ServerLevel level,LivingEntity p){
        if(spent || !enemy(p,quarry))return;
        spent=true;
        Vec3 origin=body();
        var sound=ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation("minecraft","entity.generic.explode"));
        if(sound!=null)level.m_6263_(null,origin.f_82479_,origin.f_82480_,origin.f_82481_,sound,SoundSource.PLAYERS,1.42f,1.13f);
        level.m_7605_(this,BURST);
        var cause=level.m_269111_().m_269036_(this,p);
        double radius=ArmoryRules.value("spider_bomb","radius");
        float damage=(float)ArmoryRules.value("spider_bomb","damage");
        for(var e:level.m_45976_(LivingEntity.class,m_20191_().m_82400_(radius))){
            // Apply the same whitelist to splash. A Hunter cannot harm players near its target.
            if(e instanceof SpiderBomb || !enemy(p,e))continue;
            var center=e.m_20191_().m_82399_();
            var eye=e.m_146892_();
            double distance=Math.min(origin.m_82554_(center),origin.m_82554_(eye));
            // The direct victim may only have its shins outside the block.
            // Secondary targets still require clear sight of their centre or eyes.
            if(e==quarry && contactHeight!=0){
                Vec3 hit=contactPoint(e);
                if(!open(origin,hit))continue;
                distance=origin.m_82554_(hit);
            }else if(!open(origin,center) && !open(origin,eye))continue;
            if(distance>=radius)continue;
            float power=(float)Math.min(1,(radius-distance)/(radius-.9));
            if(e.m_6469_(cause,damage*power))SpiderVolley.landed(e);
        }
        m_146870_();
    }
    @Override public void m_7822_(byte event){
        if(event==BROKEN || event==BURST)GrenadeFx.spider(m_9236_(),body(),event==BROKEN);
        else super.m_7822_(event);
    }
}
