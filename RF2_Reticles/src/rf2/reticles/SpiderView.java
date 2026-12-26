package rf2.reticles;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** One hull and one leg template for the inventory, thrown, stalking and leaping poses. */
final class SpiderView extends EntityRenderer<SpiderBomb> {
    private static final ResourceLocation ATLAS=new ResourceLocation(FieldKit.MOD,"textures/item/spider_bomb.png");
    private static final float UNIT=.0354f;
    private static final IClientItemExtensions EXTENSION=new IClientItemExtensions(){
        private BlockEntityWithoutLevelRenderer renderer;
        @Override public BlockEntityWithoutLevelRenderer getCustomRenderer(){
            if(renderer==null)renderer=new ItemView(Minecraft.m_91087_());
            return renderer;
        }
    };
    static IClientItemExtensions extension(){return EXTENSION;}
    SpiderView(EntityRendererProvider.Context c){super(c);f_114477_=.31f;f_114478_=.67f;}
    @Override public ResourceLocation m_5478_(SpiderBomb s){return ATLAS;}
    private static final class ItemView extends BlockEntityWithoutLevelRenderer {
        ItemView(Minecraft mc){super(mc.m_167982_(),mc.m_167973_());}
        @Override public void m_108829_(ItemStack stack,ItemDisplayContext type,PoseStack p,MultiBufferSource buffers,int light,int overlay){
            p.m_85836_();
            try{
                p.m_252880_(.5f,.57f,.5f);
                float size=type==ItemDisplayContext.GUI?.0344f:UNIT;
                boolean held=type==ItemDisplayContext.FIRST_PERSON_LEFT_HAND || type==ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                        || type==ItemDisplayContext.THIRD_PERSON_LEFT_HAND || type==ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
                var motion=held?SpiderMotion.pose(stack,type):null;
                if(motion!=null)motion.transform(p);
                p.m_85841_(size,size,size);
                float fold=motion!=null?motion.fold:held?.53f:0;
                draw(p,buffers,light,overlay,FieldKit.kind(stack)==FieldKit.Kind.DUEL,fold,0,0,0,0,motion);
            }finally{p.m_85849_();}
        }
    }
    @Override public void m_7392_(SpiderBomb s,float yaw,float t,PoseStack p,MultiBufferSource buffers,int light){
        // Only the local, near-camera launch is offset towards the throwing hand.
        // Never hide a bomb that is approaching in the attack phase.
        var mc=Minecraft.m_91087_();
        double shift=0,reach=0;
        if(s.phase()==SpiderBomb.THROWN && s.f_19797_<6 && mc.f_91074_!=null && mc.f_91066_.m_92176_().m_90612_()){
            double d=mc.f_91063_.m_109153_().m_90583_().m_82554_(s.m_20318_(t));
            if(d<.92)return;
            if(d<2.6){
                shift=(2.6-d)/1.68;
                boolean off=FieldClient.tossTime()>=0 || FieldKit.directHand(mc.f_91074_)==net.minecraft.world.InteractionHand.OFF_HAND;
                boolean left=mc.f_91074_.m_5737_()==net.minecraft.world.entity.HumanoidArm.LEFT;
                reach=(off!=left?.33:-.33)*shift;
            }
        }
        float fold=s.fold(t),rise=s.rise(t),stride=s.stride(t),sink=s.buried(t),tuck=s.tucked(t);
        f_114477_=.31f-.095f*tuck;
        float wave=Math.max(0,rise)*(float)Math.sin(stride*3);
        p.m_85836_();
        try{
            if(shift>0){
                double yawRad=Math.toRadians(mc.f_91074_.m_146908_());
                p.m_85837_(Math.cos(yawRad)*reach,-.21*shift,Math.sin(yawRad)*reach);
            }
            float base=9.81f+.94f*rise+.064f*wave-2.05f*fold+1.17f*Math.min(0,rise);
            p.m_252880_(0,UNIT*(base+(SpiderMesh.REST-base)*sink),0);
            float bearing=-Mth.m_14189_(t,s.f_19859_,s.m_146908_())*.017453293f;
            float pitch=fold*(s.phase()==SpiderBomb.THROWN?.36f:s.phase()==SpiderBomb.LEAP?-.17f:0);
            p.m_252781_(new Quaternionf().rotationYXZ(bearing,pitch,.044f*wave));
            p.m_85841_(UNIT,UNIT,UNIT);
            draw(p,buffers,light,OverlayTexture.f_118083_,s.versus(),fold,rise,stride,sink,tuck,null);
        }finally{p.m_85849_();}
        super.m_7392_(s,yaw,t,p,buffers,light);
    }
    private static void pivot(PoseStack p,float[] a,float angle,float reach,Quaternionf rot){
        p.m_252880_(a[0],a[1],a[2]);
        p.m_252781_(rot.rotationZ(angle));
        if(reach!=1)p.m_85841_(1,reach,1);
        p.m_252880_(-a[0],-a[1],-a[2]);
    }
    private static void draw(PoseStack p,MultiBufferSource buffers,int light,int overlay,boolean red,float fold,float rise,float stride,float sink,float tuck,SpiderMotion.Pose motion){
        var out=buffers.m_6299_(RenderType.m_110446_(ATLAS));
        var rot=new Quaternionf();
        if(sink>=.99999f){
            parked(p,out,SpiderMesh.REST_HULL,red,light,overlay);
            for(int i=0;i<3;i++){
                p.m_85836_();
                p.m_252781_(rot.rotationY(SpiderMesh.YAW[i]));
                parked(p,out,SpiderMesh.REST_LEG,red,light,overlay);
                p.m_85849_();
            }
            return;
        }
        part(p,out,SpiderMesh.HULL,red,light,overlay,tuck,motion);
        for(int i=0;i<3;i++){
            float step=stride+i*2.0943952f;
            float drive=Math.max(0,rise);
            float swing=drive>0?drive*(float)Math.sin(step):0;
            float lift=drive>0?drive*Math.max(0,(float)Math.cos(step)):0;
            float reach=motion==null?0:motion.lift(i);
            if(motion!=null)swing+=motion.step*.45f+(i==2?.22f:-.7f)*reach;
            p.m_85836_();
            if(tuck>0)p.m_252880_(0,-SpiderMesh.DROP*tuck,0);
            p.m_252781_(rot.rotationY(SpiderMesh.YAW[i]+swing*(i==0?.22f:-.22f)));
            float tilt=-.108f*rise+.17f*lift+.50f*reach;
            p.m_252880_(2.67f,0,0);
            p.m_252781_(rot.rotationZ(tilt));
            p.m_252880_(-2.67f,0,0);
            if(fold>0){
                p.m_85836_();
                p.m_252880_(2.67f,0,0);p.m_85841_(1-.52f*fold,1,1);p.m_252880_(-2.67f,0,0);
            }
            part(p,out,SpiderMesh.SHOULDER,red,light,overlay,tuck,null);
            if(fold>0){
                p.m_85849_();
                p.m_252880_(-2.58f*fold,0,0);
            }
            float angle=.51f*fold+.14f*lift-.36f*reach;
            pivot(p,SpiderMesh.BOOM_P,angle,1,rot);
            part(p,out,SpiderMesh.BOOM,red,light,overlay,tuck,null);
            pivot(p,SpiderMesh.KNEE_P,-angle-.65f*tilt-.06f*fold+.31f*reach,1,rot);
            part(p,out,SpiderMesh.KNEE,red,light,overlay,tuck,null);
            pivot(p,SpiderMesh.CLAW_P,-.40f*fold-.18f*lift+.46f*reach,1-.46f*fold-.12f*reach,rot);
            part(p,out,SpiderMesh.CLAW,red,light,overlay,tuck,null);
            p.m_85849_();
        }
    }
    private static float tint(boolean lens,boolean marking){
        return lens?.23f:marking?.68f:.79f;
    }
    // The parked mesh was clipped and sealed at the support plane by the asset
    // compiler. No hidden feet through glass, no per-frame CPU clipping or extra atlas.
    private static void parked(PoseStack p,VertexConsumer out,float[] data,boolean red,int light,int overlay){
        var pos=p.m_85850_().m_252922_();
        var normal=p.m_85850_().m_252943_();
        var tmp=new Vector3f();
        for(int j=0;j<data.length;j+=25){
            float offset=red?.5f*data[j+3]:0;
            float color=tint(data[j+4]>0,data[j+3]>0);
            normal.transform(data[j],data[j+1],data[j+2],tmp);
            float nx=tmp.x,ny=tmp.y,nz=tmp.z;
            for(int a=j+5;a<j+25;a+=5){
                pos.transformPosition(data[a],data[a+1],data[a+2],tmp);
                out.m_5954_(tmp.x,tmp.y,tmp.z,color,color,color,1,data[a+3]+offset,data[a+4],
                    overlay,light,nx,ny,nz);
            }
        }
    }
    private static void part(PoseStack p,VertexConsumer out,float[] data,boolean red,int light,int overlay,float tuck,SpiderMotion.Pose motion){
        var pos=p.m_85850_().m_252922_();
        var normal=p.m_85850_().m_252943_();
        // Transform one normal per quad, then submit complete entity vertices.
        // Both matrices are read from PoseStack, including nonuniform folding.
        var tmp=new Vector3f();
        // 3 normal, 4 UV, 2 swatch flags, four XYZ vertices.
        for(int j=0;j<data.length;j+=21){
            float offset=red?.5f*data[j+7]:0;
            int shade=data[j+8]>0 && tuck<.45f?0xf000f0:light;
            float color=tuck>0?1+(tint(data[j+8]>0,data[j+7]>0)-1)*tuck:1;
            if(motion!=null && data[j+8]>0)color=motion.lens((data[j+9]+data[j+15])*.5f);
            normal.transform(data[j],data[j+1],data[j+2],tmp);
            float nx=tmp.x,ny=tmp.y,nz=tmp.z;
            for(int i=0;i<4;i++){
                int a=j+9+i*3;
                pos.transformPosition(data[a],data[a+1],data[a+2],tmp);
                out.m_5954_(tmp.x,tmp.y,tmp.z,color,color,color,1,
                    data[j+(i<2?3:5)]+offset,data[j+(i==0 || i==3?4:6)],
                    overlay,shade,nx,ny,nz);
            }
        }
    }
}
