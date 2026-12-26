package rf2.reticles;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.util.RenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** One packet of energy inside the four rail shoes; receivers occlude it naturally. */
public final class RailFlux {
    private static final RenderType HALO=RenderType.m_234338_(new ResourceLocation("rf2_reticles","textures/rail/flux.png"));
    private static final int COLUMNS=20, ROWS=10;

    public static void render(BedrockGunModel model,PoseStack pose,MultiBufferSource buffers) {
        var mc=Minecraft.m_91087_();
        var socket=model.getNode("rf2_flux_center");
        if(mc.f_91073_==null || socket==null)return;
        float phase=((mc.f_91073_.m_46467_()%24)+mc.m_91296_())/24f;
        float strength=Math.min(1,Math.min(phase/.10f,(1-phase)/.10f));
        if(strength<=0)return;
        pose.m_85836_();
        model.getRootNode().translateAndRotateAndScale(pose);
        model.getNode("frame").translateAndRotateAndScale(pose);
        socket.translateAndRotateAndScale(pose);
        pose.m_252880_(0,0,(-3.0f-8.38f*phase)/16);
        var matrix=pose.m_85850_().m_252922_();
        var eyeToGun=new Matrix3f(new Matrix4f(RenderSystem.getModelViewMatrix()).mul(matrix)).invert();
        var right=eyeToGun.transform(new Vector3f(1,0,0)).normalize();
        var up=eyeToGun.transform(new Vector3f(0,1,0)).normalize();
        // Constrain the billboards' width to the bore. The length stays on the
        // model's Z axis even when the player turns or inspects the weapon.
        var view=right.cross(up,new Vector3f());
        var transverse=new Vector3f(-view.y,view.x,0);
        if(transverse.lengthSquared()<.00001f)transverse.set(0,1,0);
        transverse.normalize();
        // A little axial thickness keeps the glow visible when seen nearly end-on.
        var thickness=new Vector3f(transverse.y,-transverse.x,0).mul(view.z*.31f);
        var halo=buffers.m_6299_(HALO);
        for(int k=0;k<4;k++) {
            int corner=k^(k>>1);
            float u=(corner&1),v=(corner>>1);
            float w=(2*v-1)*.54f,t=(2*u-1);
            halo.m_252986_(matrix,(transverse.x*w+thickness.x*t)/16,(transverse.y*w+thickness.y*t)/16,
                        (2.63f-3.36f*u)/16)
                .m_85950_(.78f,.84f,1,.83f*strength).m_7421_(u,v)
                .m_86008_(OverlayTexture.f_118083_).m_85969_(15728880).m_5601_(0,1,0).m_5752_();
        }
        // At a shallow viewing angle the four solid rail shoes hide the core.
        // The same glow catches the inner lips, never the outside of the housing.
        for(int face=0;face<4;face++)for(int k=0;k<4;k++) {
            int corner=k^(k>>1);
            float u=corner&1,v=corner>>1;
            float along=(2*v-1)*.435f,inner=(face%2==0?1:-1)*.96f;
            float x=face<2?inner:along,y=face<2?along:inner;
            halo.m_252986_(matrix,x/16,y/16,(3.72f-4.45f*u)/16)
                .m_85950_(.91f,.87f,1,.98f*strength).m_7421_(u,v)
                .m_86008_(OverlayTexture.f_118083_).m_85969_(15728880).m_5601_(0,1,0).m_5752_();
        }
        RenderHelper.endBatch(buffers,HALO);
        var light=RenderType.m_110502_();
        var out=buffers.m_6299_(light);
        for(int i=0;i<COLUMNS;i++)for(int j=0;j<ROWS;j++)for(int k=0;k<4;k++) {
            int corner=k^(k>>1);
            float u=(i+(corner&1))/(float)COLUMNS, v=2*(j+(corner>>1))/(float)ROWS-1;
            float z=2.55f-3.34f*u;
            float wave=.13f*(float)Math.sin(7*u+phase*4)*(1-u);
            float d=v-wave;
            float edge=(1-v*v)*Math.min(1,Math.min(8*u,10*(1-u)));
            float veil=(float)Math.exp(-2.4*(u-.50)*(u-.50)-2.5*d*d);
            float crest=(float)Math.exp(-23*(u-.72)*(u-.72)-6.5*d*d);
            float alpha=strength*edge*(.52f*veil+.42f*crest);
            float w=.54f*v,t=2*u-1;
            out.m_252986_(matrix,(transverse.x*w+thickness.x*t)/16,(transverse.y*w+thickness.y*t)/16,z/16)
                .m_85950_(.46f+.32f*crest,.33f+.48f*crest,1,alpha).m_5752_();
        }
        RenderHelper.endBatch(buffers,light);
        RailHeat.draw(matrix,right,up,phase,strength,buffers);
        pose.m_85849_();
    }
}
