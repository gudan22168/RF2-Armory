package rf2.reticles;

import com.tacz.guns.config.common.AmmoConfig;
import com.tacz.guns.util.ExplodeUtil;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.joml.Vector3f;

/** The countdown starts on the first block contact. Only the server arms or detonates it. */
public final class Satchel extends ThrowableItemProjectile {
    private static final EntityDataAccessor<Integer> SIDE=SynchedEntityData.m_135353_(Satchel.class,EntityDataSerializers.f_135028_);
    private static final DustParticleOptions GREEN=new DustParticleOptions(new Vector3f(.53f,1,.38f),.59f);
    private static final DustParticleOptions RED=new DustParticleOptions(new Vector3f(1,.15f,.09f),.76f);
    private int ticks=ArmoryRules.ticks("satchel","fuse_ticks");
    private Vec3 anchor;

    public Satchel(EntityType<? extends Satchel> type,Level level){super(type,level);}
    public Satchel(EntityType<? extends Satchel> type,LivingEntity owner,Level level){super(type,owner,level);}
    @Override protected void m_8097_(){super.m_8097_();m_20088_().m_135372_(SIDE,-1);}
    @Override protected Item m_7881_(){return FieldKit.CHARGE.get();}
    @Override public Packet<ClientGamePacketListener> m_5654_(){return NetworkHooks.getEntitySpawningPacket(this);}
    @Override protected boolean m_5603_(Entity e){return false;}
    @Override protected float m_7139_(){return .047f;}
    public int side(){return m_20088_().m_135370_(SIDE);}
    @Override protected void m_8060_(BlockHitResult hit) {
        if(!(m_9236_() instanceof ServerLevel level) || side()>=0)return;
        var face=hit.m_82434_();
        anchor=hit.m_82450_().m_82549_(Vec3.m_82528_(face.m_122436_()).m_82490_(.088));
        m_20088_().m_135381_(SIDE,face.ordinal());
        m_20256_(Vec3.f_82478_);
        m_20242_(true);
        FieldKit.play(level,anchor,FieldKit.ATTACH,1,.9f);
    }
    @Override public void m_8119_() {
        if(side()<0) {
            super.m_8119_();
            if (anchor!=null) {
                m_6034_(anchor.f_82479_,anchor.f_82480_,anchor.f_82481_);
                m_20256_(Vec3.f_82478_);
                f_19812_=true;
            } else if (f_19797_>300 && !m_9236_().f_46443_) m_146870_();
            return;
        }
        m_6075_();
        m_20256_(Vec3.f_82478_);
        if(!(m_9236_() instanceof ServerLevel level) || m_213877_()) return;
        if(--ticks<=0) {
            ExplodeUtil.createExplosion(m_19749_(),this,(float)ArmoryRules.value("satchel","damage"),
                (float)ArmoryRules.value("satchel","radius"),AmmoConfig.EXPLOSIVE_AMMO_KNOCK_BACK.get(),
                    AmmoConfig.EXPLOSIVE_AMMO_DESTROYS_BLOCK.get(),m_20182_());
            m_146870_();
        } else if(ticks%(ticks>18?10:3)==0) {
            var pos=m_20182_().m_82549_(Vec3.m_82528_(Direction.values()[side()].m_122436_()).m_82490_(.081));
            level.m_8767_(ticks>18?GREEN:RED,pos.f_82479_,pos.f_82480_,pos.f_82481_,1,.016,.016,.016,0);
        }
    }
    @Override public void m_7380_(CompoundTag tag) {
        super.m_7380_(tag);
        tag.m_128405_("Surface",side());
        tag.m_128405_("Countdown",ticks);
    }
    @Override public void m_7378_(CompoundTag tag) {
        super.m_7378_(tag);
        int face=tag.m_128451_("Surface");
        if(face>=0 && face<6 && tag.m_128441_("Surface")) {
            m_20088_().m_135381_(SIDE,face);
            ticks=Math.max(1,Math.min(600,tag.m_128451_("Countdown")));
            m_20242_(true);
        }
    }
}
