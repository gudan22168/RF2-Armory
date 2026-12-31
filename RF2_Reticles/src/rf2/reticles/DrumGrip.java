package rf2.reticles;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** A short, hand-carried exchange for the external Nano GL rig.
 * Only the current held-item layer can supply a grip. No entity, world,
 * matrix stack or inventory stack is retained between renders. */
public final class DrumGrip {
    private DrumGrip(){}
    static final FieldPose.Tracks CLIP=FieldTracks.nano_gl();
    private static final Vector3f hand=new Vector3f(),target=new Vector3f();
    private static final Matrix4f relative=new Matrix4f();
    private static int owner=Integer.MIN_VALUE;
    private static boolean custom;
    private static Vector3f socket;
    private static final Matrix4f mainHand=new Matrix4f();

    private static float step(float t,float start,float end){
        float u=Math.min(1,Math.max(0,(t-start)/(end-start)));
        return u*u*(3-2*u);
    }
    private static float clock(Player p){
        if(p.m_6069_() || p.m_21255_() || p.m_6144_())return -1;
        var mc=Minecraft.m_91087_();
        if(mc.f_91074_==p && mc.f_91066_.m_92176_().m_90612_())return -1;
        var state=IGunOperator.fromLivingEntity(p).getSynReloadState();
        var type=state.getStateType();
        if(!type.isReloading())return -1;
        return FieldPose.exchangeTime(p,(type.isReloadFinishing()?CLIP.durationMs():CLIP.feedMs())-state.getCountDown());
    }

    public static void animate(Player p,PlayerModel<?> model){
        float t=clock(p);
        if(t<0)return;
        // Draw the rifle in, twist out of the saddle, lower to the belt,
        // lift the replacement against the latch, then return to the foregrip.
        float bring=step(t,35,374)*(1-step(t,2130,2600));
        float reach=step(t,105,367)*(1-step(t,2150,2510));
        float out=step(t,390,640)*(1-step(t,1360,1655));
        float belt=step(t,545,982)*(1-step(t,1080,1545));
        float sweep=step(t,815,980)*(1-step(t,1082,1270));
        float seat=step(t,1485,1608)*(1-step(t,1608,1730));
        float lock=step(t,1800,1970)*(1-step(t,1970,2090));
        var right=model.f_102811_;
        var left=model.f_102812_;
        right.f_104202_+=1.35f*bring;
        right.f_104203_+=(-1.232f-.056f*out-.045f*seat-right.f_104203_)*bring;
        right.f_104204_+=(-.516f+.104f*out-right.f_104204_)*bring;
        right.f_104205_+=(.044f+.103f*out-.046f*lock-right.f_104205_)*bring;
        left.f_104202_-=1.2f*reach*(1-belt);
        left.f_104203_+=(-1.149f+.157f*out+.94f*belt-.049f*seat-left.f_104203_)*reach;
        left.f_104204_+=(.153f-.289f*out-.12f*belt+.29f*sweep+.045f*lock-left.f_104204_)*reach;
        left.f_104205_+=(-.048f-.174f*out+.138f*belt+.082f*sweep+.117f*lock-left.f_104205_)*reach;
        model.f_103374_.m_104315_(left);
        model.f_103375_.m_104315_(right);
    }
    public static boolean active(Player p){return clock(p)>=0;}
    public static void clear(){owner=Integer.MIN_VALUE;custom=false;socket=null;}
    // Track the fixed mounting point relative to the model's *own* right
    // locator. This stays valid as the character turns, crouches or walks.
    public static float support(Player p,PoseStack pose,Vector3f point){
        socket=FieldPose.socket(p);
        var matrix=pose.m_85850_().m_252922_();
        mainHand.set(matrix).invert();
        if(!socket.isFinite())return 0;
        matrix.transformPosition(socket,point);
        // This callback runs before locator() publishes the hand to the gun.
        // Blend in the skeleton's native time, not the carrier's playhead.
        float t=clock(p);
        return step(t,55,166)*(1-step(t,219,352))+
                step(t,858,1034)*(1-step(t,1215,1570));
    }
    public static void locator(Player p,PoseStack pose){
        pose.m_85850_().m_252922_().transformPosition(0,0,0,hand);
        owner=p.m_19879_();custom=true;
    }
    static float carrierTime(float t){
        if(!custom)return t;
        // The native YSM reload lowers the support hand early.
        if(t<585)return t*(981f/585);
        if(t<777)return 981+(t-585)*(99f/192);
        if(t<1110)return 1080+(t-777)*(580f/333);
        if(t<2052)return 1660+(t-1110)*(392f/942);
        return t;
    }
    public static void wrist(Player p,PlayerModel<?> model,PoseStack pose){
        if(clock(p)<0)return;
        pose.m_85836_();
        try{
            model.f_102812_.m_104299_(pose);
            pose.m_85850_().m_252922_().transformPosition(-1.35f/16,10.7f/16,-2.42f/16,hand);
            owner=p.m_19879_();
        }finally{pose.m_85849_();}
    }
    static boolean ready(LivingEntity who){return owner==who.m_19879_();}
    static void move(float t,PoseStack draw,BedrockPart root,BedrockPart hub,BedrockPart drum,boolean held){
        float twist=step(t,337,475)*(1-step(t,1840,2045));
        drum.zRot-=.39f*twist;
        if(!held)return; // Custom skeleton without a player hand: keep the drum in its mount.
        // YSM moves from the waist directly to the foregrip. Leave the
        // palm on its way up, before it crosses the front of the launcher.
        float carry=custom?step(t,258,460)*(1-step(t,1310,1660)):
                step(t,396,572)*(1-step(t,1500,1660));
        if(carry<=0 && (!custom || socket==null))return;
        draw.m_85836_();
        try{
            root.translateAndRotateAndScale(draw);
            hub.translateAndRotateAndScale(draw);
            var latch=draw.m_85850_().m_252922_();
            if(custom && socket!=null){
                latch.transformPosition(1.72f/16,1.47f/16,.18f/16,socket);
                mainHand.transformPosition(socket);
            }
            if(carry<=0)return;
            relative.set(latch).invert().transformPosition(hand,target);
        }finally{draw.m_85849_();}
        if(!target.isFinite() || target.lengthSquared()>3.5f)return;
        drum.offsetX+=target.x*carry;
        drum.offsetY+=(target.y-.27f/16)*carry;
        drum.offsetZ+=(target.z-.18f/16)*carry;
        drum.xRot+=.25f*carry;
        drum.yRot-=.38f*carry;
        // Store the old drum edge-on, then bring up the replacement turned
        // slightly outward. The wrist keeps moving while the belt hides both.
        drum.zRot+=t<1030?.41f*step(t,680,1000):-.39f*(1-step(t,1050,1480));
    }
}
