package rf2.reticles;

import com.mojang.blaze3d.systems.RenderSystem;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;
import org.joml.Vector3f;

@Mod.EventBusSubscriber(modid="rf2_reticles",value=Dist.CLIENT)
public final class PrecisionScope {
    public static final ResourceLocation ID=new ResourceLocation("rf2","precision_rifle");
    private static final ResourceLocation GLASS=art("glass"), POINTER=art("needle"), MARKER=art("marker");
    private static final ResourceLocation[] DIAL=new ResourceLocation[9];
    static {
        for(int i=0;i<DIAL.length;i++)DIAL[i]=art("zoom"+i);
    }
    private static int stops=0;
    private static double wheel=0, worldFov=70;
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void field(ViewportEvent.ComputeFov e) {
        if(e.usedConfiguredFov())worldFov=e.getFOV();
    }
    private static LivingEntity contact;
    private static boolean showScaleMarkers;
    private static ResourceLocation art(String name) {
        return new ResourceLocation("rf2_reticles","textures/quill/quill_"+name+".png");
    }
    public static float zoom() { return 2f+.5f*stops; }

    private static boolean held() {
        var mc=Minecraft.m_91087_();
        if(mc.f_91074_==null || mc.m_91288_()!=mc.f_91074_ || !mc.f_91066_.m_92176_().m_90612_())return false;
        var stack=mc.f_91074_.m_21205_();
        return stack.m_41720_() instanceof IGun gun && ID.equals(gun.getGunId(stack));
    }
    static boolean active(float tick) {
        if(!held())return false;
        var player=Minecraft.m_91087_().f_91074_;
        var op=IClientPlayerGunOperator.fromLocalPlayer(player);
        return !op.getDataHolder().clientReloadStarting
             && !IGunOperator.fromLivingEntity(player).getSynReloadState().getStateType().isReloading()
             && op.getClientAimingProgress(tick)>.966f;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void scroll(InputEvent.MouseScrollingEvent e) {
        if(Minecraft.m_91087_().f_91080_!=null || !active(1))return;
        e.setCanceled(true);
        wheel+=e.getScrollDelta();
        int steps=(int)wheel;
        wheel-=steps;
        stops=Math.max(0,Math.min(8,stops+steps));
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void hands(RenderHandEvent e) {
        if(active(e.getPartialTick()))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void vanilla(RenderGuiOverlayEvent.Pre e) {
        if(e.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id()) && active(e.getPartialTick()))e.setCanceled(true);
    }
    private static boolean enemy(Player player, LivingEntity other) {
        return other!=player && other.m_6084_() && !other.m_5833_() && !other.m_20145_()
            && (other instanceof Enemy || (other instanceof Player rival && !rival.m_7500_()))
            && !player.m_7307_(other);
    }
    // All three weights are in degrees at 2x. Narrow the margins at higher
    // magnification so the same small screen movement changes the bearing.
    private static final float COVER_COST=3f, KEEP_BONUS=.8f, RANGE_COST=.004f;
    private static final double SENSOR_RANGE = 64;

    // The optic has its own cap. Respect shorter flight limits if the gun
    // pack is rebalanced, without changing the lifetime or damage of a shot.
    private static double range() {
        var index = TimelessAPI.getCommonGunIndex(ID);
        if (index.isEmpty()) return 0;
        var bullet = index.get().getGunData().getBulletData();
        int ticks = Math.max(1, (int)(bullet.getLifeSecond() * 20) - 1);
        double drag = Math.max(0, Math.min(1, bullet.getFriction()));
        double travel = drag == 0 ? ticks : (1 - Math.pow(1 - drag, ticks)) / drag;
        return Math.min(SENSOR_RANGE, bullet.getSpeed() / 20.0 * travel);
    }

    @SubscribeEvent
    public static void acquire(TickEvent.ClientTickEvent e) {
        if(e.phase!=TickEvent.Phase.END)return;
        if(!held()) {contact=null;stops=0;wheel=0;return;}
        if(!active(1)) {contact=null;wheel=0;return;}
        var mc=Minecraft.m_91087_();
        var p=mc.f_91074_;
        var view=mc.f_91063_.m_109153_();
        LivingEntity best=null;
        boolean visible=false;
        double range=range();
        float lowest=Float.POSITIVE_INFINITY, margin=2f/zoom();
        for(var target:mc.f_91073_.m_6443_(LivingEntity.class,p.m_20191_().m_82400_(range),t->enemy(p,t))) {
            var delta=target.m_20318_(1).m_82520_(0,target.m_20206_()*.65,0).m_82546_(view.m_90583_());
            var ray=new Vector3f((float)delta.f_82479_,(float)delta.f_82480_,(float)delta.f_82481_);
            float d=ray.length();
            if(d>range || d<.08f)continue;
            float aim=ray.dot(view.m_253058_())/d;
            if(aim<=.70f)continue;
            float error=(float)Math.toDegrees(Math.acos(Math.min(1f,aim)));
            float cost=error+margin*(RANGE_COST*d-(contact==target?KEEP_BONUS:0));
            // A clear path is the best possible case. Avoid unnecessary block traces.
            if(cost>=lowest)continue;
            double cover=PrecisionCover.measure(p,target);
            if(cover>PrecisionCover.LIMIT)continue;
            boolean clear=cover==0;
            if(!clear)cost+=margin*COVER_COST;
            if(cost<lowest) {
                best=target;
                visible=clear;
                lowest=cost;
            }
        }
        contact=best;
        showScaleMarkers=visible;
    }

    private static void sprite(GuiGraphics g,ResourceLocation t,int x,int y,int w,int h) {
        g.m_280411_(t,x,y,w,h,0,0,w,h,w,h);
    }

    private static void bearing(GuiGraphics g,float partial,float height) {
        var target=contact;
        var mc=Minecraft.m_91087_();
        if(target==null || !enemy(mc.f_91074_,target))return;
        var camera=mc.f_91063_.m_109153_();
        var d=target.m_20318_(partial).m_82520_(0,target.m_20206_()*.65,0).m_82546_(camera.m_90583_());
        var ray=new Vector3f((float)d.f_82479_,(float)d.f_82480_,(float)d.f_82481_);
        float z=ray.dot(camera.m_253058_());
        if(z<.1f)return;
        float x=-ray.dot(camera.m_252775_())/z,y=-ray.dot(camera.m_253028_())/z;
        float r=(float)Math.hypot(x,y);
        if(r<.005f)return;
        var pose=g.m_280168_();
        pose.m_85836_();
        pose.m_252781_(new Quaternionf().rotationZ((float)Math.atan2(y,x)));
        RenderSystem.setShaderColor(1,1,1,Math.min(1,(r-.005f)*95));
        sprite(g,POINTER,-192,-48,384,96);
        pose.m_85849_();
        if(!showScaleMarkers)return;
        // Project visible contacts onto the four scales. The overlay uses a
        // single design scale for both axes, including on ultrawide displays.
        double focal=height*.5/Math.tan(Math.toRadians(worldFov*.5));
        int dx=(int)Math.round(Math.max(-352,Math.min(352,x*focal)));
        int dy=(int)Math.round(Math.max(-192,Math.min(192,y*focal)));
        for(int sign:new int[]{1,-1}){
            pose.m_85836_();
            pose.m_85841_(sign,sign,1);
            sprite(g,MARKER,sign*dx-16,-266,32,48);
            pose.m_252781_(new Quaternionf().rotationZ((float)Math.PI*.5f));
            sprite(g,MARKER,sign*dy-16,-424,32,48);
            pose.m_85849_();
        }
    }

    @SubscribeEvent
    public static void draw(RenderGuiEvent.Pre e) {
        if(!active(e.getPartialTick()))return;
        var g=e.getGuiGraphics();
        int w=e.getWindow().m_85445_(),h=e.getWindow().m_85446_();
        var pose=g.m_280168_();
        pose.m_85836_();
        try {
            float scale=Math.min(w/1740f,h/1080f);
            int hw=(int)Math.ceil(w/(2*scale)),hh=(int)Math.ceil(h/(2*scale));
            pose.m_252880_(w*.5f,h*.5f,0);
            pose.m_85841_(scale,scale,1);
            // Match the glass edge on wider and taller screens.
            int edge=0xb8100e0c;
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
            RenderSystem.disableCull();
            RenderSystem.setShaderColor(1,1,1,1);
            sprite(g,GLASS,-960,-540,1920,1080);
            sprite(g,DIAL[stops],-864,-240,288,480);
            bearing(g,e.getPartialTick(),h/scale);
        } finally {
            pose.m_85849_();
            RenderSystem.enableCull();
            RenderSystem.setShaderColor(1,1,1,1);
            RenderSystem.disableBlend();
        }
    }
}
