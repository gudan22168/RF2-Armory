package rf2.reticles;

import com.mojang.blaze3d.systems.RenderSystem;
import com.tacz.guns.util.RenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/** Refract a small patch of the current view just above the hot crest. */
final class RailHeat {
    private static final int TILE=96;
    private static DynamicTexture snapshot;
    private static RenderType material;

    static void draw(Matrix4f model,Vector3f right,Vector3f up,double phase,float strength,MultiBufferSource buffers) {
        var clip=new Matrix4f(RenderSystem.getProjectionMatrix()).mul(RenderSystem.getModelViewMatrix()).mul(model);
        var q=clip.transform(new Vector4f(0,0,0,1));
        if(q.w<=.05f)return;
        int[] viewport=new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT,viewport);
        float px=viewport[0]+(.5f+.5f*q.x/q.w)*viewport[2], py=viewport[1]+(.5f+.5f*q.y/q.w)*viewport[3];
        var edge=clip.transform(new Vector4f(right.x*.7f/16,right.y*.7f/16,right.z*.7f/16,1));
        if(edge.w<=.05f || Math.hypot((edge.x/edge.w-q.x/q.w)*viewport[2],(edge.y/edge.w-q.y/q.w)*viewport[3])<7)return;
        int sx=Math.round(px)-TILE/2,sy=Math.round(py)-TILE/2;
        if(sx<viewport[0] || sy<viewport[1] || sx+TILE>viewport[0]+viewport[2] || sy+TILE>viewport[1]+viewport[3])return;
        if(GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING)!=GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING)
            || GL11.glGetInteger(org.lwjgl.opengl.GL13.GL_SAMPLES)>1)return;
        int previous=GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        if(snapshot==null) {
            snapshot=new DynamicTexture(TILE,TILE,false);
            var id=Minecraft.m_91087_().m_91097_().m_118490_("rf2_rail_heat",snapshot);
            snapshot.m_117960_(true,false);
            material=RenderType.m_234338_(id);
        }
        RenderSystem.bindTexture(snapshot.m_117963_());
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D,0,0,0,sx,sy,TILE,TILE);
        RenderSystem.bindTexture(previous);
        var out=buffers.m_6299_(material);
        for(int i=0;i<8;i++)for(int j=0;j<3;j++)for(int k=0;k<4;k++){
            int corner=k^(k>>1);
            float u=(i+(corner&1))/8f,v=(j+(corner>>1))/3f;
            float duModel=(u-.5f)*1.38f/16,dvModel=(v-.5f)*1.38f/16;
            float x=right.x*duModel+up.x*dvModel,y=right.y*duModel+up.y*dvModel,z=right.z*duModel+up.z*dvModel;
            clip.transform(q.set(x,y,z,1));
            float r=(float)Math.hypot(2*u-1,2*v-1);
            float a=Math.max(0,1-Math.abs(r-.72f)/.28f);
            float du=(float)Math.sin(u*11+phase*12+v*4)*a*1.85f;
            float dv=(float)Math.cos(u*9-phase*7-v*3)*a*1.35f;
            float tx=(viewport[0]+(.5f+.5f*q.x/q.w)*viewport[2]-sx+du)/TILE;
            float ty=(viewport[1]+(.5f+.5f*q.y/q.w)*viewport[3]-sy+dv)/TILE;
            float border=Math.max(0,Math.min(1,Math.min(Math.min(tx,1-tx),Math.min(ty,1-ty))*18));
            out.m_252986_(model,x,y,z).m_85950_(1,1,1,.28f*a*strength*border)
                .m_7421_(Math.max(0,Math.min(1,tx)),Math.max(0,Math.min(1,ty))).m_86008_(OverlayTexture.f_118083_).m_85969_(15728880).m_5601_(0,1,0).m_5752_();
        }
        RenderHelper.endBatch(buffers,material);
    }
}

