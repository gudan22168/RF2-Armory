package rf2.reticles;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import com.tacz.guns.api.event.common.GunShootEvent;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.renderer.item.GunItemRendererWrapper;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

/** Shift only the first few metres of the local visual path from the
 * server's eye ray to the muzzle as it was before the weapon kicked. */
@Mod.EventBusSubscriber(modid="rf2_reticles",value=Dist.CLIENT)
public final class APTrail {
    private static Vec3 muzzle = Vec3.f_82478_;
    private static long firedAt;
    private static ResourceLocation firedGun;
    private static final int STEPS=12;
    private static final double[] UNIT_X=new double[STEPS+1], UNIT_Y=new double[STEPS+1];
    private static final float[] RADII={0,.046f,.09f,.163f}, INTENSITY={1,.94f,.33f,0};
    static {
        for(int i=0;i<=STEPS;i++) {
            double a=i*Math.PI*2/STEPS;
            UNIT_X[i]=Math.cos(a); UNIT_Y[i]=Math.sin(a);
        }
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void remember(GunShootEvent e) {
        if (e.getLogicalSide()!=LogicalSide.CLIENT) return;
        var mc=Minecraft.m_91087_();
        var player=mc.f_91074_;
        if (player==null || mc.f_91073_==null || e.getShooter()!=player) return;
        var stack=e.getGunItemStack();
        if (!(stack.m_41720_() instanceof IGun gun))return;
        var id=gun.getGunId(stack);
        if(!APFuse.GUN.equals(id)&&!APFuse.NANO.equals(id))return;
        firedGun=id;
        muzzle=Vec3.f_82478_;
        if (!mc.f_91066_.m_92176_().m_90612_()) return;
        var v=GunItemRendererWrapper.muzzleRenderOffset;
        if (v==null || !v.isFinite() || v.z>=-.1 || v.lengthSquared()>16) return;
        double yaw=Math.toRadians(player.m_146908_());
        Vec3 right=new Vec3(-Math.cos(yaw),0,-Math.sin(yaw));
        Vec3 forward=player.m_20154_();
        muzzle=right.m_82490_(v.x).m_82549_(right.m_82537_(forward).m_82490_(v.y))
                .m_82549_(forward.m_82490_(-v.z));
        firedAt=mc.f_91073_.m_46467_();
    }

    private static double fade(double travel) {
        double t=Math.max(0,1-travel/9);
        return t*t;
    }

    public static void receive(APBounce.Impact impact) {
        var level=Minecraft.m_91087_().f_91073_;
        if (level!=null && level.m_6815_(impact.id()) instanceof EntityKineticBullet b
                && (APFuse.GUN.equals(b.getGunId()) || APFuse.NANO.equals(b.getGunId()))) {
            ((APBounce.Carrier)b).rf2$setBounce(new APBounce(b,impact));
        }
    }

    private static void vertex(VertexConsumer out,Matrix4f matrix,Vec3 at,Vec3 across,Vec3 up,
                               double x,double y,float alpha) {
        float px=(float)(at.f_82479_+across.f_82479_*x+up.f_82479_*y);
        float py=(float)(at.f_82480_+across.f_82480_*x+up.f_82480_*y);
        float pz=(float)(at.f_82481_+across.f_82481_*x+up.f_82481_*y);
        out.m_252986_(matrix,px,py,pz).m_85950_(.965f,1,1,alpha).m_5752_();
    }

    /** White core, soft edge and a tail aligned to current motion. The
     * three-tick residual particles mark the actual turn at each impact.
     * Use the existing batch and world depth, without a screen-space glow. */
    public static void nano(EntityKineticBullet b,float partial,PoseStack pose,MultiBufferSource buffers) {
        var mc=Minecraft.m_91087_();
        Vec3 eye=mc.f_91063_.m_109153_().m_90583_();
        Vec3 pos=b.m_20318_(partial).m_82546_(eye);
        double d=pos.m_82553_();
        if(d<.48 || d>100)return;
        boolean bank=((APBounce.Carrier)b).rf2$bouncing();
        long age=b.m_9236_().m_46467_()-firedAt;
        boolean local=!bank && APFuse.NANO.equals(firedGun) && b.m_19749_()==mc.f_91074_
                && mc.f_91066_.m_92176_().m_90612_() && age>=0 && age<10;
        Vec3 start=local?muzzle:Vec3.f_82478_;
        Vec3 shift=start.m_82490_(fade(d));
        Vec3 tip=pos.m_82549_(shift);
        double distance=tip.m_82553_();
        if(distance<.95)return;
        Vec3 normal=tip.m_82541_();
        Vec3 right=normal.m_82537_(Math.abs(normal.f_82480_)<.96?new Vec3(0,1,0):new Vec3(1,0,0)).m_82541_();
        Vec3 up=right.m_82537_(normal);
        var out=buffers.m_6299_(RenderType.m_110502_());
        var matrix=pose.m_85850_().m_252922_();
        double scale=Math.min(1,distance*.24);
        for(int ring=0;ring<3;ring++) for(int i=0;i<STEPS;i++) for(int k=0;k<4;k++) {
            int corner=k^(k>>1);
            int j=ring+(corner&1), a=i+(corner>>1);
            double radius=RADII[j]*scale;
            vertex(out,matrix,shift,right,up,UNIT_X[a]*radius,UNIT_Y[a]*radius,INTENSITY[j]);
        }
        Vec3 v=b.m_20184_();
        double length=Math.min(bank?1.71:2.25,Math.min(v.m_82553_()*1.72,d*.73));
        if(length<.058)return;
        Vec3 tail=v.m_82541_().m_82490_(-length).m_82549_(start.m_82490_(fade(d-length))).m_82546_(shift);
        Vec3 side=tail.m_82537_(normal).m_82541_();
        for(int row=0;row<4;row++)for(int k=0;k<4;k++) {
            int corner=k^(k>>1);
            float u=corner&1, w=(row+(corner>>1))*.5f-1;
            float alpha=.83f*(1-u)*(1-Math.abs(w));
            vertex(out,matrix,shift,side,tail,w*scale*(.092-.044*u),u,alpha);
        }
    }

    public static boolean begin(EntityKineticBullet b,float partial,PoseStack pose,MultiBufferSource buffers) {
        var mc=Minecraft.m_91087_();
        Vec3 eye=mc.f_91063_.m_109153_().m_90583_();
        Vec3 pos=b.m_20318_(partial).m_82546_(eye);
        double distance=pos.m_82553_();
        long age=b.m_9236_().m_46467_()-firedAt;
        boolean rebound=((APBounce.Carrier)b).rf2$bouncing();
        boolean local=!rebound && APFuse.GUN.equals(firedGun) && b.m_19749_()==mc.f_91074_ && mc.f_91066_.m_92176_().m_90612_() && age>=0 && age<10;
        Vec3 start=local?muzzle:Vec3.f_82478_;
        Vec3 shift=start.m_82490_(fade(distance));
        Vec3 tip=pos.m_82549_(shift);
        if (tip.m_82553_()<1.03) return false;
        pose.m_85836_();
        pose.m_85837_(shift.f_82479_,shift.f_82480_,shift.f_82481_);
        double length=rebound?Math.min(.6,b.m_20184_().m_82553_()*1.7):(local?Math.min(distance,2.55):1.65);
        if (length<.05) return true;
        Vec3 tail=b.m_20184_().m_82541_().m_82490_(-length)
            .m_82549_(start.m_82490_(fade(distance-length))).m_82546_(shift);
        Vec3 side=tail.m_82537_(tip).m_82541_();
        var out=buffers.m_6299_(RenderType.m_110502_());
        var matrix=pose.m_85850_().m_252922_();
        // Face the camera, fade across the ribbon as well as along it,
        // and never extend the trail behind the muzzle.
        for(int row=0;row<6;row++) for(int k=0;k<4;k++) {
            int corner=k^(k>>1);
            float u=corner&1,v=(row+(corner>>1))/3f-1;
            float core=1-Math.abs(v);
            Vec3 p=tail.m_82490_(u).m_82549_(side.m_82490_(v*(.177-.111*u)));
            out.m_252986_(matrix,(float)p.f_82479_,(float)p.f_82480_,(float)p.f_82481_)
                .m_85950_(.24f+.48f*core,1,.41f+.19f*core,.68f*core*core*(1-u)).m_5752_();
        }
        return true;
    }
}
