package rf2.reticles;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.event.common.GunShootEvent;
import com.tacz.guns.api.event.common.GunFireEvent;
import com.tacz.guns.api.item.IGun;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.LogicalSide;
import com.tacz.guns.client.renderer.item.GunItemRendererWrapper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import java.util.ArrayList;

@Mod.EventBusSubscriber(modid="rf2_reticles",value=Dist.CLIENT)
public final class RailBeam {
    private record Flash(Vec3 start,Vec3 end,double born,float delay,boolean scoped,boolean remote,int lead,RailMuzzle muzzle) {}
    private record Launch(ClientLevel world,Vec3 muzzle,Vec3 aim,double tick,boolean scoped) {}
    private static Launch launch;
    private static Flash ignition;
    private static final int LIFE=14,REMOTE_LIFE=16;
    private static final ArrayList<Flash> flashes=new ArrayList<>();
    private static ClientLevel scene;
    // Capture the level pass before the entity renderer adds its own
    // transforms. This also handles free cameras, roll and front view.
    private static final Matrix4f inverseView=new Matrix4f();
    private static Vec3 cameraOrigin;
    private static float partialTick;
    private static boolean inverted;

    public static void align(PoseStack pose,BedrockGunModel model,LivingEntity holder) {
        if(cameraOrigin==null || holder.m_9236_()!=scene)return;
        if(!inverted){inverseView.invert();inverted=true;}
        RailMuzzle active=null;
        for(int i=flashes.size()-1;i>=0;i--) {
            var muzzle=flashes.get(i).muzzle;
            if(muzzle!=null && muzzle.shooter==holder){active=muzzle;break;}
        }
        RailMuzzle.align(pose,model,holder,inverseView,cameraOrigin,partialTick,active);
    }

    private static double clock(Minecraft mc) {
        return mc.f_91073_.m_46467_()+(double)mc.m_91296_();
    }

    // TaCZ updates muzzleRenderOffset every frame, including during the kick.
    // Capture a copy before recoil. Never sample the moving barrel on packet arrival.
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onTrigger(GunShootEvent e) {
        if(e.getLogicalSide()!=LogicalSide.CLIENT)return;
        var mc=Minecraft.m_91087_();
        if(mc.f_91073_==null || mc.f_91074_==null || e.getShooter()!=mc.f_91074_)return;
        var stack=e.getGunItemStack();
        if(!(stack.m_41720_() instanceof IGun gun) || !RailShot.GUN.equals(gun.getGunId(stack)))return;
        launch=null;ignition=null;
        // The TaCZ shoot packet has no rotation. Flush the actual player angles
        // first, even if the next vanilla movement update is still a tick away.
        var player=mc.f_91074_;
        if(mc.m_91288_()==player) {
            player.f_108617_.m_104955_(new ServerboundMovePlayerPacket.Rot(
                player.m_146908_(),player.m_146909_(),player.m_20096_()));
        }
        if(!mc.f_91066_.m_92176_().m_90612_())return;
        var cam=mc.f_91063_.m_109153_();
        // Camera axes still describe the preceding render when the player turns
        // and shoots in the same tick. Use the same live angles as TaCZ.
        Vec3 forward=mc.f_91074_.m_20154_();
        double yaw=Math.toRadians(mc.f_91074_.m_146908_());
        Vec3 right=new Vec3(-Math.cos(yaw),0,-Math.sin(yaw));
        Vec3 up=right.m_82537_(forward);
        Vec3 aim=cam.m_90583_().m_82549_(forward.m_82490_(RailShot.RANGE));
        boolean scoped=IClientPlayerGunOperator.fromLocalPlayer(mc.f_91074_).getClientAimingProgress(1)>.83f;
        var v=GunItemRendererWrapper.muzzleRenderOffset;
        Vec3 anchor=null;
        if(scoped) {
            // The visor hides the hand renderer, so its muzzle offset is stale.
            // The bore is below the optical axis, even in a perfectly steady aim.
            anchor=cam.m_90583_().m_82549_(forward.m_82490_(.96)).m_82549_(up.m_82490_(-.215));
        } else if(v!=null && v.isFinite() && v.z<-.08f && v.lengthSquared()<16) {
            anchor=cam.m_90583_().m_82549_(right.m_82490_(v.x))
                .m_82549_(up.m_82490_(v.y)).m_82549_(forward.m_82490_(-v.z));
        }
        launch=new Launch(mc.f_91073_,anchor,aim,clock(mc),scoped);
    }

    // TaCZ posts this just before it starts the local shoot animation. A short
    // near-field flash fills the interval before the server's single authoritative ray.
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onFire(GunFireEvent e) {
        if(e.getLogicalSide()!=LogicalSide.CLIENT || launch==null || launch.muzzle==null)return;
        var mc=Minecraft.m_91087_();
        if(mc.f_91073_!=launch.world || e.getShooter()!=mc.f_91074_ || ignition!=null)return;
        var stack=e.getGunItemStack();
        if(!(stack.m_41720_() instanceof IGun gun) || !RailShot.GUN.equals(gun.getGunId(stack)))return;
        double now=clock(mc);
        if(now-launch.tick>4 || !mc.f_91066_.m_92176_().m_90612_())return;
        launch=new Launch(launch.world,launch.muzzle,launch.aim,now,launch.scoped);
        ignition=new Flash(launch.muzzle,launch.aim,now,0,launch.scoped,false,1,null);
    }

    private static void sceneChanged(ClientLevel world) {
        flashes.clear();cameraOrigin=null;
        scene=world;
        if(launch!=null && launch.world!=world){launch=null;ignition=null;}
    }

    @SubscribeEvent
    public static void logout(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) {
        sceneChanged(null);
    }

    static void receive(RailShot shot) {
        var mc=Minecraft.m_91087_();
        if(mc.f_91073_==null || mc.f_91074_==null)return;
        if(scene!=mc.f_91073_)sceneChanged(mc.f_91073_);
        var shooter=scene.m_6815_(shot.shooter());
        var forward=shot.end().m_82546_(shot.start()).m_82541_();
        var right=forward.m_82537_(Math.abs(forward.f_82480_)>.999 ? new Vec3(0,0,1):new Vec3(0,1,0)).m_82541_();
        var up=right.m_82537_(forward);
        int side=shooter instanceof LivingEntity living && living.m_5737_()==HumanoidArm.LEFT ? -1:1;
        // Used only if the shooter or the gun is not drawn on this client.
        Vec3 start=shot.start().m_82549_(forward.m_82490_(.85)).m_82549_(right.m_82490_(side*.24))
            .m_82549_(up.m_82490_(-.19));
        boolean local=shooter==mc.f_91074_;
        boolean first=local && mc.f_91066_.m_92176_().m_90612_();
        boolean lit=local && ignition!=null && ignition.scoped;
        if(local)ignition=null;
        double now=clock(mc);
        double born=now;
        boolean scoped=false;
        float delay=0;
        if(first) {
            Launch sample=launch;launch=null;
            if(sample!=null && sample.world==scene && now-sample.tick>=-.5 && now-sample.tick<24) {
                delay=(float)Math.max(0,Math.min(4,now-sample.tick));
                scoped=sample.scoped;
                if(sample.muzzle!=null && sample.muzzle.m_82557_(shot.start())<9)start=sample.muzzle;
                // Replace prediction on the same timeline, including late acknowledgements.
                if(scoped && lit) { born=sample.tick; delay=0; }
                else if(scoped && now-sample.tick>=LIFE)return;
            } else delay=2;
        }
        if(flashes.size()>=64)flashes.remove(0);
        RailMuzzle muzzle=!first && shooter instanceof LivingEntity actor ? new RailMuzzle(actor,shot,born,local?LIFE:REMOTE_LIFE) : null;
        flashes.add(new Flash(start,shot.end(),born,delay,scoped,!local,shot.lead(),muzzle));
    }

    // Only the local scoped shot is composited above the blue tint. Other
    // players' effects remain ordinary depth-tested trails in the world.
    static void drawLens(net.minecraft.client.gui.GuiGraphics g,float partial,float focal,
                         int left,int top,int width,int height,float pixel) {
        var mc=Minecraft.m_91087_();
        if(scene!=mc.f_91073_ || scene==null || mc.f_91066_.f_92062_)return;
        Flash shot=ignition;
        if(shot==null || !shot.scoped) {
            int last=flashes.size()-1;
            while(last>=0 && !flashes.get(last).scoped)last--;
            if(last<0)return;
            shot=flashes.get(last);
        }
        float age=(float)(scene.m_46467_()+(double)partial-shot.born);
        if(age<0 || age>=LIFE)return;
        RailLensBeam.draw(g,shot.start,shot.end,age/LIFE,focal,left,top,width,height,pixel);
    }

    // First-person trails retract on the line recorded before recoil.
    static double tail(float elapsed) {
        // Interpolate perceived length. A fixed world-space cut removes most
        // of the visible beam in the first metre when seen from the muzzle.
        double t=RailRipples.smooth((elapsed-5.5f)/(LIFE-5.5f));
        return .014*t/(1.024-t);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if(e.getStage()==RenderLevelStageEvent.Stage.AFTER_SKY ||
           (cameraOrigin==null && e.getStage()==RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS)) {
            var level=Minecraft.m_91087_().f_91073_;
            if(scene!=level)sceneChanged(level);
            inverseView.set(e.getPoseStack().m_85850_().m_252922_());
            inverted=false;
            cameraOrigin=e.getCamera().m_90583_();
            partialTick=e.getPartialTick();
        }
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        cameraOrigin=null;
        var mc=Minecraft.m_91087_();
        if(scene!=mc.f_91073_)sceneChanged(mc.f_91073_);
        if(scene==null || (flashes.isEmpty() && ignition==null))return;
        double now=scene.m_46467_()+(double)e.getPartialTick();
        flashes.removeIf(f->now-f.born>=(f.remote?REMOTE_LIFE:LIFE));
        if(ignition!=null && (now-ignition.born>=(ignition.scoped?LIFE:2.4) || !mc.f_91066_.m_92176_().m_90612_()))ignition=null;
        if(flashes.isEmpty() && ignition==null)return;
        var camera=e.getCamera().m_90583_();
        var pose=e.getPoseStack().m_85850_().m_252922_();
        var buffers=mc.m_91269_().m_110104_();
        var type=RenderType.m_110502_();
        var out=buffers.m_6299_(type);
        for(int i=ignition==null ? 0:-1;i<flashes.size();i++) {
            var flash=i<0?ignition:flashes.get(i);
            if(flash.scoped && !mc.f_91066_.f_92062_ && RailScope.active(e.getPartialTick()))continue;
            float age=(float)Math.max(0,now-flash.born);
            float fade=flash.remote ? 1-RailRipples.smooth((age-6f)/(REMOTE_LIFE-6f))
                    :1-RailRipples.smooth((age-5f)/(LIFE-5f));
            Vec3 socket=flash.muzzle==null ? null : flash.muzzle.sample();
            Vec3 start=socket!=null ? socket : flash.start;
            Vec3 a=start.m_82546_(camera),b=flash.end.m_82546_(camera);
            Vec3 span=b.m_82546_(a);
            // A visible third-person trail fades at its source. Retracting its
            // near end would leave a bright gap in front of a stationary gun.
            if(!flash.remote && socket==null)a=a.m_82549_(span.m_82490_(tail(age+flash.delay)));
            if(i<0) {
                // Under four blocks of visible light and no collision or damage prediction.
                b=flash.start.m_82546_(camera).m_82549_(span.m_82490_(.05));
                fade*=1-RailRipples.smooth((age-1.1f)/1.3f);
            }
            Vec3 dir=span.m_82541_();
            Vec3 side=dir.m_82537_(Math.abs(dir.f_82480_)>.95 ? new Vec3(1,0,0):new Vec3(0,1,0)).m_82541_();
            Vec3 up=dir.m_82537_(side);
            if(flash.remote) {
                // Work in world space. A close pass needs a luminous end
                // face even if its axis is parallel to the viewing direction.
                double distance=-a.m_82526_(dir);
                double miss=a.m_82549_(dir.m_82490_(distance)).m_82553_();
                boolean near=distance>1.2 && distance<span.m_82553_()+.6 && miss<2.55;
                if(near) {
                    double f=Math.min(1,age/flash.lead);
                    // Travel rapidly out of the barrel, then cross the last
                    // few metres at a readable angular speed near the viewer.
                    double remaining=1-f;
                    double front=Math.max(.15,Math.min(span.m_82553_(),(distance-.43)*(1-.82*remaining*remaining*remaining)));
                    Vec3 center=a.m_82549_(dir.m_82490_(front));
                    if(f<1)b=center;
                    else if(miss<.245)b=a.m_82549_(dir.m_82490_(Math.max(.08,distance-.62)));
                    if(age<6) {
                        double lens=Math.max(.052,Math.min(.34,center.m_82553_()*.019));
                        float alpha=1-RailRipples.smooth((age-2.4f)/3.6f);
                        flare(out,pose,center,side,up,lens,alpha);
                    }
                }
                if(age>11 && socket==null)a=a.m_82549_(b.m_82546_(a).m_82490_(.12*RailRipples.smooth((age-11)/5)));
            }
            // A quick zoom-out can expose this segment at high magnification.
            double scale=flash.scoped && mc.f_91066_.m_92176_().m_90612_() ? .22 : 1;
            if(flash.remote) {
                scale*=1.17;
                tube(out,pose,a,b,side,up,.172,.24f,.38f,.98f,.13f*fade);
            }
            tube(out,pose,a,b,side,up,.094*scale,.30f,.31f,1,.34f*fade);
            tube(out,pose,a,b,side,up,.047*scale,.25f,.74f,1,.79f*fade);
            tube(out,pose,a,b,side,up,.018*scale,.91f,1,1,fade);
        }
        buffers.m_109912_(type);
    }

    private static void flare(VertexConsumer out,Matrix4f pose,Vec3 center,Vec3 side,Vec3 up,double radius,float a) {
        for(int i=0;i<3;i++){
            double w=radius*(i==0?2.45:i==1?1.15:.39);
            Vec3 s=side.m_82490_(w),u=up.m_82490_(w);
            float alpha=a*(i==0?.21f:i==1?.72f:1);
            float r=i==2?.94f:.28f,g=i==0?.5f:i==1?.86f:1;
            vertex(out,pose,center.m_82549_(u),r,g,1,alpha);
            vertex(out,pose,center.m_82546_(s),r,g,1,alpha);
            vertex(out,pose,center.m_82546_(u),r,g,1,alpha);
            vertex(out,pose,center.m_82549_(s),r,g,1,alpha);
        }
    }
    private static void tube(VertexConsumer out,Matrix4f pose,Vec3 a,Vec3 b,Vec3 side,Vec3 up,
                             double radius,float r,float g,float blue,float alpha) {
        Vec3 s=side.m_82490_(radius),u=up.m_82490_(radius);
        Vec3[] ring={s,u,s.m_82490_(-1),u.m_82490_(-1)};
        for(int i=0;i<4;i++) {
            Vec3 p=ring[i],q=ring[(i+1)%4];
            vertex(out,pose,a.m_82549_(p),r,g,blue,alpha);
            vertex(out,pose,a.m_82549_(q),r,g,blue,alpha);
            vertex(out,pose,b.m_82549_(q),r,g,blue,alpha);
            vertex(out,pose,b.m_82549_(p),r,g,blue,alpha);
        }
    }
    private static void vertex(VertexConsumer out,Matrix4f pose,Vec3 v,float r,float g,float b,float a) {
        out.m_252986_(pose,(float)v.f_82479_,(float)v.f_82480_,(float)v.f_82481_).m_85950_(r,g,b,a).m_5752_();
    }
}
