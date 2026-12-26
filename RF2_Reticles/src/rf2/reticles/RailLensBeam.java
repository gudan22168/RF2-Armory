package rf2.reticles;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Project the frozen launch segment through the same lens as the scanner.
 * Draw after the tint and before the echoes, bezel and reticle. */
final class RailLensBeam {
    private static Vector3f relative(Vec3 point,Vec3 camera) {
        Vec3 d=point.m_82546_(camera);
        return new Vector3f((float)d.f_82479_,(float)d.f_82480_,(float)d.f_82481_);
    }

    static void draw(GuiGraphics g,Vec3 start,Vec3 end,float life,float focal,
                     int l,int t,int width,int height,float pixel) {
        var camera=Minecraft.m_91087_().f_91063_.m_109153_();
        var near=relative(start,camera.m_90583_());
        var far=relative(end,camera.m_90583_());
        var axis=camera.m_253058_();
        float z0=near.dot(axis),z1=far.dot(axis);
        if(z1<=.1f || z0<=.05f)return;
        float midX=l+width*.5f,midY=t+height*.5f;
        var left=camera.m_252775_();
        var up=camera.m_253028_();
        float x=midX-focal*far.dot(left)/z1,y=midY-focal*far.dot(up)/z1;
        float dx=midX-focal*near.dot(left)/z0-x;
        float dy=midY-focal*near.dot(up)/z0-y;
        float length=(float)Math.hypot(dx,dy);
        if(length<2*pixel)return;
        // Shorten the near end along the projected line as the energy recedes.
        float remaining=1-.96f*RailRipples.smooth((life-.32f)/.68f);
        float brightness=1-RailRipples.smooth((life-.34f)/.66f);
        float nx=dy/length,ny=-dx/length;
        float base=Math.max(1.1f*pixel,height*.0027f);
        float tip=base*.72f,tail=base*(1+remaining*2.2f);
        dx*=remaining;
        dy*=remaining;
        g.m_280588_(l,t,l+width,t+height);
        try {
            RenderSystem.setShader(GameRenderer::m_172811_);
            var tess=Tesselator.m_85913_();
            var v=tess.m_85915_();
            var m=g.m_280168_().m_85850_().m_252922_();
            v.m_166779_(VertexFormat.Mode.QUADS,DefaultVertexFormat.f_85815_);
            // Each half has a white core, cyan edge, and a wide soft blue falloff.
            for(int side=-1;side<=1;side+=2) {
                for(int i=0;i<PROFILE.length-1;i++) {
                    Band a=PROFILE[side>0?i:i+1],b=PROFILE[side>0?i+1:i];
                    for(int j=1;j<STOPS.length;j++) {
                        Stop u=STOPS[j-1],w=STOPS[j];
                        float ax=x+dx*u.t,ay=y+dy*u.t,bx=x+dx*w.t,by=y+dy*w.t;
                        float wa=side*(tip+(tail-tip)*u.t),wb=side*(tip+(tail-tip)*w.t);
                        a.put(v,m,ax,ay,nx,ny,wa,brightness*u.alpha);
                        a.put(v,m,bx,by,nx,ny,wb,brightness*w.alpha);
                        b.put(v,m,bx,by,nx,ny,wb,brightness*w.alpha);
                        b.put(v,m,ax,ay,nx,ny,wa,brightness*u.alpha);
                    }
                }
            }
            tess.m_85914_();
        } finally {
            g.m_280618_();
        }
    }

    // Feather both ends when the retreating tail is inside the aperture.
    private record Stop(float t,float alpha) {}
    private static final Stop[] STOPS={new Stop(0,0),new Stop(.024f,1),new Stop(.82f,1),new Stop(1,0)};

    private record Band(float width,float r,float g,float b,float alpha) {
        void put(VertexConsumer v,Matrix4f m,float x,float y,float nx,float ny,float scale,float light) {
            v.m_252986_(m,x+nx*width*scale,y+ny*width*scale,0)
                .m_85950_(r,g,b,alpha*light).m_5752_();
        }
    }
    private static final Band[] PROFILE={
        new Band(0,1,1,1,1),new Band(.58f,.91f,1,1,1),
        new Band(1.25f,.29f,.91f,1,.95f),new Band(2.1f,.12f,.57f,1,.58f),
        new Band(3.7f,.22f,.30f,1,.23f),new Band(6.1f,.36f,.24f,1,0)
    };
}
