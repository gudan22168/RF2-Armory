package rf2.reticles;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import net.minecraft.client.Minecraft;

/** Shared by TaCZ's normal renderer and our mirrored offhand renderer. */
public final class NanoLight {
    private static final float[] level=new float[24];
    private static float last=-1;

    private static void update() {
        var mc=Minecraft.m_91087_();
        float t=mc.f_91073_==null ? 0 : mc.f_91073_.m_46467_()%60+mc.m_91296_();
        if (t==last) return;
        last=t;
        float breath=(float)(.39+.14*Math.cos(t*Math.PI/30));
        for (int i=0;i<24;i++) {
            double x=.5+.5*Math.cos(2*Math.PI*(t/30+i/24.0));
            level[i]=breath+(1-breath)*(float)(x*x*x*x);
        }
    }

    public static boolean illuminate(BedrockPart part, PoseStack.Pose pose, VertexConsumer buffer,
                               int overlay,float r,float g,float b,float a) {
        String name=part.name;
        if ("rf2_gl_shield_illuminated".equals(name) || "rf2_ring_illuminated".equals(name)) {
            var mc=Minecraft.m_91087_();
            float t=mc.f_91073_==null?0:mc.f_91073_.m_46467_()%28+mc.m_91296_();
            float power=(float)(.78+.22*Math.cos((t+(name.startsWith("rf2_ring")?4:0))*Math.PI/14));
            for(var cube:part.cubes)cube.compile(pose,buffer,15728880,overlay,r*power,g*power,b*power,a);
            return true;
        }
        if (name!=null && name.length()==11 && name.startsWith("nano_led_")) {
            int n=(name.charAt(9)-'0')*10+name.charAt(10)-'0';
            if (n>=0 && n<24) {
                update();
                float f=level[n];
                for (var cube:part.cubes)
                    cube.compile(pose,buffer,15728880,overlay,r*f,g*f*f*1.6f,b*f*f,a);
                return true;
            }
        }
        return false;
    }
}
