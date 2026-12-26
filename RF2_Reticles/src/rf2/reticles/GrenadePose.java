package rf2.reticles;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Matrix4f;
import java.util.IdentityHashMap;
import java.util.Map;

import static rf2.reticles.GrenadeView.smooth;

/** Use the server's same start and cancel cues on vanilla player models.
 * Both sleeves follow their arms. Never replace equipment in the inventory. */
public final class GrenadePose {
    private record Action(FieldKit.Kind kind,HumanoidArm arm,int tick,int slot,boolean released) {}
    private static final Map<Player,Action> active=new IdentityHashMap<>();
    static void receive(FieldKit.Gesture g) {
        var level=Minecraft.m_91087_().f_91073_;
        if(level==null || !(level.m_6815_(g.actor()) instanceof Player p))return;
        if(g.cancel()){active.remove(p);return;}
        var hand=g.hand()==InteractionHand.MAIN_HAND?p.m_5737_():p.m_5737_().m_20828_();
        active.put(p,new Action(g.kind(),hand,p.f_19797_,p.m_150109_().f_35977_,false));
    }
    // A spawn packet can land between two renders of the same tick. Transfer
    // the prop immediately while letting both arms finish their follow-through.
    static void launched(Player p,int ordinal) {
        var a=active.get(p);
        if(a!=null && a.kind.ordinal()==ordinal && !a.released)
            active.put(p,new Action(a.kind,a.arm,a.tick,a.slot,true));
    }
    static boolean released(Player p) {
        var a=active.get(p);
        return a!=null && a.released;
    }
    static void update() {
        if(active.isEmpty())return;
        var mc=Minecraft.m_91087_();
        active.entrySet().removeIf(entry->{
            var p=entry.getKey();var a=entry.getValue();
            int elapsed=p.f_19797_-a.tick;
            return p.m_9236_()!=mc.f_91073_ || !p.m_6084_() || p.m_5833_() || p.m_213877_()
                    || elapsed<0 || elapsed>=GrenadeView.FINISH || (p==mc.f_91074_&&a.slot!=p.m_150109_().f_35977_);
        });
    }
    public static boolean active(Player p) {
        if(active.isEmpty() || !active.containsKey(p) || p.m_6069_() || p.m_21255_() || p.m_6144_())return false;
        // Vanilla's first-person sleeve helper also calls PlayerModel.setupAnim.
        // Its hand transform is already driven independently by GrenadeView.
        var mc=Minecraft.m_91087_();
        return p!=mc.f_91074_ || !mc.f_91066_.m_92176_().m_90612_();
    }
    private static void rotate(ModelPart arm,float x,float y,float z,float amount){
        arm.f_104203_+=(x-arm.f_104203_)*amount;
        arm.f_104204_+=(y-arm.f_104204_)*amount;
        arm.f_104205_+=(z-arm.f_104205_)*amount;
    }
    public static void animate(Player p,PlayerModel<?> model){
        var a=active.get(p);
        float t=p.f_19797_-a.tick+Minecraft.m_91087_().m_91296_();
        int s=a.arm==HumanoidArm.RIGHT?-1:1;
        float reach=smooth(t,.1f,3),pull=smooth(t,4.1f,6.85f),back=smooth(t,6.4f,8.55f);
        float throwOut=smooth(t,8.52f,11.15f),recover=smooth(t,11.6f,GrenadeView.FINISH);
        float aim=Math.max(-.55f,Math.min(.65f,model.f_102808_.f_104203_));
        float turn=model.f_102808_.f_104204_*.35f;
        var hand=s<0?model.f_102811_:model.f_102812_;
        var other=s>0?model.f_102811_:model.f_102812_;
        rotate(hand,-1.13f-.12f*reach-1.55f*back+1.26f*throwOut+aim*throwOut,
                turn+s*(.20f+.15f*reach-.34f*back+.24f*throwOut),s*.23f*(back-throwOut),
                smooth(t,0,1.75f)*(1-recover));
        rotate(other,-1.45f-.06f*pull+.75f*back+.61f*throwOut,turn-s*(.39f-.52f*pull),
                s*.12f*pull,reach*(1-recover));
        model.f_103374_.m_104315_(model.f_102812_);
        model.f_103375_.m_104315_(model.f_102811_);
    }
    private static void palm(PlayerModel<?> model,HumanoidArm arm,PoseStack pose,int sign){
        var bone=sign<0?model.f_102811_:model.f_102812_;
        model.m_6002_(arm,pose);
        pose.m_252880_(sign*.036f,.716f,-.036f);
        pose.m_252781_(new Quaternionf().rotationZYX(bone.f_104205_,bone.f_104204_,bone.f_104203_).conjugate());
    }
    static void releaseOffset(Player p,PoseStack pose,net.minecraft.world.phys.Vec3 location,float t){
        var a=active.get(p);
        if(a==null || t>=4)return;
        double yaw=Math.toRadians(p.m_146908_());
        double strength=1-smooth(t,.3f,4);
        double x=(a.arm==HumanoidArm.RIGHT?-.19:.19)*strength;
        double sin=Math.sin(yaw),cos=Math.cos(yaw);
        double forward=(location.f_82481_-p.m_20189_())*cos-(location.f_82479_-p.m_20185_())*sin;
        // The logical projectile starts at the eye. Connect the first visible
        // frame to the extended hand, without changing the collision path.
        double extension=Math.max(0,.68-forward)*strength;
        pose.m_85837_(x*cos-extension*sin,-.34*strength,x*sin+extension*cos);
    }
    public static void draw(Player p,PlayerModel<?> model,PoseStack pose,MultiBufferSource buffers,int light,float partial){
        var a=active.get(p);
        float t=p.f_19797_-a.tick+partial;
        if(a.released || t<0 || t>=FieldKit.PULL_TICKS)return;
        int s=a.arm==HumanoidArm.RIGHT?-1:1;
        float pull=smooth(t,4.1f,5.9f);
        Vector3f grip=null;
        if(pull>0 && t<7.4f) {
            pose.m_85836_();
            try {
                palm(model,a.arm.m_20828_(),pose,-s);
                grip=pose.m_85850_().m_252922_().transformPosition(new Vector3f(s*.025f,-.065f,-.064f));
            } finally {pose.m_85849_();}
        }
        pose.m_85836_();
        try{
            palm(model,a.arm,pose,s);
            pose.m_252880_(-s*.035f,-.077f,-.026f);
            pose.m_252781_(new Quaternionf().rotationX((float)Math.PI).rotateY(s>0?(float)Math.PI:0));
            pose.m_85841_(.44f,.44f,.44f);
            GrenadeView.render(a.kind,false,pose,buffers,light);
            if(t<7.4f){
                if(grip!=null){
                    // Move the ring's actual pivot from the shell onto the other glove.
                    new Matrix4f(pose.m_85850_().m_252922_()).invert().transformPosition(grip);
                    float x=.3425f,y=.284375f,z=.055f;
                    pose.m_252880_(x+pull*(grip.x-x),y+pull*(grip.y-y),z+pull*(grip.z-z));
                    pose.m_252781_(new Quaternionf().rotationZ(-pull*.25f));
                    pose.m_252880_(-x,-y,-z);
                }
                GrenadeView.render(a.kind,true,pose,buffers,light);
            }
        }finally{pose.m_85849_();}
    }
}

