package rf2.reticles;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.input.InspectKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import rf2.reticles.FieldKit.Kind;

/** Local hand pose. Never exchanges a game packet, swings the arm or consumes the item. */
final class SpiderMotion {
    static final float END=3.34f;
    private static SpiderMotion current;
    private static boolean down;
    private final LocalPlayer owner;
    private final InteractionHand hand;
    private final Kind kind;
    private final int slot,side;
    private final long start;
    private final SoundInstance sound;

    private SpiderMotion(LocalPlayer player,InteractionHand hand,Kind kind){
        owner=player;
        this.kind=kind;
        this.hand=hand;
        slot=player.m_150109_().f_35977_;
        side=arm(player,hand);
        sound=new SimpleSoundInstance(FieldKit.SERVO.get().m_11660_(),SoundSource.PLAYERS,.62f,1,
            SoundInstance.m_235150_(),false,0,SoundInstance.Attenuation.NONE,0,0,0,true);
        start=System.nanoTime();
    }
    private static int arm(LocalPlayer p,InteractionHand hand){
        return (p.m_5737_()==HumanoidArm.RIGHT)==(hand==InteractionHand.MAIN_HAND)?1:-1;
    }
    private static boolean allowed(Minecraft mc,LocalPlayer p){
        return p!=null && mc.f_91080_==null && mc.m_91265_()==null && !mc.m_91104_() &&
            p.m_6084_() && !p.m_5833_() && !p.m_6117_() && !p.m_5803_() && !GrenadeView.active() && !FieldKit.busy(p);
    }
    static void begin(){
        var mc=Minecraft.m_91087_();
        var p=mc.f_91074_;
        if(!allowed(mc,p) || down || current!=null)return;
        var hand=FieldKit.directHand(p);
        if(hand==null)return;
        Kind kind=FieldKit.kind(p.m_21120_(hand));
        if(kind==null || !kind.spider())return;
        down=InspectKey.INSPECT_KEY.m_90857_();
        current=new SpiderMotion(p,hand,kind);
        mc.m_91106_().m_120367_(current.sound);
    }
    static void stop(){
        if(current!=null){
            Minecraft.m_91087_().m_91106_().m_120399_(current.sound);
            current=null;
        }
    }
    private float time(){return (System.nanoTime()-start)*1.0e-9f;}
    private boolean valid(Minecraft mc){
        var p=mc.f_91074_;
        return p==owner && allowed(mc,p) && p.m_150109_().f_35977_==slot && FieldKit.directHand(p)==hand
            && arm(p,hand)==side && FieldKit.kind(p.m_21120_(hand))==kind;
    }
    static boolean closeUp(){
        return current!=null && Minecraft.m_91087_().f_91066_.m_92176_().m_90612_()
            && current.valid(Minecraft.m_91087_()) && current.time()<END;
    }
    static void update(){
        if(down && !InspectKey.INSPECT_KEY.m_90857_())down=false;
        if(current!=null && (!current.valid(Minecraft.m_91087_()) || current.time()>=END))stop();
    }
    static Pose pose(ItemStack stack,ItemDisplayContext type){
        var m=current;
        if(m==null || !m.valid(Minecraft.m_91087_()) || FieldKit.kind(stack)!=m.kind)return null;
        boolean first=type==ItemDisplayContext.FIRST_PERSON_RIGHT_HAND || type==ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        boolean right=type==ItemDisplayContext.FIRST_PERSON_RIGHT_HAND || type==ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        if(right!=(m.side>0))return null;
        // In third person the stack must be the local player's actual held object.
        if(!first && stack!=m.owner.m_21120_(m.hand))return null;
        float t=m.time();
        return t>=0 && t<END?new Pose(t,m.side,first):null;
    }
    private static float ease(float t,float a,float b){return GrenadeView.smooth(t,a,b);}
    private static float beat(float t,float a,float b,float c){
        return ease(t,a,b)*(1-ease(t,b,c));
    }
    private static float hop(float t,float a,float b){
        float u=(t-a)/(b-a);
        return u<=0 || u>=1?0:4*u*(1-u);
    }
    static final class Pose {
        final float fold,up,step,left,right,back,wave,wink,blink,turn,pitch,roll,slide,jump;
        final int side;
        final boolean first;
        Pose(float t,int sign,boolean fp){
            side=sign;first=fp;
            up=ease(t,0,.46f)*(1-ease(t,2.98f,END));
            float ask=beat(t,.045f,.32f,.65f),greet=beat(t,1.80f,2.02f,2.24f);
            float a=hop(t,.68f,1.10f),b=hop(t,1.27f,1.75f),c=hop(t,2.30f,2.89f);
            float squat=beat(t,.45f,.66f,.75f)+beat(t,1.04f,1.15f,1.33f)
                     +beat(t,1.68f,1.78f,1.94f)+beat(t,2.08f,2.27f,2.38f)+beat(t,2.82f,2.94f,3.08f);
            float tick=beat(t,.18f,.24f,.31f)+beat(t,.80f,.88f,.96f)+beat(t,1.40f,1.46f,1.55f)
                    +beat(t,1.92f,1.98f,2.05f)+beat(t,2.03f,2.09f,2.19f);
            float sway=sign*(a-b);
            step=sign*(ease(t,.63f,.93f)-2*ease(t,1.20f,1.55f)+ease(t,1.72f,2f));
            wave=beat(t,1.84f,1.98f,2.20f);
            float lead=beat(t,.62f,.78f,1.07f)+.17f*a;
            float trail=beat(t,1.22f,1.39f,1.70f)+.17f*b;
            left=(sign>0?lead:trail)+c*.38f+wave*.87f;
            right=(sign>0?trail:lead)+c*.38f+wave*.87f;
            back=.43f*(a+b)+.71f*c;
            slide=.069f*step+.012f*sway;
            jump=.075f*(a+b)+.133f*c-.032f*squat+.013f*tick;
            fold=.53f*(1-up)+up*(.10f+.29f*squat+.41f*c);
            turn=sign*(.17f*ask-.21f*greet+6.2831853f*ease(t,2.29f,2.84f))+.31f*step;
            roll=sign*(.34f*ask-.29f*greet+.19f*c-.19f*beat(t,2.80f,2.98f,3.21f))-.32f*sway;
            pitch=-.055f*up+.17f*squat+.086f*tick-.126f*(a+b)-.22f*c;
            blink=beat(t,.44f,.50f,.57f)+beat(t,2.18f,2.26f,2.32f);
            wink=beat(t,2.83f,2.92f,3.08f);
        }
        void transform(PoseStack p){
            // Undo the item's tilted carry transform gradually. Return to the exact
            // model orientation at both ends, including left-handed rendering.
            var q=new Quaternionf();
            if(first){
                p.m_252781_(q.rotationXYZ(.17453293f,-side*.34906585f,side*.08726646f).conjugate()
                    .slerp(new Quaternionf(),1-up));
                // The JSON display transform already contains a .59 scale.
                p.m_252880_((-side*.39f*up+slide)/.59f,(.131f*up+jump)/.59f,.026f*up);
                float scale=1+.14f*up;
                p.m_85841_(scale,scale,scale);
            }else p.m_252880_(slide*.68f,.10f*up+jump*.87f,0);
            p.m_252781_(q.rotationYXZ(turn,pitch,roll));
        }
        float lift(int leg){return leg==0?right:leg==1?left:back;}
        float lens(float x){
            return 1-.94f*Math.max(blink,x*side>.55f?wink:0);
        }
    }
}
