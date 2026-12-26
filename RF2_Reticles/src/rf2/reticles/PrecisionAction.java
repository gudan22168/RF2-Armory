package rf2.reticles;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Quill parts shared by the first-person and world renderers. */
public final class PrecisionAction {
    public static final String CARRIER = "rf2_quill_carrier";

    public static boolean illuminate(BedrockPart part, PoseStack.Pose pose, VertexConsumer buffer,
                                     int overlay, float r, float g, float b, float a) {
        boolean tail = "rf2_quill_slope".equals(part.name);
        if (!tail && !"rf2_quill_deck".equals(part.name)) return false;
        var mc = Minecraft.m_91087_();
        // A continuous two-second breath, independent of the weapon animation
        // and with a slight delay after the bend in each strip.
        float tick = mc.f_91073_ == null ? 0 : mc.f_91073_.m_46467_() % 40 + mc.m_91296_();
        float t = (float)(.5 + .5 * Math.cos((tick - (tail ? 2 : 0)) * Math.PI / 20));
        float red = .47f + .53f*t, green = .36f + .64f*t, blue = .08f + .72f*t*t;
        for (var cube : part.cubes)
            cube.compile(pose, buffer, 15728880, overlay, r*red, g*green, b*blue, a);
        return true;
    }

    // TaCZ evaluates the gun pack's shoot clip in first person only.
    // Match its five keys on the held world model, using the shooter's clock.
    public static float travel(LivingEntity holder, ItemStack stack, long cooldown) {
        if (!(stack.m_41720_() instanceof IGun gun) || !PrecisionScope.ID.equals(gun.getGunId(stack))) return 0;
        var index = TimelessAPI.getCommonGunIndex(PrecisionScope.ID);
        if (index.isEmpty()) return 0;
        float t = index.get().getGunData().getShootInterval(holder, gun.getFireMode(stack), stack) - cooldown;
        if (t <= 0 || t >= 187) return 0;
        return (1.43f*step(t,0,43) - .023f*step(t,43,69)
                - 1.443f*step(t,69,157) + .036f*step(t,157,187)) / 16;
    }

    private static float step(float t, float from, float to) {
        float x = Math.max(0,Math.min(1,(t-from)/(to-from)));
        return x*x*(3-2*x);
    }
}
