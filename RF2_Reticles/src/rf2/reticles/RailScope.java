package rf2.reticles;

import com.mojang.blaze3d.systems.RenderSystem;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.entity.IGunOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

@Mod.EventBusSubscriber(modid="rf2_reticles",value=Dist.CLIENT)
public final class RailScope {
    private static final ResourceLocation VISOR=art("scanner"), CHARGE=art("charge");
    private static double worldFov=70;
    private static ResourceLocation art(String name) {
        return new ResourceLocation("rf2_reticles","textures/rail/"+name+".png");
    }
    static boolean active(float partial) {
        var mc=Minecraft.m_91087_();
        var p=mc.f_91074_;
        if(p==null || !mc.f_91066_.m_92176_().m_90612_()) return false;
        var stack=p.m_21205_();
        var operator=IClientPlayerGunOperator.fromLocalPlayer(p);
        return stack.m_41720_() instanceof IGun gun && RailShot.GUN.equals(gun.getGunId(stack))
            && !operator.getDataHolder().clientReloadStarting
            && !IGunOperator.fromLivingEntity(p).getSynReloadState().getStateType().isReloading()
            && operator.getClientAimingProgress(partial)>.972f;
    }
    private static boolean life(LivingEntity e) {
        return e.m_6084_() && !e.m_5833_() && !(e instanceof ArmorStand);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void worldLens(ViewportEvent.ComputeFov e) {
        if(e.usedConfiguredFov()) worldFov=e.getFOV();
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void hands(RenderHandEvent e) { if(active(e.getPartialTick())) e.setCanceled(true); }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void vanillaSight(RenderGuiOverlayEvent.Pre e) {
        if(e.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id()) && active(e.getPartialTick())) e.setCanceled(true);
    }
    // Read the same interval as TaCZ. There is no separate timer to reset on
    // scope entry, so a hip-fired shot also leaves the correct charge reading.
    private static int chargeSegments() {
        var p=Minecraft.m_91087_().f_91074_;
        long left=IClientPlayerGunOperator.fromLocalPlayer(p).getClientShootCoolDown();
        if(left<=0)return left==0?9:0;
        var index=TimelessAPI.getCommonGunIndex(RailShot.GUN);
        var stack=p.m_21205_();
        if(index.isEmpty() || !(stack.m_41720_() instanceof IGun gun))return 0;
        long total=index.get().getGunData().getShootInterval(p,gun.getFireMode(stack),stack);
        if(total<=left)return 0;
        return (int)(9L*(total-left)/total);
    }

    private static void glass(GuiGraphics g,int w,int h) {
        var pose=g.m_280168_();
        float scale=Math.min(w/1740f,h/1080f);
        int hw=(int)Math.ceil(w/(2*scale)),hh=(int)Math.ceil(h/(2*scale));
        pose.m_85836_();
        try {
            pose.m_252880_(w*.5f,h*.5f,0);
            pose.m_85841_(scale,scale,1);
            int edge=0xdb020910;
            if(hw>960) {
                g.m_280509_(-hw,-hh,-960,hh,edge);
                g.m_280509_(960,-hh,hw,hh,edge);
            }
            if(hh>540) {
                g.m_280509_(-960,-hh,960,-540,edge);
                g.m_280509_(-960,540,960,hh,edge);
            }
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1,1,1,1);
            g.m_280411_(VISOR,-960,-540,1920,1080,0,0,1920,1080,1920,1080);
            int segments=chargeSegments();
            if(segments>0) {
                // Crop only in the gaps between the nine six-degree segments.
                int y=(int)Math.round(428*Math.sin(Math.toRadians(27-6*segments)));
                g.m_280411_(CHARGE,592,y,256,216-y,0,216+y,256,216-y,256,432);
            }
        } finally {
            pose.m_85849_();
        }
    }

    @SubscribeEvent
    public static void draw(RenderGuiEvent.Pre e) {
        if(!active(e.getPartialTick())) return;
        int w=e.getWindow().m_85445_(),h=e.getWindow().m_85446_();
        int vw=Math.min((int)(w*.86f),(int)(h*1.77f)),vh=Math.max(1,(int)(vw*.49f));
        int l=(w-vw)/2,t=(h-vh)/2;
        var g=e.getGuiGraphics();
        // Use the original blue filter across the entire lens, including the new curved rim.
        g.m_280509_(0,0,w,h,0xa333758d);
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
        var mc=Minecraft.m_91087_();
        var p=mc.f_91074_;
        var camera=mc.f_91063_.m_109153_();
        float focal=(float)(h*.5/Math.tan(Math.toRadians(worldFov*.5)));
        float partial=e.getPartialTick();
        float pixel=(float)(1/e.getWindow().m_85449_());
        float time=(p.f_19797_%28)+partial;
        RenderSystem.setShaderColor(1,1,1,1);
        RailBeam.drawLens(g,partial,focal,l,t,vw,vh,pixel);
        // Draw in screen coordinates again after the bezel. Echoes remain whole,
        // even where a ring meets a scale or a corner of the sight.
        glass(g,w,h);
        for(var target:mc.f_91073_.m_6443_(LivingEntity.class,p.m_20191_().m_82400_(RailShot.RANGE),RailScope::life)) {
            if(target==p)continue;
            Vec3 echo=RailShot.echoPosition(target,partial);
            if(!RailShot.inRange(p.m_20299_(partial),echo))continue;
            Vec3 delta=echo.m_82546_(camera.m_90583_());
            var ray=new Vector3f((float)delta.f_82479_,(float)delta.f_82480_,(float)delta.f_82481_);
            float depth=ray.dot(camera.m_253058_());
            if(depth<.1f)continue;
            float zoom=focal/depth;
            float x=w*.5f-ray.dot(camera.m_252775_())*zoom;
            float y=h*.5f-ray.dot(camera.m_253028_())*zoom;
            float radius=Math.min(vh*.108f,Math.max(2.8f*pixel,Math.max(h*.0033f,zoom*.226f)));
            float edge=radius+Math.max(1.25f*pixel,Math.min(3.2f*pixel,radius*.075f));
            if(x-edge<l || x+edge>l+vw || y-edge<t || y+edge>t+vh)continue;
            if(!RailOcclusion.hidden(mc.f_91073_,camera.m_90583_(),echo,target))continue;
            RailRipples.draw(g.m_280168_().m_85850_().m_252922_(),x,y,radius,pixel,time,target.m_19879_());
        }
        RenderSystem.setShaderColor(1,1,1,1);
        RenderSystem.disableBlend();
    }
}
