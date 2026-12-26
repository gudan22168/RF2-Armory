package rf2.reticles;

import com.mojang.blaze3d.systems.RenderSystem;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** A fixed-power sight. The floating marks follow panning, never move the aim ray
 * and never search the world for entities. Static artwork is built offline. */
@Mod.EventBusSubscriber(modid="rf2_reticles",value=Dist.CLIENT)
public final class SniperScope {
    private static final ResourceLocation ID=new ResourceLocation("rf2","sniper_rifle");
    private static final ResourceLocation GLASS=new ResourceLocation("rf2_reticles","textures/sniper/ruby.png");
    private static final ResourceLocation MARK=new ResourceLocation("rf2_reticles","textures/sniper/diamond.png");
    private static final ResourceLocation ROUNDS=new ResourceLocation("rf2_reticles","textures/sniper/rounds.png");
    private static float prev,pan,lastYaw;
    private static boolean watching;

    static boolean active(float tick) {
        var mc=Minecraft.m_91087_();
        var p=mc.f_91074_;
        if(p==null || mc.m_91288_()!=p || !mc.f_91066_.m_92176_().m_90612_()
                || !ID.equals(DualPistols.gunId(p.m_21205_()))) return false;
        var op=IClientPlayerGunOperator.fromLocalPlayer(p);
        return !op.getDataHolder().clientReloadStarting && op.getClientAimingProgress(tick)>.966f
             && !IGunOperator.fromLivingEntity(p).getSynReloadState().getStateType().isReloading();
    }
    @SubscribeEvent
    public static void update(TickEvent.ClientTickEvent e) {
        if(e.phase!=TickEvent.Phase.END)return;
        if(!active(1)) { watching=false; prev=pan=0; return; }
        float yaw=Minecraft.m_91087_().f_91074_.m_146908_();
        if(watching) {
            prev=pan;
            float drift=Mth.m_14177_(yaw-lastYaw);
            pan=Math.max(-95f,Math.min(95f,.76f*pan-26f*drift));
        }
        watching=true; lastYaw=yaw;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void hands(RenderHandEvent e) {
        if(active(e.getPartialTick()))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void hide(RenderGuiOverlayEvent.Pre e) {
        if(e.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id()) && active(e.getPartialTick()))e.setCanceled(true);
    }
    @SubscribeEvent
    public static void lens(RenderGuiEvent.Pre e) {
        if(!active(e.getPartialTick()))return;
        var g=e.getGuiGraphics();
        int w=e.getWindow().m_85445_(),h=e.getWindow().m_85446_();
        var pose=g.m_280168_();
        pose.m_85836_();
        try {
            float scale=Math.min(w/1660f,h/1080f);
            int hw=(int)Math.ceil(w/(2*scale)),hh=(int)Math.ceil(h/(2*scale));
            pose.m_252880_(w*.5f,h*.5f,0);
            pose.m_85841_(scale,scale,1);
            int edge=0xdf0b080d;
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
            g.m_280411_(GLASS,-960,-540,1920,1080,0,0,1920,1080,1920,1080);
            var stack=Minecraft.m_91087_().f_91074_.m_21205_();
            int n=Math.max(0,Math.min(6,((IGun)stack.m_41720_()).getCurrentAmmoCount(stack)));
            g.m_280411_(ROUNDS,-489,-134,128,32,0,32*n,128,32,128,224);
            float shift=prev+(pan-prev)*e.getPartialTick();
            pose.m_252880_(shift,0,0);
            g.m_280411_(MARK,-52,-32,104,64,0,0,104,64,104,64);
        } finally {
            pose.m_85849_();
            RenderSystem.setShaderColor(1,1,1,1);
            RenderSystem.disableBlend();
        }
    }
}
