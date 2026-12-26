package rf2.reticles;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.input.*;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.client.sound.SoundPlayManager;
import com.tacz.guns.util.time.GunTime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import java.util.EnumMap;
import java.util.function.Predicate;
import static rf2.reticles.DualPistols.Action;

@Mod.EventBusSubscriber(modid="rf2_reticles", value=Dist.CLIENT)
public final class DualClient {
    private static final net.minecraft.resources.ResourceLocation PISTOL_HUD=
        new net.minecraft.resources.ResourceLocation("rf2","textures/gun/hud/pistol.png");
    private static final net.minecraft.resources.ResourceLocation MACHINE_HUD=
        new net.minecraft.resources.ResourceLocation("rf2","textures/gun/hud/machine_pistol.png");
    private static final net.minecraft.resources.ResourceLocation NANO_HUD=
        new net.minecraft.resources.ResourceLocation("rf2","textures/gun/hud/nano_mp.png");
    private static final EnumMap<InteractionHand,Integer> repeating=new EnumMap<>(InteractionHand.class);
    private record Eject(InteractionHand hand, long tick, long startNs, int seed) {}
    private static final java.util.ArrayDeque<Eject> cases=new java.util.ArrayDeque<>();
    private static long equipped;
    private static net.minecraft.resources.ResourceLocation pairId;
    private static int repeatTicks, drawTicks;
    private static boolean machine() {
        return DualPistols.MACHINE.equals(pairId);
    }
    private static boolean nano() {
        var p=Minecraft.m_91087_().f_91074_;
        return p!=null && DualPistols.NANO.equals(DualPistols.gunId(p.m_21205_()));
    }
    private record Animation(Action action, long start, int length, long startMs) {}
    private static final EnumMap<InteractionHand,Animation> motion=new EnumMap<>(InteractionHand.class);
    private static final org.joml.Vector3f[] muzzles=new org.joml.Vector3f[2];
    public static org.joml.Vector3f muzzle(int side) {
        var v=muzzles[side>0 ? 1 : 0];
        return v==null ? null : new org.joml.Vector3f(v);
    }

    private static void rememberMuzzle(PoseStack pose,int side) {
        // Match the muzzle_flash pivot of the active pair.
        var v=pose.m_85850_().m_252922_().transformPosition(0f,(nano()?4.76f:5.48f)/16,(nano()?-11.35f:-9.4f)/16,new org.joml.Vector3f());
        double handFov=com.tacz.guns.client.event.CameraSetupEvent.ITEM_MODEL_FOV_DYNAMICS.get();
        double worldFov=com.tacz.guns.client.event.CameraSetupEvent.WORLD_FOV_DYNAMICS.get();
        float scale=handFov>1 && worldFov>1 ? (float)(Math.tan(Math.toRadians(worldFov/2))/Math.tan(Math.toRadians(handFov/2))) : 1;
        v.x*=scale; v.y*=scale;
        muzzles[side>0 ? 1 : 0]=v;
    }

    private static boolean shiftHeld;
    public static boolean active() { return DualPistols.paired(Minecraft.m_91087_().f_91074_); }

    private static boolean input(Predicate<KeyMapping> key, int mods, boolean press) {
        if (!active() || Minecraft.m_91087_().f_91080_!=null) return false;
        boolean off=(mods & GLFW.GLFW_MOD_SHIFT)!=0 || shiftHeld;
        Action action;
        if (key.test(ShootKey.SHOOT_KEY)) { off=false; action=Action.FIRE; }
        else if (key.test(AimKey.AIM_KEY)) { off=true; action=Action.FIRE; }
        else if (key.test(ReloadKey.RELOAD_KEY)) action=Action.RELOAD;
        else if (key.test(InspectKey.INSPECT_KEY)) action=Action.INSPECT;
        else return false;
        var hand=off ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        if (action==Action.FIRE && (nano() || machine())) {
            if (!press) repeating.remove(hand);
            else {
                var p=Minecraft.m_91087_().f_91074_;
                repeating.put(hand,p.f_19797_+repeatTicks);
                if (p.m_9236_().m_46467_()-equipped<drawTicks) return true;
            }
        }
        if (press) DualPistols.NET.sendToServer(new DualPistols.Move(hand,action));
        return true;
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void mouse(InputEvent.MouseButton.Pre e) {
        if (input(k -> k.m_90830_(e.getButton()),e.getModifiers(),e.getAction()==GLFW.GLFW_PRESS)) e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void key(InputEvent.Key e) {
        if (e.getKey()==GLFW.GLFW_KEY_LEFT_SHIFT || e.getKey()==GLFW.GLFW_KEY_RIGHT_SHIFT)
            shiftHeld=e.getAction()!=GLFW.GLFW_RELEASE;
        if (e.getAction()!=GLFW.GLFW_REPEAT) input(k -> k.m_90832_(e.getKey(),e.getScanCode()),e.getModifiers(),e.getAction()==GLFW.GLFW_PRESS);
    }
    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase!=TickEvent.Phase.END) return;
        boolean enabled=active();
        var mc=Minecraft.m_91087_();
        var id=enabled ? DualPistols.gunId(mc.f_91074_.m_21205_()) : null;
        if (!enabled || mc.f_91080_!=null || GLFW.glfwGetWindowAttrib(mc.m_91268_().m_85439_(),GLFW.GLFW_FOCUSED)==0) {
            shiftHeld=false;
            repeating.clear();
        }
        if (!java.util.Objects.equals(id,pairId)) {
            pairId=id;
            motion.clear(); cases.clear(); repeating.clear(); muzzles[0]=muzzles[1]=null;
            DualRecoil.clear();
            if (enabled) {
                equipped=mc.f_91074_.m_9236_().m_46467_();
                var stack=mc.f_91074_.m_21205_();
                // Schedule each held key at the same tick interval as the server.
                repeatTicks=machine()?3:2;
                drawTicks=machine()?8:13;
                TimelessAPI.getClientGunIndex(id).ifPresent(index -> {
                    var data=index.getGunData();
                    drawTicks=Math.round(20*data.getDrawTime());
                    repeatTicks=Math.max(1,(int)Math.ceil(data.getShootInterval(mc.f_91074_,
                        ((IGun)stack.m_41720_()).getFireMode(stack),stack)/50.0));
                });
                IClientPlayerGunOperator.fromLocalPlayer(mc.f_91074_).aim(false);
            }
        }
        if (enabled) {
            var p=mc.f_91074_;
            long now=p.m_9236_().m_46467_();
            while (!cases.isEmpty() && now-cases.peek().tick()>9) cases.remove();
            for (var entry:repeating.entrySet()) {
                var hand=entry.getKey();
                if (now-equipped<drawTicks || p.f_19797_<entry.getValue()) continue;
                var m=motion.get(hand);
                if (m!=null && m.action==Action.RELOAD && now<m.start+m.length) continue;
                if (ammo(p.m_21120_(hand))==0 && !p.m_7500_()) continue;
                DualPistols.NET.sendToServer(new DualPistols.Move(hand,Action.FIRE));
                entry.setValue(p.f_19797_+repeatTicks);
            }
        }
        if (enabled && mc.f_91080_==null && !mc.f_91074_.m_5833_() && mc.f_91074_.f_19797_%5==0
                && com.tacz.guns.config.client.KeyConfig.AUTO_RELOAD.get()
                && !IClientPlayerGunOperator.fromLocalPlayer(mc.f_91074_).getDataHolder().autoReloadSuppressed) {
            var p=mc.f_91074_;
            for (var hand:InteractionHand.values()) {
                var stack=p.m_21120_(hand);
                var gun=(IGun)stack.m_41720_();
                var anim=motion.get(hand);
                if (anim!=null && p.m_9236_().m_46467_()<anim.start()+anim.length()) continue;
                if (gun.getCurrentAmmoCount(stack)==0 && gun instanceof com.tacz.guns.api.item.gun.AbstractGunItem item
                    && item.canReload(p,stack))
                    DualPistols.NET.sendToServer(new DualPistols.Move(hand,Action.RELOAD));
            }
        }
    }

    static void accept(DualPistols.Motion msg) {
        if (!active()) return;
        var p=Minecraft.m_91087_().f_91074_;
        motion.put(msg.hand(),new Animation(msg.action(),p.m_9236_().m_46467_(),msg.ticks(),GunTime.nowMillis()));
        var stack=p.m_21120_(msg.hand());
        if (msg.action()==Action.FIRE)
            TimelessAPI.getClientGunIndex(DualPistols.gunId(stack)).ifPresent(
                gun -> DualRecoil.fire(p,msg.hand(),gun.getGunData()));
        if (msg.action()==Action.FIRE) cases.add(new Eject(msg.hand(),p.m_9236_().m_46467_(),System.nanoTime(),
            java.util.concurrent.ThreadLocalRandom.current().nextInt()));
        TimelessAPI.getGunDisplay(stack).ifPresent(display -> {
            switch(msg.action()) {
                case FIRE -> TimelessAPI.getCommonGunIndex(DualPistols.gunId(stack)).ifPresent(
                    gun -> SoundPlayManager.playShootSound(p,display,gun.getGunData()));
                case RELOAD -> SoundPlayManager.playReloadSound(p,display,((IGun)stack.m_41720_()).getCurrentAmmoCount(stack)==0);
                case DRY -> SoundPlayManager.playDryFireSound(p,display);
                default -> {}
            }
        });
    }

    @SubscribeEvent
    public static void recoil(ViewportEvent.ComputeCameraAngles e) {
        if (!DualRecoil.active()) return;
        var p=Minecraft.m_91087_().f_91074_;
        if (p!=null && p.m_6084_() && active() && DualPistols.gunId(p.m_21205_()).equals(pairId)) DualRecoil.apply(p);
        else DualRecoil.clear();
    }

    private static float stroke(float time,float from,float to) {
        float t=Math.max(0,Math.min(1,(time-from)/(to-from)));
        return t*t*(3-2*t);
    }

    // Follow each accepted shot on its own hand. Reserve the tubes bone for draw.
    private static float slider(InteractionHand hand) {
        long frame=System.nanoTime();
        var shots=cases.descendingIterator();
        while (shots.hasNext()) {
            var shot=shots.next();
            if (shot.hand()!=hand) continue;
            float ms=(frame-shot.startNs())*.000001f;
            return machine() ? machineTravel(ms) : slideTravel(ms);
        }
        return 0;
    }

    // Matches the mp_slider clip. Finish before the next 400 RPM shot.
    public static float machineTravel(float ms) {
        if (ms<=0 || ms>=130) return 0;
        return (2.22f*stroke(ms,0,34)-.1f*stroke(ms,34,51)
            -2.165f*stroke(ms,51,109)+.045f*stroke(ms,109,130))/16;
    }

    public static float slideTravel(float ms) {
        if (ms<=0 || ms>=94) return 0;
        return (1.86f*stroke(ms,0,23)-.07f*stroke(ms,23,34)
            -1.845f*stroke(ms,34,78)+.055f*stroke(ms,78,94))/16;
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void render(RenderHandEvent e) {
        if (!active()) return;
        e.setCanceled(true);
        // Forge sometimes suppresses its off-hand event when TaCZ owns the main
        // hand. Submit both views together exactly once.
        if (e.getHand()!=InteractionHand.MAIN_HAND) return;
        var p=Minecraft.m_91087_().f_91074_;
        for (var hand:InteractionHand.values()) {
            int side=(p.m_5737_()==HumanoidArm.RIGHT)==(hand==InteractionHand.MAIN_HAND) ? 1 : -1;
            var stack=p.m_21120_(hand);
            TimelessAPI.getGunDisplay(stack).ifPresent(d -> {
                var model=d.getGunModel();
                var pose=e.getPoseStack();
                var m=motion.get(hand);
                float progress=m==null ? 1 : Math.min(1,((p.m_9236_().m_46467_()-m.start)+e.getPartialTick())/m.length);
                boolean twin=nano();
                float kick=0;
                if (m!=null && m.action==Action.FIRE) {
                    float ms=GunTime.nowMillis()-m.startMs;
                    kick=(.30f+.70f*stroke(ms,0,27))*(1-stroke(ms,27,twin ? 99 : machine() ? 138 : 165));
                }
                boolean loading=m!=null && m.action==Action.RELOAD;
                float reload=loading ? stroke(progress,0,.13f)-stroke(progress,.78f,.90f) : 0;
                float age=(p.m_9236_().m_46467_()-equipped+e.getPartialTick())/20f;
                float extension=twin ? 1-stroke(age,.2f,.37f)-.035f*(stroke(age,.28f,.37f)-stroke(age,.37f,.43f)) : 0;
                float draw=twin ? 1-stroke(age,0,.18f) : 0;
                float present=twin ? 1-stroke(age,.39f,.63f) : 0;
                if (twin) {
                    kick*=.51f;
                    reload=loading ? stroke(progress,.03f,.2f)-stroke(progress,.74f,.95f) : 0;
                }
                float mag=loading && !twin ? stroke(progress,.14f,.27f)-stroke(progress,.48f,.685f) : 0;
                float seat=loading ? stroke(progress,.63f,.69f)-stroke(progress,.69f,.76f) : 0;
                // Keep each wrist on its own side, even when both inspect together.
                boolean checking=m!=null && m.action==Action.INSPECT;
                float inspect=checking ? stroke(progress,.035f,.30f)-stroke(progress,.70f,.97f) : 0;
                float turn=checking ? stroke(progress,.32f,.58f)-stroke(progress,.68f,.92f) : 0;
                float dip=checking ? stroke(progress,0,.075f)-stroke(progress,.075f,.19f)
                                  +.56f*(stroke(progress,.84f,.95f)-stroke(progress,.95f,1f)) : 0;
                pose.m_85836_();
                if (machine()) {
                    kick*=.75f;
                    pose.m_252880_(side*.012f,-.44f*reload-.4f*(1-stroke(age,0,.35f)),0);
                }
                if (twin) pose.m_252880_(side*(.024f+.062f*present),-.76f*reload-.61f*draw,-.08f*present);
                // Set the grip spacing before calculating the muzzle and wrist transforms.
                float stance=twin ? .255f : .313f;
                pose.m_252880_(side*(stance+.084f*inspect-.048f*turn),-.315f-.065f*reload+.028f*seat+.106f*inspect-.018f*dip,-.73f+.06f*kick-.092f*inspect+.037f*turn);
                pose.m_252781_(Axis.f_252436_.m_252977_(side*(5+24*present+39*inspect-23*turn+18*reload)));
                pose.m_252781_(Axis.f_252529_.m_252977_(8*kick+7*present+13*reload-5*seat+11*inspect-8*turn-3*dip));
                pose.m_252781_(Axis.f_252403_.m_252977_(side*(8+26*reload+5*inspect-38*turn)));
                pose.m_85841_(.68f,.68f,.68f);
                rememberMuzzle(pose,side);
                renderArm(e,side,inspect);
                // Match TaCZ's model axes. A Y-only flip mirrors the slide
                // lettering on both pistols when bypassing the item renderer.
                pose.m_85841_(-1,-1,1);
                var buffer=e.getMultiBufferSource().m_6299_(RenderType.m_110458_(d.getModelTexture()));
                geometry(model,pose,buffer,e.getPackedLight(),kick,mag,extension,(twin || machine()) ? slider(hand) : 0);
                effects(model,pose,buffer,e.getMultiBufferSource(),e.getPackedLight(),hand,side,p.m_9236_().m_46467_(),e.getPartialTick());
                pose.m_85849_();
            });
        }
    }

    public static void worldHands(net.minecraft.world.entity.player.Player player,net.minecraft.client.model.ArmedModel arms,
                                  PoseStack pose,net.minecraft.client.renderer.MultiBufferSource buffers,int light) {
        for (var hand:InteractionHand.values()) {
            var arm=(hand==InteractionHand.MAIN_HAND) ? player.m_5737_() : player.m_5737_().m_20828_();
            TimelessAPI.getGunDisplay(player.m_21120_(hand)).ifPresent(display -> {
                pose.m_85836_();
                arms.m_6002_(arm,pose);
                pose.m_252880_(arm==HumanoidArm.RIGHT ? -.055f : .055f,.61f,-.055f);
                pose.m_252781_(Axis.f_252529_.m_252977_(90));
                pose.m_85841_(.84f,.84f,.84f);
                var buffer=buffers.m_6299_(RenderType.m_110458_(display.getModelTexture()));
                float slide=player==Minecraft.m_91087_().f_91074_ && (nano() || machine()) ? slider(hand) : 0;
                geometry(display.getGunModel(),pose,buffer,light,0,0,0,slide);
                pose.m_85849_();
            });
        }
    }

    private static void geometry(com.tacz.guns.client.model.BedrockGunModel model,PoseStack pose,VertexConsumer buffer,
                                 int light,float kick,float reload,float extension,float slide) {
        pose.m_85836_();
        pose.m_252880_(0,-4f/16,2f/16);
        var tubes=model.getNode("tubes");
        draw(model.getNode("frame"),pose,buffer,light,tubes==null ? model.getNode("slide") : tubes,
                tubes!=null ? extension*3.12f/16 : model.getNode("mp_slider")!=null ? 0 : kick*.085f,slide);
        pose.m_85849_();
        pose.m_85836_();
        pose.m_252880_(0,-1.1f/16+.54f*reload,2.4f/16+(machine()?0:.155f)*reload);
        draw(model.getNode("magazine"),pose,buffer,light,null,0,0);
        pose.m_85849_();
    }

    private static void draw(BedrockPart part,PoseStack pose,VertexConsumer buffer,int light,BedrockPart slide,float recoil,float tab) {
        part.compile(pose.m_85850_(),buffer,light,OverlayTexture.f_118083_,1,1,1,1);
        for (var child:part.children) {
            pose.m_85836_();
            pose.m_252880_(child.x/16,child.y/16,child.z/16+(child==slide ? recoil : tab!=0 && ("nano_slider".equals(child.name) || "mp_slider".equals(child.name)) ? tab : 0));
            pose.m_252781_(new org.joml.Quaternionf().rotationZYX(child.getInitRotZ(),child.getInitRotY(),child.getInitRotX()));
            draw(child,pose,buffer,light,slide,recoil,tab);
            pose.m_85849_();
        }
    }

    private static void effects(com.tacz.guns.client.model.BedrockGunModel model, PoseStack pose,VertexConsumer buffer,
                                net.minecraft.client.renderer.MultiBufferSource buffers,int light,InteractionHand hand,int side,long now,float partial) {
        var shell=model.getNode(nano() ? "nano_case" : "pistol_case");
        if (shell==null) return;
        Eject flash=null;
        long frameNs=System.nanoTime();
        for (var shot:cases) {
            if (shot.hand()!=hand) continue;
            float age=now-shot.tick()+partial;
            if (age<0 || age>9) continue;
            float t=age/20;
            float jitter=(shot.tick()%7-3)*.095f;
            pose.m_85836_();
            pose.m_252880_(-side*(.084f+t*(1.95f+jitter)),-.35f-t*(2.6f+jitter-10*t),-.13f+t*.62f);
            pose.m_252781_(Axis.f_252436_.m_252977_(t*980*side));
            pose.m_252781_(Axis.f_252529_.m_252977_(t*635));
            shell.compile(pose.m_85850_(),buffer,light,OverlayTexture.f_118083_,1,1,1,1);
            pose.m_85849_();
            if (frameNs-shot.startNs()<42_000_000L) flash=shot;
        }
        // Switching render types flushes the opaque gun buffer. Finish every
        // casing for this hand before requesting the additive particle buffer.
        if (flash!=null) muzzleFlash(pose,buffers,flash,(frameNs-flash.startNs())/1_000_000f);
    }

    // TaCZ's renew particle definition (tacz:muzzle_flash) samples cells 4..17
    // from this sheet. Its built-in pending queue always routes to MAIN_HAND.
    // Bind a camera-facing sprite at the actual barrel of each accepted shot.
    private static final RenderType FLASH=RenderType.m_110436_(
        new net.minecraft.resources.ResourceLocation("tacz","textures/particle/flash_strip.png"),0,0);

    private static void muzzleFlash(PoseStack pose,net.minecraft.client.renderer.MultiBufferSource buffers,
                                    Eject shot,float ms) {
        int seed=shot.seed();
        int cell=4+Math.floorMod(seed,14);
        float angle=(float)Math.toRadians((seed>>>12)%121-60);
        float fade=1-stroke(ms,11,42);
        float radius=.68f*(nano() ? .48f : machine() ? .42f : .33f)*.45f*(.85f+((seed>>>8)&255)/1000f+.12f*stroke(ms,0,16));
        var center=pose.m_85850_().m_252922_().transformPosition(
            0,-(nano() ? (shot.tick()%4<2 ? 5.38f : 4.14f) : 5.48f)/16,(nano() ? -11.52f : -9.4f)/16,new org.joml.Vector3f());
        var view=new org.joml.Matrix4f().translation(center).rotateZ(angle);
        var flame=buffers.m_6299_(FLASH);
        for (int i=0;i<4;i++) {
            int corner=i^(i>>1);
            float u=corner&1,v=corner>>1;
            flame.m_252986_(view,(2*u-1)*radius,(2*v-1)*radius,0)
                .m_85950_(fade,fade,fade,fade).m_7421_((cell*64+.5f+63*u)/1152,(63.5f-63*v)/64)
                .m_86008_(OverlayTexture.f_118083_).m_85969_(15728880).m_5601_(0,0,1).m_5752_();
        }
        com.tacz.guns.util.RenderHelper.endBatch(buffers,FLASH);
    }

    private static void renderArm(RenderHandEvent e,int side,float inspect) {
        var mc=Minecraft.m_91087_();
        if (mc.f_91074_.m_20145_()) return;
        var renderer=(PlayerRenderer)mc.m_91290_().m_114382_(mc.f_91074_);
        var pose=e.getPoseStack();
        pose.m_85836_();
        if (nano()) pose.m_252880_(side*.351f,-.135f,.648f+.018f*inspect);
        else pose.m_252880_(side*.362f,-.114f,(machine() ? .696f : .732f)+.019f*inspect);
        pose.m_252781_(Axis.f_252529_.m_252977_(-75));
        if (side>0) renderer.m_117770_(pose,e.getMultiBufferSource(),e.getPackedLight(),mc.f_91074_);
        else renderer.m_117813_(pose,e.getMultiBufferSource(),e.getPackedLight(),mc.f_91074_);
        pose.m_85849_();
    }

    @SubscribeEvent
    public static void singleAmmo(net.minecraftforge.client.event.RenderGuiOverlayEvent.Pre e) {
        if (active() && e.getOverlay().overlay() instanceof com.tacz.guns.client.gui.overlay.GunHudOverlay)
            e.setCanceled(true);
    }

    @SubscribeEvent
    public static void counters(RenderGuiEvent.Post e) {
        var mc=Minecraft.m_91087_();
        if (!active() || mc.f_91066_.f_92062_ || !mc.f_91066_.m_92176_().m_90612_()) return;
        var p=mc.f_91074_;
        int left=ammo(p.m_21120_(p.m_5737_()==HumanoidArm.RIGHT?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND));
        int right=ammo(p.m_21120_(p.m_5737_()==HumanoidArm.RIGHT?InteractionHand.MAIN_HAND:InteractionHand.OFF_HAND));
        int width=e.getWindow().m_85445_();
        int x=width-11;
        int y=e.getWindow().m_85446_()-(width<390 ? 36 : 19);
        var graphics=e.getGuiGraphics();
        var font=mc.f_91062_;
        int digits=font.m_92895_("000");
        int leftX=x-2*digits-12;
        graphics.m_280411_(nano() ? NANO_HUD : machine() ? MACHINE_HUD : PISTOL_HUD,leftX-29,y-3,22,14,96,0,192,128,384,128);
        graphics.m_280509_(leftX-4,y-3,leftX-3,y+11,0xddeeeeee);
        graphics.m_280488_(font,paddedAmmo(left),leftX,y,0xffefebe1);
        graphics.m_280488_(font,"/",leftX+digits+4,y,0xffa3a6a5);
        graphics.m_280488_(font,paddedAmmo(right),x-digits,y,0xffefebe1);
    }
    private static String paddedAmmo(int value) { return (value<10 ? "00" : value<100 ? "0" : "")+value; }
    private static int ammo(ItemStack s) { return ((IGun)s.m_41720_()).getCurrentAmmoCount(s); }
}

