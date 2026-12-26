package rf2.reticles;

import com.tacz.guns.api.item.IGun;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** TaCZ keeps its live reserve count. Read the other magazine from the held stack. */
@Mod.EventBusSubscriber(modid="rf2_reticles",value=Dist.CLIENT)
public final class ShotgunHud {
    private static final ResourceLocation BUCK = new ResourceLocation("rf2","shotgun");
    private static final ResourceLocation FIRE = new ResourceLocation("rf2","shotgun_fire");
    private static int previousSlot = -1;
    private static ResourceLocation previous;

    @SubscribeEvent
    public static void mode(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        var player=Minecraft.m_91087_().f_91074_;
        var id=player==null ? null : DualPistols.gunId(player.m_21205_());
        if (!(BUCK.equals(id)||FIRE.equals(id))) {previous=null;return;}
        int slot=player.m_150109_().f_35977_;
        // Wait for the profile on the actual stack. Selection may be rejected mid-reload.
        if (slot==previousSlot && previous!=null && !id.equals(previous)) {
            player.m_5661_(Component.m_237115_(FIRE.equals(id) ?
                "rf2.gun.shotgun.incendiary" : "rf2.gun.shotgun.buck"),true);
        }
        previous=id;
        previousSlot=slot;
    }

    @SubscribeEvent
    public static void counts(RenderGuiEvent.Post e) {
        var mc=Minecraft.m_91087_();
        if (mc.f_91074_==null || mc.f_91066_.f_92062_ || !mc.f_91066_.m_92176_().m_90612_()) return;
        var stack=mc.f_91074_.m_21205_();
        var id=DualPistols.gunId(stack);
        boolean fire=FIRE.equals(id);
        if (!fire && !BUCK.equals(id)) return;
        var nbt=stack.m_41783_();
        int live=((IGun)stack.m_41720_()).getCurrentAmmoCount(stack);
        int other=nbt==null ? 0 : nbt.m_128451_(fire?"RF2Buck":"RF2FireShells");
        String a=Component.m_237115_("rf2.hud.buck").getString()+" "+(fire?other:live);
        String b=Component.m_237115_("rf2.hud.fire").getString()+" "+(fire?live:other);
        var g=e.getGuiGraphics();
        var font=mc.f_91062_;
        int right=e.getWindow().m_85445_()-12;
        int y=e.getWindow().m_85446_()-59;
        int split=right-font.m_92895_(b)-6, left=split-font.m_92895_(a)-10;
        g.m_280509_(left,y-3,right+4,y+11,0x980b1016);
        g.m_280509_(fire?split:left,y+9,fire?right+4:split,y+10,fire?0xffff8242:0xfff5e8cf);
        g.m_280488_(font,a,left+4,y,fire?0xffa5acb4:0xfffff1da);
        g.m_280488_(font,b,split+5,y,fire?0xffff944a:0xffc6a796);
    }
}

