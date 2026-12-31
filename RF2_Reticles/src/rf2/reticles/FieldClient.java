package rf2.reticles;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.api.entity.IGunOperator;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;
import org.lwjgl.glfw.GLFW;
import rf2.reticles.FieldKit.Kind;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.eventbus.api.EventPriority;

@Mod.EventBusSubscriber(modid=FieldKit.MOD,value=Dist.CLIENT)
public final class FieldClient {
    private static int hold,downSlot=-1;
    private static Kind previous,downKind;
    private static boolean waitForRelease;
    static void endSelection(){hold=0;downSlot=-1;waitForRelease=true;}
    private static boolean physicalPress(){
        var key=((net.minecraftforge.client.extensions.IForgeKeyMapping)CAST).getKey();
        long window=Minecraft.m_91087_().m_91268_().m_85439_();
        int code=key.m_84873_();
        if(code<0)return false;
        return switch(key.m_84868_()){
            case MOUSE -> GLFW.glfwGetMouseButton(window,code)==GLFW.GLFW_PRESS;
            case KEYSYM -> GLFW.glfwGetKey(window,code)==GLFW.GLFW_PRESS;
            default -> CAST.m_90857_();
        };
    }
    static final KeyMapping CAST=new KeyMapping("key.rf2_reticles.cast",GLFW.GLFW_KEY_B,"key.categories.rf2_reticles");
    private static int count;
    private static String label="";
    private static boolean show;
    private static Mode profile;
    private static String quantity="";
    private static long release=-100;
    private static int handSlot=-1;
    public static FireMode trigger(FireMode mode) {
        if(mode!=FireMode.AUTO)return mode;
        var p=Minecraft.m_91087_().f_91074_;
        return p!=null && APFuse.NANO.equals(DualPistols.gunId(p.m_21205_()))?FireMode.SEMI:mode;
    }
    static float tossTime() {
        var mc=Minecraft.m_91087_();
        var p=mc.f_91074_;
        if(p==null || handSlot!=p.m_150109_().f_35977_)return -1;
        long elapsed=p.m_9236_().m_46467_()-release;
        if(elapsed<0 || elapsed>13)return -1;
        return elapsed+mc.m_91296_();
    }
    @Mod.EventBusSubscriber(modid=FieldKit.MOD,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class Load {
        private static final ResourceLocation FAR=new ResourceLocation(FieldKit.MOD,"item/satchel_contact_far");
        private static net.minecraft.client.resources.model.BakedModel far;
        @SubscribeEvent public static void extra(net.minecraftforge.client.event.ModelEvent.RegisterAdditional e){e.register(FAR);}
        @SubscribeEvent public static void loaded(net.minecraftforge.client.event.ModelEvent.BakingCompleted e){
            var model=e.getModels().get(FAR);
            far=model==e.getModelManager().m_119409_()?null:model;
        }
        @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e) {e.register(CAST);}
        @SubscribeEvent public static void models(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(FieldKit.PROJECTILE.get(),ChargeRenderer::new);
            e.registerEntityRenderer(FieldKit.GRENADE.get(),GrenadeView.Flight::new);
            e.registerEntityRenderer(FieldKit.SPIDER.get(),SpiderView::new);
        }
    }
    public static void inspectHeld(){SpiderMotion.begin();}
    static void gesture(FieldKit.Gesture action){
        var p=Minecraft.m_91087_().f_91074_;
        if(p==null)return;
        if(action.kind().pin())GrenadePose.receive(action);
        if(p.m_19879_()!=action.actor())return;
        SpiderMotion.stop();
        if(!action.kind().pin()){
            handSlot=p.m_150109_().f_35977_;release=p.m_9236_().m_46467_();
        }else GrenadeView.play(action);
    }
    static int amount(Player p,Kind k){
        ItemStack off=p.m_21206_();
        var item=k.item();
        int n=off.m_150930_(item)?off.m_41613_():0;
        for(var stack:p.m_150109_().f_35974_)if(stack.m_150930_(item))n+=stack.m_41613_();
        return n;
    }
    static boolean hasStock(Player p){
        if(FieldKit.kind(p.m_21206_())!=null)return true;
        for(var stack:p.m_150109_().f_35974_)if(!stack.m_41619_() && FieldKit.kind(stack)!=null)return true;
        return false;
    }
    static boolean canMount(Player p){
        return p!=null && p.m_6084_() && !p.m_5833_() && FieldKit.directHand(p)==null;
    }
    private static void noStock(Player p){
        p.m_5661_(Component.m_237115_("message.rf2_reticles.no_stock"),true);
    }
    private static Kind equipped(Player p) {
        String value=FieldKit.EQUIPPED.get();
        for(Kind k:FieldKit.TYPES_IN_ORDER)if(k.id.equals(value))return k;
        if(!FieldKit.find(p,Kind.PACK).m_41619_())return Kind.PACK;
        for(Kind k:FieldKit.TYPES_IN_ORDER)if(!FieldKit.find(p,k).m_41619_())return k;
        return Kind.FRAG;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void daze(MovementInputUpdateEvent e) {
        var p=Minecraft.m_91087_().f_91074_;
        if(p==null || e.getEntity()!=p || p.m_5833_() || !p.m_6084_())return;
        var effect=p.m_21124_(FieldKit.SHOCK.get());
        if(effect==null || effect.m_19557_()<=0)return;
        // Only rotate this tick's horizontal vector. Leave key bindings,
        // sprint / sneak scaling, jump, the camera and menu keys untouched.
        var in=e.getInput();
        int phase=(effect.m_19557_()-1)/24;
        int turns=switch(phase%4){case 0,2 -> 2; case 1 -> 1; default -> 3;};
        while(turns-->0) {
            float left=in.f_108566_;
            in.f_108566_=in.f_108567_; in.f_108567_=-left;
            boolean up=in.f_108568_;
            in.f_108568_=in.f_108571_;in.f_108571_=in.f_108569_;
            in.f_108569_=in.f_108570_;in.f_108570_=up;
        }
    }
    private static void tint(net.minecraft.client.gui.GuiGraphics g,int w,int h,float partial) {
        var p=Minecraft.m_91087_().f_91074_;
        if(p==null||!p.m_6084_())return;
        var effect=p.m_21124_(FieldKit.SHOCK.get());
        if(effect==null)return;
        float remaining=effect.m_19557_()-partial;
        float f=RailRipples.smooth(remaining/11f);
        float peak=RailRipples.smooth((remaining-89f)/6f);
        int light=(int)(f*(76+peak*38));
        int dark=(int)(f*(122+peak*16));
        g.m_280509_(0,0,w,h,(light<<24)|0x282779);
        g.m_280024_(0,0,w,h/3,(dark<<24)|0x18245f,0x002053ee);
        g.m_280024_(0,h*2/3,w,h,0x00123275,(dark<<24)|0x191d58);
        if(peak>0)g.m_280509_(0,0,w,h,((int)(peak*58)<<24)|0x8fdfff);
    }
    @SubscribeEvent public static void step(TickEvent.ClientTickEvent event) {
        if(event.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.m_91087_();
        var p=mc.f_91074_;
        boolean pressed=false;
        while(CAST.m_90859_())pressed=true;
        if(waitForRelease){
            // A menu releases KeyMapping even while the physical button is held.
            // Do not turn key repeat or the closing gesture into a quick throw.
            pressed=false;waitForRelease=physicalPress() || CAST.m_90857_();
        }
        show=false;
        profile=null;
        if(p==null || handSlot!=p.m_150109_().f_35977_)handSlot=-1;
        SpiderMotion.update();
        GrenadeView.update();
        GrenadePose.update();
        if(p==null || mc.f_91080_!=null || !p.m_6084_() || p.m_5833_()){
            hold=0;downSlot=-1;return;
        }
        var held=p.m_21205_();
        var use=FieldKit.directHand(p);
        Kind hand=use==null?null:FieldKit.kind(p.m_21120_(use));
        boolean tap=false;
        if(pressed && hold==0){hold=1;downSlot=p.m_150109_().f_35977_;downKind=hand;}
        if(hold>0) {
            // Never reinterpret a held item's gesture after switching hand or slot.
            if(downSlot!=p.m_150109_().f_35977_ || downKind!=hand)endSelection();
            else if(!CAST.m_90857_()){tap=true;hold=0;}
            else if(++hold>=8){
                hold=0;
                if(canMount(p) && !GrenadeView.active()){
                    if(hasStock(p))mc.m_91152_(new LoadoutScreen(equipped(p)));
                    else noStock(p);
                    return;
                }
            }
        }
        if(hand==null && !FieldKit.compatible(p)) {
            if(tap)p.m_5661_(Component.m_237115_("message.rf2_reticles.holdgun"),true);
            return;
        }
        if(hand==null)profile=profile(held);
        // A held throwable takes precedence for a tap. The stored gun slot stays unchanged.
        if(hand!=null && !tap)return;
        Kind k=hand==null?equipped(p):hand;
        int n=amount(p,k);
        if(n!=count || previous!=k || label.isEmpty() || p.f_19797_%10==0){
            label=CAST.m_90863_().getString();
            quantity="×"+n;
            previous=k;count=n;
        }
        show=hand==null && (n>0 || !"auto".equals(FieldKit.EQUIPPED.get()) || hold>0);
        if(!tap)return;
        if(n<=0){
            if(hasStock(p))p.m_5661_(Component.m_237110_("message.rf2_reticles.empty",k.title(),CAST.m_90863_()),true);
            else noStock(p);
        } else if(!FieldKit.busy(p) && !GrenadeView.active()
                && (hand!=null || !IGunOperator.fromLivingEntity(p).getSynReloadState().getStateType().isReloading())){
            SpiderMotion.stop();
            DualPistols.NET.sendToServer(new FieldKit.Cast(k,hand!=null));
        }
    }
    private enum Mode {
        DIRECT("nano_gl.impact",false), BOUNCE("nano_gl.rebound",true), SHORT("nano_gl.short",true),
        SCATTER("mkap97.bounce",false), STICKY("mkap97.sticky",true),
        RIFLE("nicw.rifle",false), LAUNCHER("nicw.launcher",true),
        BURST("assault_rifle.burst",false), AUTO("assault_rifle.auto",true),
        SEMI("silenced_smg.semi",false), RAPID("silenced_smg.auto",true);
        final Component name,compact;
        final boolean alt;
        Mode(String key,boolean secondary){
            name=Component.m_237115_("rf2.gun."+key);
            compact=Component.m_237115_("mode.rf2_reticles."+key);
            alt=secondary;
        }
    }
    private static Mode profile(ItemStack stack){
        var id=DualPistols.gunId(stack);
        if(id==null || !(stack.m_41720_() instanceof IGun gun))return null;
        boolean auto=gun.getFireMode(stack)==FireMode.AUTO;
        return switch(id.m_135815_()){
            case "nano_gl" -> auto?(NanoFuse.fitted(stack)?Mode.SHORT:Mode.BOUNCE):Mode.DIRECT;
            case "mkap97" -> auto?Mode.STICKY:Mode.SCATTER;
            case "nicw" -> Mode.RIFLE;
            case "nicw_gl" -> Mode.LAUNCHER;
            case "assault_rifle" -> auto?Mode.AUTO:Mode.BURST;
            case "silenced_smg" -> auto?Mode.RAPID:Mode.SEMI;
            default -> null; // Buck and incendiary already share a two-magazine HUD.
        };
    }
    static void fitted(net.minecraft.client.gui.GuiGraphics g,String s,int x,int y,int max,int color,boolean center){
        var font=Minecraft.m_91087_().f_91062_;
        int w=font.m_92895_(s);
        float scale=Math.min(1,max/(float)Math.max(w,1));
        var pose=g.m_280168_();pose.m_85836_();
        try {
            pose.m_252880_(center?x-(int)(w*scale*.5f):x,y+Math.round((1-scale)*4),0);
            pose.m_85841_(scale,scale,1);
            g.m_280056_(font,s,0,0,color,true);
        }finally{pose.m_85849_();}
    }
    @SubscribeEvent public static void draw(RenderGuiEvent.Post event) {
        var mc=Minecraft.m_91087_();
        if(mc.f_91074_==null || mc.f_91080_ instanceof LoadoutScreen)return;
        var tick=event.getPartialTick();
        var g=event.getGuiGraphics();
        int height=event.getWindow().m_85446_(),width=event.getWindow().m_85445_();
        tint(g,width,height,tick);
        if(!canMount(mc.f_91074_))return;
        if((!show && profile==null) || mc.f_91066_.f_92062_ || !mc.f_91066_.m_92176_().m_90612_())return;
        if(SniperScope.active(tick)||PrecisionScope.active(tick)||RailScope.active(tick))return;
        var font=mc.f_91062_;
        var frame=new FieldDial(g);
        String modeText=profile==null?"":profile.name.getString();
        // Keep the central strip free for the item name and action bar on a 320-wide GUI.
        int limit=Math.max(57,width/2-105);
        if(profile!=null && font.m_92895_(modeText)>1.25f*limit)modeText=profile.compact.getString();
        int modeWidth=Math.min(font.m_92895_(modeText),limit),my=height-59;
        if(profile!=null) {
            int x=width-15-modeWidth;
            int tint=profile.alt?0xff63dfcb:FieldDial.GOLD;
            frame.plate(x-10,my-4,width-6,my+12,-5,FieldDial.EDGE,0xe20e1114,0xe0000000);
            frame.bar(x-11,my-3,x-8,my+11,-4,tint);
        }
        int key=Math.min(41,Math.max(17,font.m_92895_(label)+10));
        int cut=6+key,right=cut+31+font.m_92895_(quantity);
        int space=Math.max(1,width/2-96);
        boolean offLeft=mc.f_91074_.m_5737_()==net.minecraft.world.entity.HumanoidArm.RIGHT
                && !mc.f_91074_.m_21206_().m_41619_();
        boolean stacked=offLeft && right+9>space-29;
        // At the smallest GUI, the gap between chat and the offhand is 17 units.
        float scale=Math.min(stacked?2f/3f:1f,space/(float)(right+9));
        int y=height-(stacked?32:18);
        if(show){
            frame.plate(6*scale,y-11*scale,right*scale,y+11*scale,7*scale,FieldDial.WHITE,0xe4252423,0xe8000102);
            frame.bar(7*scale,y-10*scale,cut*scale,y+10*scale,6*scale,count==0?0xff53211f:0xff56251f);
            // A thin matching stripe stays visible when the sensors are only one pixel.
            frame.bar(cut*scale,y-10*scale,(cut+(previous.spider()?2:1))*scale,y+10*scale,6*scale,
                    previous.color);
            if(hold>0)frame.bar(6*scale,y+10*scale,(6+(right-6)*hold/8f)*scale,y+12*scale,scale,FieldDial.GOLD);
        }
        frame.finish();
        if(profile!=null)fitted(g,modeText,width-15-modeWidth,my,modeWidth,profile.alt?0xffa1f4e7:0xffffe395,false);
        if(!show)return;
        var pose=g.m_280168_();pose.m_85836_();
        try{
            pose.m_252880_(0,y,0);
            pose.m_85841_(scale,scale,1);
            fitted(g,label,9+key/2,-4,key-5,FieldDial.WHITE,true);
            FieldPanel.glyph(g,previous,cut+6,-8);
            int c=count==0?FieldDial.RED:FieldKit.busy(mc.f_91074_)?0xffaaaba9:FieldDial.GOLD;
            g.m_280488_(font,quantity,cut+24,-4,c);
        }finally{pose.m_85849_();}
    }
    private static final class ChargeRenderer extends EntityRenderer<Satchel> {
        private final ItemRenderer renderer;
        private final ItemStack visual=new ItemStack(FieldKit.CHARGE.get()),sensor=new ItemStack(FieldKit.SENSOR.get());
        private static final Quaternionf[] FLAT={
            new Quaternionf().rotationX((float)Math.PI/2),new Quaternionf().rotationX((float)-Math.PI/2),
            new Quaternionf().rotationY((float)Math.PI),new Quaternionf(),
            new Quaternionf().rotationY((float)-Math.PI/2),new Quaternionf().rotationY((float)Math.PI/2)};
        ChargeRenderer(EntityRendererProvider.Context context){super(context);renderer=context.m_174025_();}
        @Override public ResourceLocation m_5478_(Satchel entity){return InventoryMenu.f_39692_;}
        @Override public void m_7392_(Satchel s,float yaw,float partial,PoseStack pose,MultiBufferSource buffer,int light) {
            int side=s.side();
            var mc=Minecraft.m_91087_();
            // At spawn a thrown item is effectively at the eye ray. Keep a
            // near-field model out of the camera. Visual correction only.
            float travel=0;
            if(side<0 && mc.f_91066_.m_92176_().m_90612_()) {
                var eye=mc.f_91063_.m_109153_().m_90583_();
                double dist=s.m_20318_(partial).m_82546_(eye).m_82553_();
                if(dist<.53)return;
                if(mc.f_91074_!=null && s.f_19797_<5 && dist<3.2 &&
                        (s.m_19749_()==mc.f_91074_ || FieldClient.tossTime()>=0))
                    travel=(float)((3.2-dist)/2.67);
            }
            pose.m_85836_();
            try {
                if(travel>0) {
                    double yawRad=mc.f_91074_.m_146908_()*Math.PI/180;
                    double reach=travel*travel*(FieldClient.tossTime()>=0?.36:-.31);
                    pose.m_85837_(Math.cos(yawRad)*reach,-.24*travel,Math.sin(yawRad)*reach);
                }
                pose.m_252781_(side<0?new Quaternionf().rotationXYZ((s.f_19797_+partial)*.42f,yaw*.0174533f,0):FLAT[side]);
                pose.m_85841_(.56f,.56f,.56f);
                // A seated panel beyond eight blocks is usually under 32 px high.
                // Keep the same outline, front stamp, depth and actual hit volume.
                if(side>=0 && s.contact() && Load.far!=null && mc.f_91063_.m_109153_().m_90583_().m_82557_(s.m_20182_())>64){
                    renderer.m_115143_(sensor,ItemDisplayContext.NONE,false,pose,buffer,light,OverlayTexture.f_118083_,Load.far);
                }else renderer.m_269128_(s.contact()?sensor:visual,ItemDisplayContext.NONE,light,OverlayTexture.f_118083_,pose,buffer,s.m_9236_(),s.m_19879_());
            } finally {pose.m_85849_();}
            super.m_7392_(s,yaw,partial,pose,buffer,light);
        }
    }
}
