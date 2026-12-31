package rf2.reticles;

import com.tacz.guns.config.common.AmmoConfig;
import com.tacz.guns.util.ExplodeUtil;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.joml.Vector3f;

/** One entity across flight, attachment, support loss and reattachment. The inherited
 * item stack synchronizes the variant even for late viewers. Legacy saves are timed. */
public final class Satchel extends ThrowableItemProjectile {
    private static final EntityDataAccessor<Integer> SIDE=SynchedEntityData.m_135353_(Satchel.class,EntityDataSerializers.f_135028_);
    private static final DustParticleOptions GREEN=new DustParticleOptions(new Vector3f(.53f,1,.38f),.59f);
    private static final DustParticleOptions RED=new DustParticleOptions(new Vector3f(1,.15f,.09f),.76f);
    private static final DustParticleOptions CHIPS=new DustParticleOptions(new Vector3f(.78f,.61f,1),.8f);
    private static final Direction[] FACES=Direction.values();
    private static final double SEAT=ContactField.BACK+.001;
    private int ticks=ArmoryRules.ticks("satchel","fuse_ticks");
    private int plane;
    private Vec3 anchor;
    private BlockPos support;
    private UUID operator,round;
    private String playerName="";
    private long armAt;
    private boolean spent;
    // Static support shapes are shared by vanilla. Cache only an exact shape and seat.
    private net.minecraft.world.phys.shapes.VoxelShape seatedShape;
    private Vec3 seatedAt;
    private enum Support { UNLOADED, REMOVED, ATTACHED }

    public Satchel(EntityType<? extends Satchel> type,Level level){super(type,level);}
    public Satchel(EntityType<? extends Satchel> type,LivingEntity owner,Level level){super(type,owner,level);}
    @Override protected void m_8097_(){super.m_8097_();m_20088_().m_135372_(SIDE,-1);}
    @Override protected Item m_7881_(){return FieldKit.CHARGE.get();}
    @Override public Packet<ClientGamePacketListener> m_5654_(){return NetworkHooks.getEntitySpawningPacket(this);}
    @Override protected boolean m_5603_(Entity e){return false;}
    @Override protected float m_7139_(){return .047f;}
    public int side(){return m_20088_().m_135370_(SIDE);}
    public boolean contact(){return m_37454_().m_150930_(FieldKit.SENSOR.get());}
    boolean configure(ServerLevel level,LivingEntity owner){
        var seat=Arena.participantSeat(owner);
        if(seat!=null){
            if(seat.frozen() || Arena.ended(level,seat))return false;
            round=ChargeRound.bind(level,owner,seat);
        }
        operator=owner.m_20148_();
        if(owner instanceof Player)playerName=owner.m_6302_();
        m_37446_(new ItemStack(FieldKit.SENSOR.get()));
        return true;
    }
    @Override public boolean m_6087_(){return contact() && !spent && !m_213877_();}
    @Override public boolean m_271807_(){return m_6087_();}
    @Override public boolean m_6097_(){return m_6087_();}
    @Override protected AABB m_142242_(){
        return plane>0?ContactField.bounds(plane-1,m_20182_()):super.m_142242_();
    }
    private void shape(){
        int next=contact()?side()+1:0;
        if(next!=plane){plane=next;m_20011_(m_142242_());}
    }
    @Override public void m_7350_(EntityDataAccessor<?> data){
        super.m_7350_(data);
        if(data==SIDE)shape();
    }
    private Entity source(){
        if(!(m_9236_() instanceof ServerLevel l) || operator==null)return m_19749_();
        return playerName.isEmpty()?l.m_8791_(operator):l.m_7654_().m_6846_().m_11259_(operator);
    }
    // When the owner is offline, use their persistent identity against today's
    // scoreboard and FTB data. A stored team colour would be stale after a transfer.
    private Combat.Relation policy(Entity other){
        if(other==null)return Combat.Relation.BLOCKED;
        if(operator!=null && operator.equals(other.m_20148_()))return Combat.Relation.OTHER;
        Entity owner=source();
        if(owner!=null)return Combat.relation(owner,other);
        if(round!=null || !(m_9236_() instanceof ServerLevel l))return Combat.Relation.BLOCKED;
        if(other instanceof SpiderBomb spider && spider.thrower()!=null)other=spider.thrower();
        if(other instanceof Player p && (p.m_7500_() || p.m_5833_() || !l.m_7654_().m_129799_()))return Combat.Relation.BLOCKED;
        var to=Arena.seat(other);
        if(to!=null && to.safe())return Combat.Relation.BLOCKED;
        if(!playerName.isEmpty()){
            var team=l.m_6188_().m_83500_(playerName);
            if(team!=null && team.m_83536_(other.m_5647_())){
                if(!team.m_6260_() && (other instanceof Player || AmmoConfig.IGNORE_TEAM_FRIENDLY_FIRE.get()))return Combat.Relation.BLOCKED;
                return Combat.Relation.FRIEND;
            }
            if(other instanceof Player player){
                var squad=Squads.byId(operator);
                if(squad!=null && squad.equals(Squads.id(player)))return Combat.Relation.FRIEND;
            }
        }
        return Combat.Relation.OTHER;
    }
    boolean protects(Entity target){
        if(target instanceof Satchel)return true;
        if(!(target instanceof LivingEntity))return false;
        var rule=policy(target);
        return rule.blast() || target instanceof SpiderBomb && rule.spider();
    }
    private boolean current(boolean validate){
        if(spent || m_213877_())return false;
        if(operator!=null && ChargeRound.current(operator,round,validate))return true;
        spent=true;m_146870_();return false;
    }
    boolean triggers(LivingEntity actor){
        if(operator==null || operator.equals(actor.m_20148_()) || !actor.m_6084_()
                || actor.m_5833_() || actor.m_20147_())return false;
        if(Arena.actor(actor)){
            if(CombatConfig.MONSTERS_ONLY.get() || Arena.bot(actor) && Arena.participantSeat(actor)==null)return false;
        }else if(!(actor instanceof Enemy))return false;
        return current(true) && !policy(actor).blast();
    }
    boolean armed(ServerLevel l){
        return contact() && !spent && !m_213877_() && side()>=0 && l.m_46467_()>=armAt && support!=null;
    }
    void activate(ServerLevel l){
        if(!armed(l) || !current(true) || supportState(l)!=Support.ATTACHED)return;
        detonate(source());
    }
    public boolean strike(Entity shooter){
        if(!contact() || !(m_9236_() instanceof ServerLevel l) || !current(true)
                || !(shooter instanceof LivingEntity) || policy(shooter).direct())return false;
        spent=true;
        l.m_8767_(CHIPS,m_20185_(),m_20186_(),m_20189_(),7,.09,.06,.09,.01);
        FieldKit.play(l,m_20182_(),FieldKit.SKIP,.52f,1.32f);
        m_146870_();return true;
    }
    @Override public boolean m_6469_(DamageSource cause,float amount){
        if(!contact() || amount<=0 || cause.m_269533_(DamageTypeTags.f_268415_))return false;
        var direct=cause.m_7640_();
        if(direct instanceof com.tacz.guns.entity.EntityKineticBullet || direct instanceof Projectile && cause.m_269533_(DamageTypeTags.f_268524_))return strike(cause.m_7639_());
        if(direct instanceof LivingEntity && (cause.m_276093_(DamageTypes.f_268464_)
                || cause.m_276093_(DamageTypes.f_268566_) || cause.m_276093_(DamageTypes.f_268511_)))return strike(direct);
        return false;
    }
    private void detonate(Entity owner){
        if(spent || m_213877_())return;
        spent=true;
        ExplodeUtil.createExplosion(owner,this,(float)ArmoryRules.value("satchel","damage"),
            (float)ArmoryRules.value("satchel","radius"),AmmoConfig.EXPLOSIVE_AMMO_KNOCK_BACK.get(),
            AmmoConfig.EXPLOSIVE_AMMO_DESTROYS_BLOCK.get(),m_20182_());
        m_146870_();
    }
    @Override protected void m_8060_(BlockHitResult hit){
        if(!(m_9236_() instanceof ServerLevel level) || side()>=0 || spent)return;
        var face=hit.m_82434_();
        if(contact()){
            if(!current(true))return;
            support=hit.m_82425_().m_7949_();
            armAt=level.m_46467_()+1;
            ContactField.watch(level);
        }
        anchor=hit.m_82450_().m_82549_(Vec3.m_82528_(face.m_122436_()).m_82490_(contact()?SEAT:.088));
        m_20088_().m_135381_(SIDE,face.ordinal());
        m_20256_(Vec3.f_82478_);m_20242_(true);
        FieldKit.play(level,anchor,FieldKit.ATTACH,1,.9f);
    }
    private Support supportState(ServerLevel l){
        if(support==null || side()<0)return Support.REMOVED;
        var chunk=l.m_7726_().m_7131_(support.m_123341_()>>4,support.m_123343_()>>4);
        if(chunk==null)return Support.UNLOADED;
        var shape=chunk.m_8055_(support).m_60812_(l,support);
        if(shape.m_83281_())return Support.REMOVED;
        if(shape==seatedShape && m_20182_().equals(seatedAt))return Support.ATTACHED;
        var v=Vec3.m_82528_(FACES[side()].m_122436_());
        var hit=shape.m_83220_(m_20182_(),m_20182_().m_82546_(v.m_82490_(SEAT+.005)),support);
        if(hit==null || hit.m_82434_()!=FACES[side()] || Math.abs(m_20182_().m_82557_(hit.m_82450_())-SEAT*SEAT)>=.0004)
            return Support.REMOVED;
        seatedShape=shape;seatedAt=m_20182_();
        return Support.ATTACHED;
    }
    private void drop(){
        anchor=null;support=null;seatedShape=null;seatedAt=null;
        m_20088_().m_135381_(SIDE,-1);
        m_20242_(false);m_20256_(new Vec3(0,-.025,0));f_19812_=true;
    }
    @Override public void m_8119_(){
        if(contact()){
            shape();
            if(m_9236_() instanceof ServerLevel && !current(false))return;
        }
        if(side()<0){
            super.m_8119_();
            if(anchor!=null){
                m_6034_(anchor.f_82479_,anchor.f_82480_,anchor.f_82481_);
                m_20256_(Vec3.f_82478_);f_19812_=true;
            }else if(f_19797_>300 && !m_9236_().f_46443_ && !contact())m_146870_();
            return;
        }
        m_6075_();m_20256_(Vec3.f_82478_);
        if(!(m_9236_() instanceof ServerLevel level) || m_213877_())return;
        if(contact()){
            switch(supportState(level)){
                case UNLOADED -> { /* Wait for the neighbour without requesting a chunk. */ }
                case REMOVED -> drop();
                case ATTACHED -> ContactField.watch(level);
            }
            return;
        }
        if(--ticks<=0)detonate(m_19749_());
        else if(ticks%(ticks>18?10:3)==0){
            var pos=m_20182_().m_82549_(Vec3.m_82528_(FACES[side()].m_122436_()).m_82490_(.081));
            level.m_8767_(ticks>18?GREEN:RED,pos.f_82479_,pos.f_82480_,pos.f_82481_,1,.016,.016,.016,0);
        }
    }
    @Override public void m_7380_(CompoundTag tag){
        super.m_7380_(tag);
        tag.m_128405_("Surface",side());
        if(!contact()){tag.m_128405_("Countdown",ticks);return;}
        if(operator!=null)tag.m_128362_("RF2Owner",operator);
        tag.m_128359_("RF2Name",playerName);
        if(round!=null)tag.m_128362_("RF2Round",round);
        if(support!=null)tag.m_128356_("RF2Support",support.m_121878_());
        // Surface -1 and vanilla Motion/NoGravity retain a falling charge.
    }
    @Override public void m_7378_(CompoundTag tag){
        super.m_7378_(tag);
        int face=tag.m_128451_("Surface");
        if(contact()){
            operator=tag.m_128403_("RF2Owner")?tag.m_128342_("RF2Owner"):null;
            playerName=tag.m_128461_("RF2Name");
            round=tag.m_128403_("RF2Round")?tag.m_128342_("RF2Round"):null;
            support=tag.m_128441_("RF2Support")?BlockPos.m_122022_(tag.m_128454_("RF2Support")):null;
            seatedShape=null;seatedAt=null;
        }
        if(face>=0 && face<6 && tag.m_128441_("Surface")){
            m_20088_().m_135381_(SIDE,face);
            if(!contact())ticks=Math.max(1,Math.min(600,tag.m_128451_("Countdown")));
            m_20242_(true);
        }else if(contact())m_20242_(false);
    }
}
