package rf2.reticles;

import com.tacz.guns.config.common.AmmoConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.ForgeRegistries;
import rf2.reticles.FieldKit.Kind;

/** One flight entity for all three types. Fuse time starts on release, including
 * bounces. The satchel remains a separate, contact-armed projectile. */
public final class Grenade extends ThrowableItemProjectile implements IEntityAdditionalSpawnData {
    private Vec3 initial;
    private int ticks=ArmoryRules.ticks("frag_grenade","fuse_ticks");
    private int contactLock;
    public Grenade(EntityType<? extends Grenade> type,Level level) { super(type,level); }
    Grenade(EntityType<? extends Grenade> type,LivingEntity owner,Level level,Kind kind) {
        super(type,owner,level);
        m_37446_(new ItemStack(kind.item()));
        ticks=ArmoryRules.ticks(kind.id,"fuse_ticks");
    }
    public Kind kind(){
        Kind k=FieldKit.kind(m_37454_());
        return k==null || !k.pin()?Kind.FRAG:k;
    }
    public int remaining(){return ticks;}
    @Override protected Item m_7881_(){return FieldKit.FRAG_ITEM.get();}
    @Override public Packet<ClientGamePacketListener> m_5654_(){return NetworkHooks.getEntitySpawningPacket(this);}
    // The Forge spawn packet does not carry the vanilla projectile owner.
    // Mirror it for client collision prediction and for the throwing hand.
    @Override public void writeSpawnData(FriendlyByteBuf out) {
        Entity owner=m_19749_();
        out.m_130130_(owner==null?0:owner.m_19879_());
        // Only a newly released grenade may close a matching hand pose.
        // An older one can enter a remote player's tracking range later.
        out.writeByte(f_19797_<=2 ? kind().ordinal() : -1);
    }
    @Override public void readSpawnData(FriendlyByteBuf in) {
        int id=in.m_130242_();
        int fresh=in.readByte();
        if(id!=0 && m_9236_().m_6815_(id) instanceof LivingEntity owner){
            m_5602_(owner);
            if(fresh>=0 && owner instanceof Player p)GrenadePose.launched(p,fresh);
        }
        initial=m_20182_();
    }
    double trailLimit(Vec3 pos) {
        if(initial==null || f_19797_>6)return Double.POSITIVE_INFINITY;
        return Math.max(0,pos.m_82546_(initial).m_82553_()-1.13);
    }
    private boolean contact(Entity e) {
        return contactLock==0 && e instanceof LivingEntity && e!=m_19749_() && e.m_6084_() && !e.m_5833_();
    }
    @Override public void m_8119_() {
        m_6075_();
        if(m_213877_())return;
        var level=m_9236_();
        var from=m_20182_();
        Vec3 v=m_20184_();
        var hit=ProjectileUtil.m_278158_(this,this::contact);
        boolean impact=hit.m_6662_()!=HitResult.Type.MISS;
        Vec3 to;
        if(contactLock>0)contactLock--;
        if(impact) {
            boolean soft=hit instanceof EntityHitResult;
            Vec3 normal=hit instanceof BlockHitResult wall?Vec3.m_82528_(wall.m_82434_().m_122436_()):v.m_82541_().m_82490_(-1);
            double incoming=Math.max(0,-v.m_82526_(normal));
            Vec3 tangent=v.m_82549_(normal.m_82490_(incoming));
            double lift=soft?.12:Math.min(.39,incoming*.41);
            if(soft)contactLock=6;
            boolean rolling=normal.f_82480_>.9 && incoming<.145;
            v=tangent.m_82490_(rolling?.59:.76).m_82549_(normal.m_82490_(rolling?0:lift));
            if(soft)v=v.m_82520_(0,.105,0);
            to=hit.m_82450_().m_82549_(normal.m_82490_(rolling?.018:.037));
            if(incoming>.16 && level instanceof ServerLevel server)
                FieldKit.play(server,to,FieldKit.SKIP,(float)Math.min(.49,incoming*.78),1.19f);
        } else to=from.m_82549_(v);
        m_6034_(to.f_82479_,to.f_82480_,to.f_82481_);
        m_20256_(v.m_82490_(m_20069_()?.73:.986).m_82520_(0,-.052,0));
        if(level.f_46443_) {
            if(f_19797_>1 && v.m_82556_()>.015)GrenadeFx.trail(level,kind(),from,to);
        } else if(--ticks<=0 && level instanceof ServerLevel server) {
            burst(server);m_146870_();
        }
    }

    private boolean exposed(Level level,Vec3 sample){
        return level.m_45547_(new ClipContext(m_20182_(),sample,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this))
                .m_6662_()==HitResult.Type.MISS;
    }
    static boolean allowed(Entity owner,LivingEntity target) {
        if(!target.m_6084_() || target.m_5833_() || target instanceof Player pl && pl.m_7500_())return false;
        if(AmmoConfig.ENABLE_BULLET_DAMAGE_IGNORE_LIST.get()){
            var key=ForgeRegistries.ENTITY_TYPES.getKey(target.m_6095_());
            if(key!=null && AmmoConfig.BULLET_DAMAGE_IGNORE_LIST.get().contains(key.toString()))return false;
        }
        return true;
    }
    private void burst(ServerLevel level) {
        Kind k=kind();
        boolean wet=m_20069_();
        Entity owner=m_19749_();
        double r=ArmoryRules.value(k.id,"radius");
        var center=m_20182_();
        if(k==Kind.SHOCK)FieldKit.play(level,center,FieldKit.ARC,1.37f,.91f);
        else {
            var sound=ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation("minecraft",
                k==Kind.FRAG?"entity.generic.explode":wet?"block.fire.extinguish":"item.firecharge.use"));
            if(sound!=null)level.m_6263_(null,m_20185_(),m_20186_(),m_20189_(),sound,SoundSource.PLAYERS,1.6f,k==Kind.FRAG?1.17f:.8f);
        }
        level.m_7605_(this,(byte)(60+k.ordinal()));
        if(k==Kind.FIRE && wet)return;
        // No secondary entities, damage through solid walls or fire blocks.
        for(var target:level.m_45976_(LivingEntity.class,m_20191_().m_82400_(r))){
            if(!allowed(owner,target))continue;
            Vec3 point=target.m_20191_().m_82399_();
            double distance=point.m_82546_(center).m_82553_();
            if(distance>=r)continue;
            int clear=(exposed(level,point)?1:0)+(exposed(level,target.m_146892_())?1:0);
            if(clear==0)continue;
            float factor=(float)(Math.min(1,(r-distance)/(r-1.35))*clear*.5);
            var policy=Combat.relation(owner,target);
            if(target instanceof SpiderBomb && policy.spider())continue;
            if(k==Kind.SHOCK) {
                if(policy.effects())continue;
                int time=Math.max(1,Math.round((28+68*factor)*(ArmoryRules.ticks(k.id,"duration_ticks")/96f)));
                if(target instanceof Player) {
                    target.m_147207_(new MobEffectInstance(FieldKit.SHOCK.get(),time,0,false,false,false),owner);
                    int slowLevel=ArmoryRules.ticks(k.id,"slow_level");
                    if(slowLevel>0 && target.m_21023_(FieldKit.SHOCK.get())) {
                        // Use vanilla duration/amplifier merging. Preserve the appearance of
                        // an existing potion and never remove unrelated effects on expiry.
                        var prev=target.m_21124_(MobEffects.f_19597_);
                        target.m_147207_(new MobEffectInstance(MobEffects.f_19597_,time,slowLevel-1,
                            prev!=null && prev.m_19571_(),prev!=null && prev.m_19572_(),prev!=null && prev.m_19575_()),owner);
                    }
                } else {
                    var slow=ForgeRegistries.MOB_EFFECTS.getValue(new ResourceLocation("minecraft","slowness"));
                    var weak=ForgeRegistries.MOB_EFFECTS.getValue(new ResourceLocation("minecraft","weakness"));
                    if(slow!=null)target.m_147207_(new MobEffectInstance(slow,time,3,false,false,false),owner);
                    if(weak!=null)target.m_147207_(new MobEffectInstance(weak,time,0,false,false,false),owner);
                    Stagger.kick(target,center,factor);
                }
                continue;
            }
            float dmg=(float)ArmoryRules.value(k.id,"damage");
            var cause=level.m_269111_().m_269036_(this,owner);
            boolean protectedBlast=policy.blast();
            if(!protectedBlast && !target.m_6469_(cause,dmg*factor))continue;
            if(k==Kind.FIRE && !policy.effects() && !target.m_5825_() && !target.m_20071_() && AmmoConfig.IGNITE_ENTITY.get()){
                int burn=ArmoryRules.ticks(k.id,"burn_seconds");
                if(burn>0)target.m_20254_(Math.max(1,Math.round(burn*factor)));
            }
            if(!protectedBlast && k==Kind.FRAG && AmmoConfig.EXPLOSIVE_AMMO_KNOCK_BACK.get()){
                Vec3 away=point.m_82546_(center).m_82541_().m_82490_(.43*factor);
                target.m_5997_(away.f_82479_,.16*factor,away.f_82481_);
            }
        }
    }
    @Override public void m_7822_(byte event){
        if(event>=60 && event<=62)GrenadeFx.burst(m_9236_(),FieldKit.TYPES_IN_ORDER[event-60],m_20182_(),m_20069_());
        else super.m_7822_(event);
    }
    @Override public void m_7380_(CompoundTag tag){
        super.m_7380_(tag);tag.m_128405_("RF2Ticks",ticks);
    }
    @Override public void m_7378_(CompoundTag tag){
        super.m_7378_(tag);
        ticks=Math.max(1,Math.min(400,tag.m_128451_("RF2Ticks")));
    }
}

