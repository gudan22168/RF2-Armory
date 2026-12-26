package rf2.reticles;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

/** Screen-space rings with continuous subpixel radii. All math is in GUI units. */
final class RailRipples {
    private static final int N=64;
    private static final float[] X=new float[N+1], Y=new float[N+1];
    static {
        for(int i=0;i<N;i++){
            X[i]=(float)Math.cos(i*(2*Math.PI/N));
            Y[i]=(float)Math.sin(i*(2*Math.PI/N));
        }
        X[N]=X[0];Y[N]=Y[0];
    }
    static float smooth(float t) {
        float x=Math.max(0,Math.min(1,t));
        return x*x*(3-2*x);
    }
    static float strength(float t) {
        return smooth(t/.17f)*(1-smooth((t-.36f)/.64f));
    }
    static float radius(float t) { return .105f+.89f*t*(1.32f-.32f*t); }

    static void draw(Matrix4f mat,float cx,float cy,float maxR,float pixel,float ticks,int id) {
        float n=maxR/pixel;
        float detail=smooth((n-3.4f)/6f);
        float phase=(ticks+(id*37&63)*.43f)/28f;
        phase-=(float)Math.floor(phase);
        RenderSystem.setShader(GameRenderer::m_172811_);
        var tess=Tesselator.m_85913_();
        var v=tess.m_85915_();
        v.m_166779_(VertexFormat.Mode.QUADS,DefaultVertexFormat.f_85815_);
        // Suppress subpixel ripples at distance. One soft, slowly breathing outline remains.
        if(detail<1) {
            float pulse=(float)Math.sin(phase*Math.PI*4);
            wave(v,mat,cx,cy,maxR*(.64f+.066f*pulse),pixel*.95f,(1-detail)*(.69f+.13f*pulse),16);
        }
        if(detail>0) {
            int count=n>21?64:32;
            float width=Math.max(.86f*pixel,Math.min(2.6f*pixel,maxR*.062f));
            for(int i=0;i<3;i++){
                float t=phase+i/3f;t-=(float)Math.floor(t);
                wave(v,mat,cx,cy,maxR*radius(t),width*(1+.16f*t),
                     detail*.84f*strength(t),count);
            }
        }
        tess.m_85914_();
    }
    private static void wave(VertexConsumer out,Matrix4f mat,float x,float y,float r,float w,float a,int count){
        if(a<.003f)return;
        // Broader trailing edge, sharper leading edge. The join uses identical endpoints.
        float inner=Math.max(0,r-1.75f*w), outer=r+w;
        band(out,mat,x,y,inner,r,0,a,count);
        band(out,mat,x,y,r,outer,a,0,count);
    }
    private static void band(VertexConsumer out,Matrix4f mat,float x,float y,float ri,float ro,float ai,float ao,int count){
        int step=N/count;
        for(int i=0;i<N;i+=step){
            point(out,mat,x,y,i,ri,ai); point(out,mat,x,y,i+step,ri,ai);
            point(out,mat,x,y,i+step,ro,ao); point(out,mat,x,y,i,ro,ao);
        }
    }
    private static void point(VertexConsumer out,Matrix4f m,float x,float y,int i,float r,float alpha) {
        out.m_252986_(m,x+X[i]*r,y+Y[i]*r,0).m_85950_(.91f,.985f,1f,alpha).m_5752_();
    }
}
