package localqa;

import static localqa.Probe.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.*;
import java.lang.Math;
import java.util.Locale;
import java.lang.reflect.Method;

/** Fixed oblique observer in a disposable client. Samples the live pose of a real reload. */
final class HandsTrial {
    static final boolean enabled=flags.contains("hands");
    static Method eye;
    static final int[] azimuth={32,-26,71,51,144};
    static final Vector3f plate=new Vector3f(),palm=new Vector3f(),anchor=new Vector3f();
    static final Matrix4f basis=new Matrix4f();
    static int touched,prior,mask;
    static boolean attached;
    static float contact;
    static boolean ysm=flags.contains("ysm");
    static float rx,ry,rz,lx,ly,lz;
    static boolean sleeves;
    static BedrockPart carrier,spare;
    static Object readGrip(String name)throws Exception{
        var f=Class.forName("rf2.reticles.DrumGrip").getDeclaredField(name);f.setAccessible(true);
        return f.get(null);
    }
    static void start(Minecraft mc)throws Exception{
        mc.f_91066_.m_231837_().m_231514_(33);
        if(eye!=null)return;
        for(Method m:Camera.class.getDeclaredMethods())if(m.getName().equals("m_90584_")||m.getName().equals("setPosition") && m.getParameterCount()==3)eye=m;
        if(eye==null)throw new AssertionError("missing camera position");
        eye.setAccessible(true);
        bind(mc.f_91074_.m_21205_());
    }
    static void bind(net.minecraft.world.item.ItemStack stack){
        var model=TimelessAPI.getGunDisplay(stack).orElseThrow().getGunModel();
        spare=model.getAdditionalMagazineNode();carrier=model.getNode("rf2_drum_carrier");
        model.getNode("rf2_payload").addChild(new BedrockPart("qa_view"){
            @Override public void render(PoseStack pose,ItemDisplayContext ctx,VertexConsumer out,int light,int overlay,
                    float r,float g,float b,float a,MultiBufferSource buffers){
                if(!ctx.name().startsWith("THIRD_PERSON"))return;
                // Drum center, relative to the payload's physical latch axis.
                pose.m_85850_().m_252922_().transformPosition(0,.27f/16,.18f/16,plate);
                mask=(carrier.visible?1:0)|(spare.visible?2:0);
                if(ysm)try{
                    attached=(boolean)readGrip("custom");
                    contact=attached?plate.distance((Vector3f)readGrip("hand"))*16:-1;
                }catch(Exception ex){throw new IllegalStateException(ex);}
                touched++;
            }
        });
    }
    static void orbit(ViewportEvent.ComputeCameraAngles e){
        int n=DrumTrial.currentCase;
        if(n<0||eye==null||done)return;
        try{
            double a=Math.toRadians(azimuth[n]);
            eye.invoke(e.getCamera(),-1.5-2.34*Math.cos(a),1.29,1.08+2.34*Math.sin(a));
            e.setYaw(-90-azimuth[n]);e.setPitch(3);
        }catch(Exception x){throw new IllegalStateException(x);}
    }
    static void film(RenderGuiEvent.Pre e){if(!done)e.setCanceled(true);}
    static void player(RenderPlayerEvent.Post e){
        if(e.getEntity()!=Minecraft.m_91087_().f_91074_ || eye==null || done)return;
        measure(e);
    }
    static void measure(RenderPlayerEvent.Post e){
        var m=e.getRenderer().m_7200_();
        var right=m.f_102811_;var left=m.f_102812_;
        rx=right.f_104203_;ry=right.f_104204_;rz=right.f_104205_;
        lx=left.f_104203_;ly=left.f_104204_;lz=left.f_104205_;
        sleeves=Math.abs(m.f_103374_.f_104203_-lx)+Math.abs(m.f_103375_.f_104203_-rx)<.001;
        var ps=e.getPoseStack();ps.m_85836_();
        try{
            ps.m_252781_(new Quaternionf().rotationY((float)Math.PI));
            ps.m_85841_(-.9375f,-.9375f,.9375f);
            ps.m_252880_(0,-1.501f,0);
            basis.set(ps.m_85850_().m_252922_()).invert();
            left.m_104299_(ps);
            ps.m_85850_().m_252922_().transformPosition(.048f,.556f,0,palm);
            ps.m_85850_().m_252922_().transformPosition(-1.35f/16,10.7f/16,-2.42f/16,anchor);
        }finally{ps.m_85849_();}
    }
    static float record(String tag,int key){
        var v=basis.transformPosition(plate,new Vector3f()).mul(16);
        var w=basis.transformPosition(palm,new Vector3f()).mul(16);
        var u=basis.transformPosition(anchor,new Vector3f()).mul(16);
        log(String.format(Locale.ROOT,"HANDS %s %d %d %s %.3f %.3f %.3f %.3f %.3f %.3f %.3f %.3f %.3f %.3f %.3f %.3f %.3f %s",
            tag,key,mask,touched!=prior,rx,ry,rz,lx,ly,lz,v.x,v.y,v.z,w.x,w.y,w.z,ysm?contact:u.distance(v),ysm?attached:sleeves));
        prior=touched;
        return u.distance(v);
    }
}
