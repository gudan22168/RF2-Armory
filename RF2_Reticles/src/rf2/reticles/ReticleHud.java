package rf2.reticles;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.TickEvent;
import com.tacz.guns.client.event.RenderCrosshairEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.Set;

@Mod.EventBusSubscriber(modid = "rf2_reticles", value = Dist.CLIENT)
public final class ReticleHud {
    // Only vanilla status elements. Leave TaCZ's ammo panel and other mods alone.
    private static final Set<ResourceLocation> SURVIVAL_HUD = Set.of(
        VanillaGuiOverlay.HOTBAR.id(), VanillaGuiOverlay.ITEM_NAME.id(),
        VanillaGuiOverlay.PLAYER_HEALTH.id(), VanillaGuiOverlay.ARMOR_LEVEL.id(),
        VanillaGuiOverlay.FOOD_LEVEL.id(), VanillaGuiOverlay.EXPERIENCE_BAR.id(),
        VanillaGuiOverlay.AIR_LEVEL.id(), VanillaGuiOverlay.MOUNT_HEALTH.id(),
        VanillaGuiOverlay.JUMP_BAR.id(), VanillaGuiOverlay.POTION_ICONS.id());
    private static boolean scoped;
    private static final ResourceLocation[] ART = {
        sprite("glock"), sprite("glock_e"), sprite("nicw"), sprite("nicw_e"), sprite("rail"), sprite("rail_e"),
        sprite("anti"), sprite("anti_e"), sprite("nano_mp"), sprite("nano_mp_e"), sprite("mp"), sprite("mp_e"),
        sprite("quill"), sprite("quill_e"), sprite("shotgun"), sprite("shotgun_e"),
        sprite("assault"), sprite("assault_e"), sprite("smg"), sprite("smg_e"),
        sprite("sniper"), sprite("sniper_e"), sprite("hmg"), sprite("hmg_e"),
        sprite("gl"), sprite("gl_e"), sprite("stinger01"), sprite("stinger01_e")
    };
    private static int pending = -1;
    private static int lastSlot = -1;
    private static FireMode lastMode;
    private static ResourceLocation lastId;

    @SubscribeEvent
    public static void mode(TickEvent.ClientTickEvent event) {
        if (event.phase!=TickEvent.Phase.END) return;
        var player=Minecraft.m_91087_().f_91074_;
        var id=player==null ? null : DualPistols.gunId(player.m_21205_());
        if (id==null || !"rf2".equals(id.m_135827_())) { lastId=null; return; }
        int slot=player.m_150109_().f_35977_;
        var stack=player.m_21205_();
        var mode=((IGun)stack.m_41720_()).getFireMode(stack);
        if (id.equals(lastId) && lastSlot==slot && mode!=lastMode) {
            boolean auto=mode==FireMode.AUTO;
            String prefix="rf2.gun."+id.m_135815_()+".";
            String state=switch (id.m_135815_()) {
                case "mkap97" -> auto?"sticky":"bounce";
                case "nano_gl" -> auto?(NanoFuse.fitted(stack)?"short":"rebound"):"impact";
                case "assault_rifle" -> auto?"auto":"burst";
                case "silenced_smg" -> auto?"auto":"semi";
                default -> null;
            };
            if (state!=null) player.m_5661_(Component.m_237115_(prefix+state),true);
        }
        lastId=id;
        lastSlot=slot;
        lastMode=mode;
    }
    private static RenderGuiOverlayEvent.Pre processed;

    private static ResourceLocation sprite(String name) {
        return new ResourceLocation("rf2_reticles", "textures/reticle/reticle_" + name + ".png");
    }

    private static int heldReticle() {
        Minecraft mc = Minecraft.m_91087_();
        if (mc.f_91074_ == null) return -1;
        ItemStack held = mc.f_91074_.m_21205_();
        if (!(held.m_41720_() instanceof IGun gun)) return -1;
        return switch (gun.getGunId(held).toString()) {
            case "rf2:pistol" -> 0;
            case "rf2:nicw", "rf2:nicw_gl" -> 2;
            case "rf2:railgun" -> 4;
            case "rf2:mkap97" -> 6;
            case "rf2:nano_mp" -> 8;
            case "rf2:machine_pistol" -> 10;
            case "rf2:precision_rifle" -> 12;
            case "rf2:shotgun", "rf2:shotgun_fire" -> 14;
            case "rf2:assault_rifle" -> 16;
            case "rf2:silenced_smg" -> 18;
            case "rf2:sniper_rifle" -> 20;
            case "rf2:hmg" -> 22;
            case "rf2:nano_gl" -> 24;
            case "rf2:wasp" -> 26;
            default -> -1;
        };
    }

    public static void sawTaCZ(RenderGuiOverlayEvent.Pre event) {
        if (VanillaGuiOverlay.CROSSHAIR.id().equals(event.getOverlay().id())) processed = event;
    }

    public static boolean queue() {
        pending = heldReticle();
        return pending >= 0;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void begin(RenderGuiEvent.Pre event) {
        processed = null;
        pending = -1;
        // Sample the lens predicates once for all overlays of this frame.
        float tick = event.getPartialTick();
        scoped = PrecisionScope.active(tick) || RailScope.active(tick) || SniperScope.active(tick);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void scopedHud(RenderGuiOverlayEvent.Pre event) {
        if (Minecraft.m_91087_().f_91080_ instanceof LoadoutScreen &&
                (VanillaGuiOverlay.RECORD_OVERLAY.id().equals(event.getOverlay().id())
                 || VanillaGuiOverlay.ITEM_NAME.id().equals(event.getOverlay().id()))) {
            event.setCanceled(true);
            return;
        }
        if (VanillaGuiOverlay.CROSSHAIR.id().equals(event.getOverlay().id()) && SpiderMotion.closeUp()) {
            event.setCanceled(true);
            return;
        }
        if (scoped && SURVIVAL_HUD.contains(event.getOverlay().id())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onSkippedLayer(RenderGuiOverlayEvent.Pre event) {
        if (event.isCanceled() && processed != event
                && VanillaGuiOverlay.CROSSHAIR.id().equals(event.getOverlay().id()) && heldReticle() >= 0) {
            // Another HUD consumed this event before TaCZ. Run TaCZ's own
            // checks for ADS, inspections, F1 and third-person camera support.
            RenderCrosshairEvent.onRenderOverlay(event);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void finish(RenderGuiEvent.Post event) {
        int index = pending;
        pending = -1;
        processed = null;
        if (index < 0 || scoped) return;
        if(index==24 && NanoSight.reticle(event))return;
        int height = switch (index) {
            case 0 -> 42;
            case 8,10 -> 32;
            case 12 -> 96;
            case 20 -> 30;
            case 24 -> 112;
            default -> 64;
        };
        if (Minecraft.m_91087_().f_91077_ instanceof EntityHitResult hit
                && hit.m_82443_() instanceof LivingEntity target
                && IffClient.hostile(Minecraft.m_91087_().f_91074_,target)) index++;
        GuiGraphics graphics = event.getGuiGraphics();
        Window window = event.getWindow();
        float scale = window.m_85446_() / ((index & ~1) == 12 ? 1120f : 800f);
        PoseStack pose = graphics.m_280168_();
        pose.m_85836_();
        try {
            pose.m_252880_(window.m_85445_()*.5f, window.m_85446_()*.5f, 0);
            pose.m_85841_(scale, scale, 1);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            graphics.m_280163_(ART[index], -32, -height/2, 0, 0, 64, height, 64, height);
        } finally {
            pose.m_85849_();
            RenderSystem.disableBlend();
        }
    }
}
