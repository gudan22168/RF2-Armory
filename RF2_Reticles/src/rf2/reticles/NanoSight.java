package rf2.reticles;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.entity.IGunOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** Only the local, first-person shooter needs to do any tracing or rendering. */
@Mod.EventBusSubscriber(modid=FieldKit.MOD,value=Dist.CLIENT)
public final class NanoSight {
    private NanoSight(){}
    private static NanoGuide.Flight flight;
    private static NanoPath.Trace path;
    private static long last=Long.MIN_VALUE;
    private static Vec3 source,initial;
    private static boolean quick,full;
    static void update(NanoGuide.Flight f){
        flight=f!=null && f.valid()?f:null;
        reset();
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){update(null);}
    private static void reset(){
        last=Long.MIN_VALUE;
        path=null;source=null;initial=null;
    }
    static boolean enabled(ItemStack gun){
        return flight!=null && NanoGuide.active(gun) && !"off".equals(FieldKit.TRAJECTORY.get());
    }
    private static boolean active(Minecraft mc,float t){
        if(flight==null || mc.f_91074_==null || mc.f_91073_==null || mc.f_91080_!=null
                || mc.f_91066_.f_92062_ || !mc.f_91066_.m_92176_().m_90612_() || mc.m_91288_()!=mc.f_91074_)return false;
        var p=mc.f_91074_;
        if(!p.m_6084_() || p.m_5833_() || !enabled(p.m_21205_()) || FieldClient.tossTime()>=0)return false;
        var op=IClientPlayerGunOperator.fromLocalPlayer(p);
        return !op.getDataHolder().clientReloadStarting && op.getClientAimingProgress(t)>.96f
            && !IGunOperator.fromLivingEntity(p).getSynReloadState().getStateType().isReloading();
    }
    static boolean reticle(RenderGuiEvent.Post e){
        if(!active(Minecraft.m_91087_(),e.getPartialTick()))return false;
        var g=e.getGuiGraphics();var mat=g.m_280168_();mat.m_85836_();
        try{
            mat.m_252880_(e.getWindow().m_85445_()*.5f,e.getWindow().m_85446_()*.5f,0);
            float k=(float)(Math.max(.7,e.getWindow().m_85446_()*e.getWindow().m_85449_()/900)/e.getWindow().m_85449_());
            mat.m_85841_(k,k,1);
            for(int dir : new int[]{-1,1})for(int p=1;p>=0;p--){
                int color=p==1?0xb01a1611:0xf6fafff5;
                g.m_280509_(dir*25-1-p,-6-p,dir*25+1+p,6+p,color);
                g.m_280509_(dir*23-2-p,-9-p,dir*23+2+p,-6+p,color);
                g.m_280509_(dir*23-2-p,6-p,dir*23+2+p,9+p,color);
                g.m_280509_(dir*31-4-p,-1-p,dir*31+4+p,1+p,color);
            }
            g.m_280509_(-2,-2,2,2,0x9b151311);
            g.m_280509_(-1,-1,1,1,0xfffcfff4);
        }finally{mat.m_85849_();}
        return true;
    }
    private static final Vec3 UP=new Vec3(0,1,0),SIDE=new Vec3(0,0,1);
    private static void point(VertexConsumer v,Matrix4f m,Vec3 p,int col,float a){
        v.m_252986_(m,(float)p.f_82479_,(float)p.f_82480_,(float)p.f_82481_)
          .m_85950_(((col>>16)&255)/255f,((col>>8)&255)/255f,(col&255)/255f,a).m_5752_();
    }
    private static void band(VertexConsumer v,Matrix4f m,Vec3 a,Vec3 b,double radius,int col,float alpha){
        var side=a.m_82537_(b.m_82546_(a)).m_82541_().m_82490_(radius);
        point(v,m,a.m_82546_(side),col,alpha);point(v,m,a.m_82549_(side),col,alpha);
        point(v,m,b.m_82549_(side),col,alpha);point(v,m,b.m_82546_(side),col,alpha);
    }
    private static void line(VertexConsumer v,Matrix4f m,Vec3 a,Vec3 b,double r,int tint,float opacity){
        double scale=(a.m_82553_()+b.m_82553_())*.5*r;
        band(v,m,a,b,scale*1.7,0x16191a,opacity*.65f);
        // Keep the coloured core just in front of its outline. Coplanar translucent
        // quads flicker at oblique wall angles, especially on a dark background.
        band(v,m,a.m_82490_(.998),b.m_82490_(.998),scale*.998,tint,opacity);
    }
    private static void marker(VertexConsumer v,Matrix4f m,Vec3 c){
        var n=c.m_82541_();double r=c.m_82553_()*.0125;
        var right=n.m_82537_(Math.abs(n.f_82480_)>.9999?SIDE:UP).m_82541_().m_82490_(r);
        var up=right.m_82537_(n);
        Vec3[] p={right,up,right.m_82490_(-1),up.m_82490_(-1)};
        for(int i=0;i<4;i++)
            line(v,m,c.m_82549_(p[i]),c.m_82549_(p[(i+1)%4]),.0018,0xffb844,1f);
    }

    private static void solve(Minecraft mc,Vec3 cam,float t){
        var p=mc.f_91074_;
        // Client walking and creative flight update the transmitted position.
        // TaCZ inherits the server entity's motion, which does not contain those
        // inputs. The interpolated camera already follows the moving player.
        var v=p.m_20252_(t).m_82541_().m_82490_(flight.speed());
        if(!p.m_20096_() && !p.m_150110_().f_35935_)v=v.m_82549_(p.m_20184_());
        boolean shortFuse=NanoFuse.fitted(p.m_21205_());
        boolean line="full".equals(FieldKit.TRAJECTORY.get());
        long time=mc.f_91073_.m_46467_();
        if(last==time && initial!=null && source.m_82557_(cam)<1e-10 && initial.m_82557_(v)<1e-10
                && shortFuse==quick && full==line)return;
        last=time;source=cam;initial=v;full=line;quick=shortFuse;
        path=NanoPath.predict(p,cam,v,flight,quick,full);
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        var mc=Minecraft.m_91087_();
        if(!active(mc,e.getPartialTick())){
            if(initial!=null)reset();
            return;
        }
        var cam=e.getCamera().m_90583_();
        solve(mc,cam,e.getPartialTick());
        if(path==null)return;
        var buffers=mc.m_91269_().m_110104_();
        var type=RenderType.m_110502_();
        var m=e.getPoseStack().m_85850_().m_252922_();
        var v=buffers.m_6299_(type);
        try{
            // The point itself already passed the full sightline check. Project the
            // billboard along that same ray so its lower edge cannot sink into a
            // grazing floor at long range. The line stays at real world depth.
            var hit=path.contact().m_82546_(cam);
            var axis=hit.m_82541_();
            marker(v,m,hit.m_82490_(Math.min(.982,18/Math.max(.1,hit.m_82553_()))));
            if(!full)return;
            var approach=path.approach();
            for(int i=Math.max(0,approach.size()-10);i<approach.size();i++){
                var a=approach.get(i).m_82546_(cam);
                var b=(i+1<approach.size()?approach.get(i+1):path.contact()).m_82546_(cam);
                if(a.m_82553_()<2 || a.m_82541_().m_82546_(b.m_82541_()).m_82553_()<.008
                        || a.m_82541_().m_82546_(axis).m_82553_()<.018)continue;
                var d=b.m_82546_(a);
                line(v,m,a.m_82549_(d.m_82490_(.03)),a.m_82549_(d.m_82490_(.59)),.00125,0xa0f6e7,.7f);
            }
            double length=0;
            var trail=path.departure();
            for(int i=0;i<trail.size()-1;i++){
                var a=trail.get(i).m_82546_(cam);
                var d=trail.get(i+1).m_82546_(trail.get(i));
                double size=d.m_82553_();
                int count=Math.max(1,(int)Math.round(size/.31));
                for(int j=0;j<count;j++){
                    double lo=(double)j/count,hi=(j+.63)/count;
                    if(length+lo*size<.12)continue;
                    float fade=(float)Math.min(1,(path.length()-length-lo*size)/Math.max(.15,path.length()*.55));
                    line(v,m,a.m_82549_(d.m_82490_(lo)),a.m_82549_(d.m_82490_(hi)),.00165,0x39ffde,.98f*fade);
                }
                length+=size;
            }
        }finally{buffers.m_109912_(type);}
    }
}
