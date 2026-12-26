package rf2.reticles;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import rf2.reticles.FieldKit.Kind;
import java.util.ArrayList;

/** Bounded, depth-tested client visuals. No new entities or extra packets. */
@Mod.EventBusSubscriber(modid=FieldKit.MOD,value=Dist.CLIENT)
public final class GrenadeLight {
    private record Pulse(Level world,Kind kind,Vec3 origin,double born) {}
    private static final ArrayList<Pulse> pulses=new ArrayList<>();
    private static final int EDGES=12;
    private static final double[] C=new double[EDGES+1],S=new double[EDGES+1];
    private static final Vec3 Y=new Vec3(0,1,0),X=new Vec3(1,0,0);
    static {
        for(int j=0;j<=EDGES;j++){
            C[j]=Math.cos(j*Math.PI*2/EDGES);S[j]=Math.sin(j*Math.PI*2/EDGES);
        }
    }
    static void pulse(Level world,Kind k,Vec3 p) {
        if(pulses.size()>=12)pulses.remove(0);
        pulses.add(new Pulse(world,k,p.m_82520_(0,.15,0),world.m_46467_()+Minecraft.m_91087_().m_91296_()*1.0));
    }
    @SubscribeEvent public static void exit(ClientPlayerNetworkEvent.LoggingOut e){pulses.clear();}
    private static void point(VertexConsumer v,Matrix4f m,Vec3 p,Vec3 u,double x,Vec3 w,double y,int color,float alpha){
        v.m_252986_(m,(float)(p.f_82479_+x*u.f_82479_+y*w.f_82479_),
                (float)(p.f_82480_+x*u.f_82480_+y*w.f_82480_),
                (float)(p.f_82481_+x*u.f_82481_+y*w.f_82481_))
                .m_85950_(((color>>16)&255)/255f,((color>>8)&255)/255f,(color&255)/255f,alpha).m_5752_();
    }
    private static void strip(VertexConsumer v,Matrix4f m,Vec3 a,Vec3 b,Vec3 side,double r,int color,float alpha,float tail){
        point(v,m,a,side,-r,X,0,color,alpha);point(v,m,a,side,r,X,0,color,alpha);
        point(v,m,b,side,r*.72,X,0,color,alpha*tail);point(v,m,b,side,-r*.72,X,0,color,alpha*tail);
    }
    private static void halo(VertexConsumer v,Matrix4f m,Vec3 p,Vec3 side,Vec3 up,double r,double h,int inner,int edge,float alpha){
        for(int j=0;j<EDGES;j++){
            point(v,m,p,side,0,up,0,inner,alpha);
            point(v,m,p,side,C[j]*r,up,S[j]*h,edge,0);
            point(v,m,p,side,C[j+1]*r,up,S[j+1]*h,edge,0);
            point(v,m,p,side,0,up,0,inner,alpha);
        }
    }
    static void trail(Grenade g,Vec3 relative,double limit,VertexConsumer v,Matrix4f m) {
        double d=relative.m_82553_();
        var motion=g.m_20184_();
        if(d<1 || d>72 || motion.m_82556_()<.024 || g.f_19797_<2)return;
        var normal=relative.m_82541_();
        var right=normal.m_82537_(Math.abs(normal.f_82480_)<.96?Y:X).m_82541_();
        var up=right.m_82537_(normal);
        var lateral=motion.m_82537_(normal).m_82541_();
        Kind k=g.kind();
        int color=k==Kind.FRAG?0x8eff34:k==Kind.FIRE?0xff6319:0x29caff;
        var head=new Vec3(0,.09,0);
        double r=Math.min(1,d*.28);
        double length=Math.min(3.2,Math.min(limit,d*.6)/motion.m_82553_());
        var end=head.m_82549_(motion.m_82490_(-length));
        strip(v,m,head,end,lateral,.135*r,color,.35f,0);
        strip(v,m,head,end,lateral,.067*r,color,.82f,0);
        halo(v,m,head,right,up,.315*r,.315*r,0xffffcf,color,.68f);
    }

    private static void discharge(VertexConsumer v,Matrix4f m,Vec3 center,Vec3 right,Vec3 up,float t,float alpha){
        double reach=.38+.71*RailRipples.smooth(t/3);
        halo(v,m,center,right,up,1.44*reach,.94*reach,0xcdbbff,0x5838ff,.78f*alpha);
        for(int i=0;i<7;i++){
            double dx=C[i*5%EDGES]*1.42,dz=S[i*5%EDGES]*1.34;
            double dy=.42+((i*11)%7)*.22;
            Vec3 last=center;
            for(int j=1;j<=7;j++){
                double u=j/7.0;
                int seed=(i+3*j+j*j+(int)(t*.7))%EDGES;
                double jitter=.105*(1-u*.38);
                Vec3 next=center.m_82520_((u*dx+C[seed]*jitter)*reach,
                        (u*dy+S[seed]*jitter)*reach,(u*dz+S[(seed+2)%EDGES]*jitter)*reach);
                // Face the camera in the culled lightning batch. Travel on
                // these arcs runs away from the origin, opposite the trail.
                Vec3 side=last.m_82537_(next.m_82546_(last)).m_82541_();
                strip(v,m,last,next,side,.054,0x8153ff,alpha*.53f,1);
                strip(v,m,last,next,side,.014,0xe3eaff,alpha,1);
                last=next;
            }
            halo(v,m,last,right,up,.15,.15,0xebeaff,0x432aff,alpha);
        }
    }
    // A small blue-white cage that collapses as the broken legs fall away.
    // This has no hit box and does not apply the grenade's disorientation effect.
    private static void shortCircuit(VertexConsumer out,Matrix4f mat,Vec3 p,Vec3 right,Vec3 up,float t,float alpha){
        double growth=RailRipples.smooth(t/3.5f);
        double fade=1-RailRipples.smooth((t-4.4f)/3.4f);
        double radius=(.17+.31*growth)*(.38+.62*fade);
        float live=alpha*(float)fade;
        halo(out,mat,p,right,up,.7,.46,0x797aff,0x2711ec,alpha*.59f);
        halo(out,mat,p,right,up,radius*1.36,radius*1.35,0x839bff,0x2210ea,live*.87f);
        halo(out,mat,p,right,up,radius*.67,radius*.58,0xe6ffff,0x3834ff,live);
        int frame=(int)(t*1.7f);
        for(int j=0;j<3;j++){
            Vec3 prev=null;
            for(int i=0;i<=EDGES;i++){
                int seed=(frame*7+j*3+i*i+5*i)%EDGES;
                int angle=(j*2+i+frame)%EDGES;
                double r=radius*(1+.19*C[seed]);
                double a=C[angle]*r,b=S[angle]*r,h=S[(seed+2)%EDGES]*r*.24;
                // Three planes cross the sphere. The paths meet their starting points.
                Vec3 next=switch(j){
                    case 0 -> p.m_82520_(a,h+.22*b,b);
                    case 1 -> p.m_82520_(h-.44*a,b,.86*a);
                    default -> p.m_82520_(.84*a,b,h+.47*a);
                };
                if(prev!=null){
                    Vec3 side=prev.m_82537_(next.m_82546_(prev)).m_82541_();
                    strip(out,mat,prev,next,side,.029,0x3521ef,live*.72f,1);
                    strip(out,mat,prev,next,side,.0075,0xc5deff,live*.92f,1);
                }
                prev=next;
            }
        }
        if(t>3){
            for(int j=0;j<7;j++){
                double r=.33+.032*t;
                var spark=p.m_82520_(C[(5*j)%EDGES]*r,.072*t*(.4+j%3*.35),S[(5*j)%EDGES]*r);
                halo(out,mat,spark,right,up,.061,.059,0xaac5ff,0x291dff,alpha);
            }
        }
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e) {
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || pulses.isEmpty())return;
        var mc=Minecraft.m_91087_();
        var world=mc.f_91073_;
        if(world==null){pulses.clear();return;}
        double time=world.m_46467_()+(double)e.getPartialTick();
        pulses.removeIf(p->p.world!=world || time-p.born>=12 || time-p.born< -1);
        if(pulses.isEmpty())return;
        var cam=e.getCamera().m_90583_();
        var buffers=mc.m_91269_().m_110104_();
        var type=RenderType.m_110502_();
        var mat=e.getPoseStack().m_85850_().m_252922_();
        var out=buffers.m_6299_(type);
        for(Pulse p:pulses){
            float t=(float)Math.max(0,time-p.born);
            Vec3 center=p.origin.m_82546_(cam);
            double d=center.m_82553_();
            if(d<.52 || d>80)continue;
            var normal=center.m_82541_();
            var right=normal.m_82537_(Math.abs(normal.f_82480_)<.95?Y:X).m_82541_();
            var up=right.m_82537_(normal);
            float alpha=(float)Math.min(1,d*.52)*(1-RailRipples.smooth((t-2)/10));
            if(p.kind==Kind.SPIDER)shortCircuit(out,mat,center,right,up,t,alpha);
            else if(p.kind==Kind.SHOCK)discharge(out,mat,center,right,up,t,alpha);
            else {
                alpha*=.42f+.58f*RailRipples.smooth((float)(d-1.5)/3f);
                boolean fire=p.kind==Kind.FIRE;
                double grow=.33+.67*RailRipples.smooth(t/4);
                double r=(fire?2.32:1.56)*grow;
                center=center.m_82520_(0,(fire?.52:.4)*grow,0);
                halo(out,mat,center,right,up,r*1.4,r*.74,0xffca65,0xe42805,alpha*.86f);
                if(fire) {
                    for(int i=0;i<6;i++){
                        var c=center.m_82520_(r*.56*C[i*2],t*.068+(i%3)*.13,r*.55*S[i*2]);
                        halo(out,mat,c,right,up,r*.49,r*.57,0xffff99,0xfa3303,alpha*.94f);
                    }
                } else halo(out,mat,center,right,up,r*.85,r*.86,0xffead4,0xf57830,alpha*.8f);
            }
        }
        buffers.m_109912_(type);
    }
}

