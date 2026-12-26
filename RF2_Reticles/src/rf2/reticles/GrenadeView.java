package rf2.reticles;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;
import rf2.reticles.FieldKit.Kind;

/** One moving pull ring and the same hull in the hand and in flight. */
@Mod.EventBusSubscriber(modid=FieldKit.MOD,value=Dist.CLIENT)
public final class GrenadeView {
    private static final ResourceLocation[] IDS={
        model("frag_grenade_body"),model("fire_grenade_body"),model("shock_grenade_body"),model("pull_pin")};
    private static final BakedModel[] MODELS=new BakedModel[4];
    private static final ItemStack[] ICON=new ItemStack[3];
    private static ResourceLocation model(String name){return new ResourceLocation(FieldKit.MOD,"item/"+name);}
    @Mod.EventBusSubscriber(modid=FieldKit.MOD,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class Load {
        @SubscribeEvent public static void register(ModelEvent.RegisterAdditional e) {
            for(var id:IDS)e.register(id);
        }
        @SubscribeEvent public static void baked(ModelEvent.BakingCompleted e) {
            for(int i=0;i<IDS.length;i++)MODELS[i]=e.getModels().get(IDS[i]);
        }
    }
    private static FieldKit.Gesture current;
    private static int start,slot,playerId;
    static final int FINISH=16;
    static void play(FieldKit.Gesture g) {
        var mc=Minecraft.m_91087_();
        var p=mc.f_91074_;
        if(p==null || g.cancel() || !g.kind().pin()){current=null;return;}
        current=g;start=p.f_19797_;slot=p.m_150109_().f_35977_;playerId=p.m_19879_();
        if(g.quick())com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator.fromLocalPlayer(p).aim(false);
    }
    static void update() {
        if(current==null)return;
        var p=Minecraft.m_91087_().f_91074_;
        if(p==null || playerId!=p.m_19879_() || !p.m_6084_() || p.m_5833_() || slot!=p.m_150109_().f_35977_
                || p.f_19797_<start || p.f_19797_-start>=FINISH)current=null;
    }
    static boolean active(){return current!=null;}
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void shooting(com.tacz.guns.api.event.common.GunShootEvent e) {
        if(active() && e.getShooter()==Minecraft.m_91087_().f_91074_)e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void reload(com.tacz.guns.api.event.common.GunReloadEvent e) {
        if(active() && e.getEntity()==Minecraft.m_91087_().f_91074_)e.setCanceled(true);
    }
    static void render(Kind k,boolean ring,PoseStack pose,MultiBufferSource buff,int light) {
        int i=k.ordinal();
        if(i>=ICON.length)return;
        if(ICON[i]==null)ICON[i]=new ItemStack(k.item());
        var mc=Minecraft.m_91087_();
        var model=MODELS[ring?3:i];
        if(model==null) {
            if(!ring)mc.m_91291_().m_269128_(ICON[i],ItemDisplayContext.NONE,light,OverlayTexture.f_118083_,pose,buff,mc.f_91073_,0);
            return;
        }
        mc.m_91291_().m_115143_(ICON[i],ItemDisplayContext.NONE,false,pose,buff,light,OverlayTexture.f_118083_,model);
    }
    static float smooth(float t,float a,float b){return RailRipples.smooth((t-a)/(b-a));}
    private static void arm(RenderHandEvent event,int side,float x,float y,float z,float twist) {
        var mc=Minecraft.m_91087_();
        var p=mc.f_91074_;
        if(p==null || p.m_6144_() || !(mc.m_91290_().m_114382_(p) instanceof PlayerRenderer renderer))return;
        var pose=event.getPoseStack();
        pose.m_85836_();
        try{
            pose.m_252880_(x,y,z);
            pose.m_252781_(new Quaternionf().rotationTo(0,-1,0,side*.52f-x,-.5f-y,-.045f-z).rotateY(twist*side));
            pose.m_85841_(.69f,.95f,.69f);
            pose.m_252880_(.375f*side,-.682f,0);
            if(side==1)renderer.m_117770_(pose,event.getMultiBufferSource(),event.getPackedLight(),p);
            else renderer.m_117813_(pose,event.getMultiBufferSource(),event.getPackedLight(),p);
        } finally {pose.m_85849_();}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void hand(RenderHandEvent e) {
        var mc=Minecraft.m_91087_();
        var p=mc.f_91074_;
        if(current==null || p==null || !mc.f_91066_.m_92176_().m_90612_())return;
        e.setCanceled(true);
        if(e.getHand()!=InteractionHand.MAIN_HAND)return;
        float age=p.f_19797_-start+e.getPartialTick();
        int side=(p.m_5737_()==HumanoidArm.RIGHT)==(current.hand()==InteractionHand.MAIN_HAND)?1:-1;
        float rise=smooth(age,0,2.8f),reach=smooth(age,1,3.65f),pull=smooth(age,4.1f,6.85f);
        float cock=smooth(age,6.4f,8.55f),cast=smooth(age,8.52f,11.15f),returning=smooth(age,11.4f,16);
        float x=side*(.36f-.238f*rise+.038f*pull+.215f*cock-.267f*cast);
        float y=-.60f+.483f*rise+.022f*reach-.034f*pull+.097f*cock+.16f*cast-.7f*returning;
        float z=-.55f-.056f*rise+.115f*cock-.32f*cast;
        float angle=side*(.19f-.17f*rise-.13f*pull+.29f*cock-.56f*cast);
        float rot=side>0?3.141593f-.16f:.16f;
        float away=pull*.272f,drop=smooth(age,6.65f,8.85f);
        float px=-side*(.131f+away),py=.113f+.032f*pull;
        arm(e,side,x+side*.046f,y-.119f,z+.038f,.32f+cast*.65f);
        if(age<8.8f) {
            float tx=x+px-side*(.48f*(1-reach)+.35f*drop+.083f);
            float ty=y+py-.073f-.44f*(1-reach)-.43f*drop;
            arm(e,-side,tx,ty,z+.02f+pull*.043f,.68f-.46f*pull);
        }
        var pose=e.getPoseStack();
        if(age<FieldKit.PULL_TICKS && !GrenadePose.released(p)) {
            for(int i=0;i<2;i++) {
                boolean pin=i==1;
                if(pin && age>=8.7f)continue;
                pose.m_85836_();
                try{
                    pose.m_252880_(x-(pin?side*(away+.36f*drop):0),y+(pin?.032f*pull-.43f*drop:0),z+(pin?.042f*pull:0));
                    pose.m_252781_(new Quaternionf().rotationZ(angle).rotateY(rot).rotateX(.08f+.31f*cock-.55f*cast));
                    if(pin){
                        pose.m_252880_(.137f,.114f,.022f);
                        pose.m_252781_(new Quaternionf().rotationZ(-.37f*pull-2*drop));
                        pose.m_252880_(-.137f,-.114f,-.022f);
                    }
                    pose.m_85841_(.4f,.4f,.4f);
                    render(current.kind(),pin,pose,e.getMultiBufferSource(),e.getPackedLight());
                }finally{pose.m_85849_();}
            }
        }
    }
    public static final class Flight extends EntityRenderer<Grenade> {
        Flight(EntityRendererProvider.Context ctx){super(ctx);}
        @Override public ResourceLocation m_5478_(Grenade entity){return InventoryMenu.f_39692_;}
        @Override public void m_7392_(Grenade entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffer,int light) {
            var mc=Minecraft.m_91087_();
            var cam=mc.f_91063_.m_109153_().m_90583_();
            var location=entity.m_20318_(partial);
            var relative=location.m_82546_(cam);
            double d=relative.m_82553_();
            if(d<.46)return;
            pose.m_85836_();
            try{
                if(d<2.6 && entity.f_19797_<5 && mc.f_91074_!=null && entity.m_19749_()==mc.f_91074_ && mc.f_91066_.m_92176_().m_90612_()){
                    float s=current!=null && current.hand()==InteractionHand.MAIN_HAND?-1:1;
                    if(mc.f_91074_.m_5737_()==HumanoidArm.LEFT)s=-s;
                    double rad=mc.f_91074_.m_146908_()*Math.PI/180;
                    double step=Math.pow((2.6-d)/2.14,2)*s;
                    pose.m_85837_(.17*step*Math.cos(rad),.042*step,.17*step*Math.sin(rad));
                }
                if(entity.f_19797_<4 && entity.m_19749_() instanceof net.minecraft.world.entity.player.Player actor
                    && (actor!=mc.f_91074_ || !mc.f_91066_.m_92176_().m_90612_()))
                    GrenadePose.releaseOffset(actor,pose,location,entity.f_19797_+partial);
                boolean resting=entity.m_20184_().m_82556_()<.012;
                if(!resting)GrenadeLight.trail(entity,relative,entity.trailLimit(location),
                        buffer.m_6299_(net.minecraft.client.renderer.RenderType.m_110502_()),
                        pose.m_85850_().m_252922_());
                pose.m_252880_(0,.088f,0);
                pose.m_252781_(new Quaternionf().rotationXYZ(resting?1.15f:(entity.f_19797_+partial)*.43f,.25f,.36f));
                pose.m_85841_(.37f,.37f,.37f);
                render(entity.kind(),false,pose,buffer,light);
            }finally{pose.m_85849_();}
        }
    }
}

