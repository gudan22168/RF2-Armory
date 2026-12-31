package rf2.reticles;

import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.util.EntityUtil;
import com.tacz.guns.util.HitboxHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import java.util.Optional;

/** Once a bomblet hits, keep the same projectile and renderer. Start the
 * short fuse once. Terrain is predicted on both sides, body hits only on the server. */
public final class APBounce {
    public static final double CLEARANCE=.098;
    public interface Carrier {
        void rf2$setBounce(APBounce state);
        boolean rf2$bouncing();
        APBounce rf2$bounceState();
    }

    public record Impact(int id, Vec3 point, Vec3 motion, int ticks, double restitution) {}
    private Vec3 position, velocity;
    private int ticks;
    private final boolean nano;
    private final double restitution;

    private static void write(FriendlyByteBuf b, Vec3 v) {
        b.writeDouble(v.f_82479_); b.writeDouble(v.f_82480_); b.writeDouble(v.f_82481_);
    }
    private static Vec3 read(FriendlyByteBuf b) {
        return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());
    }
    public static void register() {
        DualPistols.NET.registerMessage(3,Impact.class,(s,b)->{
            b.m_130130_(s.id); write(b,s.point); write(b,s.motion); b.m_130130_(s.ticks); b.writeDouble(s.restitution);
        },b->new Impact(b.m_130242_(),read(b),read(b),b.m_130242_(),b.readDouble()),(s,ctx)->{
            var context=ctx.get();
            context.enqueueWork(()->APTrail.receive(s));
            context.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public APBounce(EntityKineticBullet bullet, Impact s) {
        nano=APFuse.NANO.equals(bullet.getGunId());
        position=s.point;
        velocity=s.motion;
        ticks=s.ticks;
        restitution=s.restitution;
        bullet.m_6034_(position.f_82479_,position.f_82480_,position.f_82481_);
        // First contact occurs in the middle of TaCZ's movement step.
        bullet.m_20256_(Vec3.f_82478_);
    }

    /** A late observer starts at the live position with just the remaining fuse. */
    static void track(net.minecraft.server.level.ServerPlayer viewer,EntityKineticBullet bullet){
        var state=((Carrier)bullet).rf2$bounceState();
        if(state==null || state.ticks<=0)return;
        DualPistols.NET.send(PacketDistributor.PLAYER.with(()->viewer),
                new Impact(bullet.m_19879_(),state.position,state.velocity,state.ticks,state.restitution));
    }

    public static void start(EntityKineticBullet bullet,Vec3 point,Vec3 normal,boolean hitEntity) {
        if (!(bullet.m_9236_() instanceof ServerLevel) || bullet.m_213877_() || ((Carrier)bullet).rf2$bouncing()) return;
        if (APFuse.NANO.equals(bullet.getGunId())) {
            double bounce=ArmoryRules.value("nano_gl","rebound");
            Vec3 out=bank(bullet.m_20184_(),normal,bounce);
            Vec3 p=hitEntity ? point.m_82549_(normal.m_82490_(CLEARANCE)) : point;
            var impact=new Impact(bullet.m_19879_(),p,out,Math.max(1,NanoFuse.ticks(bullet)),bounce);
            ((Carrier)bullet).rf2$setBounce(new APBounce(bullet,impact));
            DualPistols.NET.send(PacketDistributor.TRACKING_ENTITY.with(()->bullet),impact);
            FieldKit.play((ServerLevel)bullet.m_9236_(),p,FieldKit.SKIP,.85f,1);
            return;
        }
        var rng=bullet.getRandom();
        Vec3 v=bullet.m_20184_();
        double incoming=Math.max(0,-v.m_82526_(normal));
        Vec3 along=v.m_82549_(normal.m_82490_(incoming));
        double angle=rng.m_188500_()*2*Math.PI;
        double jitter=.065+.066*rng.m_188500_();
        Vec3 sideways=new Vec3(Math.cos(angle)*jitter,0,Math.sin(angle)*jitter);
        Vec3 reflected=along.m_82490_(.115).m_82549_(sideways)
            .m_82549_(normal.m_82490_(Math.min(.28,.145+incoming*.145)));
        // Give grazing floor hits a visible arc. A ceiling must reflect down.
        double y=normal.f_82480_<-.5 ? Math.min(-.12,reflected.f_82480_) :
            Math.max(.194+.085*rng.m_188500_(),reflected.f_82480_);
        // A direct hit absorbs more momentum than a hard wall. Keep the
        // vertical hop, but don't send the charge back out of blast range.
        double horizontal=hitEntity ? .18 : 1;
        Vec3 out=new Vec3(reflected.f_82479_*horizontal,y,reflected.f_82481_*horizontal);
        int base=ArmoryRules.ticks("mkap97","scatter_ticks")+rng.m_188503_(3);
        int fuse=APVolley.fuse(bullet,null,point,base);
        var impact=new Impact(bullet.m_19879_(),point,out,fuse,0);
        ((Carrier)bullet).rf2$setBounce(new APBounce(bullet,impact));
        DualPistols.NET.send(PacketDistributor.TRACKING_ENTITY.with(()->bullet),impact);
    }

    // Decompose the incoming velocity in the hit face's basis. The
    // normal and tangential impulses both lose energy; a flat floor
    // cannot manufacture speed when hit at a grazing angle.
    static Vec3 bank(Vec3 v,Vec3 n,double restitution) {
        double dot=Math.min(0,v.m_82526_(n));
        Vec3 out=v.m_82490_(.79).m_82546_(n.m_82490_((.79+restitution)*dot));
        // TaCZ scales initial speed globally. Bound the first hop independently
        // of that setting and leave low-speed, glancing contacts responsive.
        double y=out.f_82480_;
        double speed=v.m_82553_();
        double fast=Math.max(0,Math.min(1,(speed-1.05)/1.24));
        if(y>0)y+=fast*(.7*Math.tanh(y/.88)-y);
        double flat=Math.hypot(out.f_82479_,out.f_82481_);
        // Steeper first contacts spend more energy on the floor. Vary the
        // skip distance with pitch instead of giving every angle the same cap.
        double steep=Math.abs(v.f_82480_)/Math.max(.001,speed);
        double f=1-fast*(n.f_82480_>.9 ? .42+.27*steep : .45);
        if(flat*f>1.28)f=1.28/flat;
        if(n.f_82480_>.9 && y<.09) { y=0; f*=.78; }
        return new Vec3(out.f_82479_*f,y,out.f_82481_*f);
    }

    static Vec3 airStep(Vec3 v){return v.m_82490_(.978).m_82520_(0,-.065,0);}

    /** Nano GL only. A banked shot deals its usual blast, never a second kinetic hit. */
    public static boolean triggers(EntityKineticBullet bullet,Entity hit) {
        var target=EntityKineticBullet.MaybeMultipartEntity.of(hit).core();
        var owner=bullet.m_19749_();
        return target instanceof LivingEntity && !(target instanceof ArmorStand)
                && target!=owner && target.m_6084_() && !target.m_5833_() && !target.m_20147_()
                && !Combat.shieldBlast(owner,target);
    }

    // TaCZ's normal ray stops running after the first bounce. Check only the
    // remaining segment up to the next solid face, including a mob stepping
    // onto the shell between ticks. Use the segment, not last tick's velocity.
    private EntityHitResult bankTarget(ServerLevel level,EntityKineticBullet bullet,Vec3 end) {
        var owner=bullet.m_19749_();
        EntityHitResult nearest=null;
        double best=Double.POSITIVE_INFINITY;
        for(var part:level.m_6249_(bullet,new AABB(position,end).m_82400_(1),
                e->e.m_6087_() && !e.m_5833_() && e.m_6084_())){
            var core=EntityKineticBullet.MaybeMultipartEntity.of(part).core();
            if(!(core instanceof LivingEntity) || core==owner || !core.m_6084_()
                    || owner!=null && core.m_20365_(owner) || EntityUtil.isBulletDamageIgnored(part))continue;
            var box=HitboxHelper.getFixedBoundingBox(part,owner);
            Vec3 at;
            if(box.m_82390_(position)){
                // A moving shield can envelop a projectile. Let it leave instead
                // of reflecting it back into the same protected body each tick.
                if(!triggers(bullet,part) && velocity.m_82526_(position.m_82546_(box.m_82399_()))>=0)continue;
                at=position;
            }else at=box.m_82371_(position,end).orElse(null);
            if(at==null)continue;
            double distance=position.m_82557_(at);
            if(distance<best){
                best=distance;
                nearest=new EntityHitResult(part,at);
            }
        }
        return nearest;
    }

    private boolean bankStep(EntityKineticBullet bullet) {
        var level=bullet.m_9236_();
        boolean redirect=false;
        double remaining=1;
        for(int pass=0;pass<3 && remaining>.001;pass++) {
            Vec3 to=position.m_82549_(velocity.m_82490_(remaining));
            var hit=level.m_45547_(new ClipContext(position,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,bullet));
            boolean wall=hit.m_6662_()==HitResult.Type.BLOCK;
            var body=level instanceof ServerLevel server ? bankTarget(server,bullet,wall?hit.m_82450_():to) : null;
            if(body==null && !wall) {position=to;break;}
            Vec3 point=body==null ? hit.m_82450_() : body.m_82450_();
            if(body!=null && triggers(bullet,body.m_82443_())){
                position=point;
                velocity=Vec3.f_82478_;
                ticks=0;
                break;
            }
            if(body!=null)redirect=true;
            Vec3 n=body==null ? Vec3.m_82528_(hit.m_82434_().m_122436_()) : velocity.m_82541_().m_82490_(-1);
            remaining-=point.m_82546_(position).m_82553_()/Math.max(.0001,velocity.m_82553_());
            position=point.m_82549_(n.m_82490_(CLEARANCE));
            double energy=-velocity.m_82526_(n);
            velocity=bank(velocity,n,restitution);
            if(level instanceof ServerLevel server && energy>.19 && pass==0)
                FieldKit.play(server,position,FieldKit.SKIP,(float)Math.min(.75,.28+energy*.38),1.14f);
        }
        if(ticks>0){velocity=airStep(velocity);ticks--;}
        bullet.m_6034_(position.f_82479_,position.f_82480_,position.f_82481_);
        bullet.m_20256_(velocity);
        // Only a protected body can change the predicted path without ending
        // the shot. Resync once for that tick, keeping the remaining fuse.
        if(redirect && ticks>0)DualPistols.NET.send(PacketDistributor.TRACKING_ENTITY.with(()->bullet),
                new Impact(bullet.m_19879_(),position,velocity,ticks,restitution));
        return ticks==0;
    }

    /** Returns true once, on live impact or at the end of the contact fuse. */
    public boolean step(EntityKineticBullet bullet) {
        if (ticks<=0) return false;
        if (nano) return bankStep(bullet);
        var level=bullet.m_9236_();
        Vec3 to=position.m_82549_(velocity);
        var hit=level.m_45547_(new ClipContext(position,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,bullet));
        // The renderer draws a shell around the ray. When the centre
        // narrowly clears a slab or floor, its underside can already hit.
        if (hit.m_6662_()==HitResult.Type.MISS && velocity.f_82480_<0) {
            hit=level.m_45547_(new ClipContext(to,to.m_82520_(0,-CLEARANCE,0),
                    ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,bullet));
        }
        if (hit.m_6662_()==HitResult.Type.BLOCK) {
            Vec3 n=Vec3.m_82528_(hit.m_82434_().m_122436_());
            position=hit.m_82450_().m_82549_(n.m_82490_(CLEARANCE));
            double dot=velocity.m_82526_(n);
            velocity=velocity.m_82546_(n.m_82490_(dot)).m_82490_(.65)
                    .m_82549_(n.m_82490_(Math.max(0,-dot)*.45));
        } else {
            position=to;
            velocity=velocity.m_82490_(.962);
        }
        velocity=velocity.m_82520_(0,-.055,0);
        bullet.m_6034_(position.f_82479_,position.f_82480_,position.f_82481_);
        bullet.m_20256_(velocity);
        return --ticks==0;
    }
}
