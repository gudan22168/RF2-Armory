package rf2.reticles;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.model.BedrockGunModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The short-lived, client-only barrel end of one third-person rail trail. */
final class RailMuzzle {
    final LivingEntity shooter;
    private final RailShot ray;
    private final double born;
    private final int life;
    private Vec3 first,point;
    private boolean seen,released;

    RailMuzzle(LivingEntity shooter,RailShot ray,double born,int life) {
        this.shooter=shooter;
        this.ray=ray;
        this.born=born;
        this.life=life;
    }

    // Called once per frame, after the held items have rendered. A culled,
    // swapped or missing gun cannot reattach an old trail to a new pose.
    Vec3 sample() {
        if(!seen)released=true;
        seen=false;
        return point;
    }

    private static Vector3f vec(Vec3 v) {
        return new Vector3f((float)v.f_82479_,(float)v.f_82480_,(float)v.f_82481_);
    }

    private boolean tracking(Vec3 eye,Vec3 look,float age) {
        if(age>=life || eye.m_82557_(ray.start())>4 ||
                look.m_82526_(ray.end().m_82546_(ray.start()).m_82541_())<.98)released=true;
        return !released;
    }

    private void capture(Vec3 p) {
        if(first==null)first=p;
        // Allow breathing and axial recoil. Freeze in world space on a
        // sidestep or a turn, so the original shot cannot sweep the room.
        if(first.m_82557_(p)>.16*.16)released=true;
        else { point=p; seen=true; }
    }

    // The grip is offset from the bore. Find the point on the bore with the
    // same distance to the grip as the target. Rotating it onto the target
    // lines up the entire barrel without displacing the hand.
    private static Quaternionf sight(Vector3f grip,Vector3f tip,Vector3f bore,Vector3f target) {
        target.sub(grip);
        var radial=new Vector3f(tip).sub(grip);
        radial.fma(-radial.dot(bore),bore);
        float z2=target.lengthSquared()-radial.lengthSquared();
        if(!(z2>0) || !Float.isFinite(z2))return null;
        return new Quaternionf().rotationTo(radial.fma((float)Math.sqrt(z2),bore),target);
    }

    static void align(PoseStack pose,BedrockGunModel model,LivingEntity holder,
                      Matrix4f inverseView,Vec3 camera,float partial,RailMuzzle shot) {
        var muzzlePath=model.getMuzzleFlashPosPath();
        var handPath=model.getThirdPersonHandOriginPath();
        if(muzzlePath==null || muzzlePath.isEmpty() || handPath==null || handPath.isEmpty())return;
        // Use TaCZ's actual locators, including animated parents and scale.
        Vector3f grip,tip,bore;
        pose.m_85836_();
        try {
            pose.m_166856_();
            for(var part:handPath)part.translateAndRotateAndScale(pose);
            grip=pose.m_85850_().m_252922_().getTranslation(new Vector3f());
            pose.m_166856_();
            for(var part:muzzlePath)part.translateAndRotateAndScale(pose);
            var barrel=pose.m_85850_().m_252922_();
            tip=barrel.getTranslation(new Vector3f());
            bore=barrel.transformDirection(0,0,-1,new Vector3f()).normalize();
        } finally {
            pose.m_85849_();
        }

        // Keep offsets camera-relative in the float matrices, even near the
        // world border. Reject unrelated preview and invalid model transforms.
        var world=new Matrix4f(inverseView).mul(pose.m_85850_().m_252922_());
        var hand=world.transformPosition(grip,new Vector3f());
        var eye=holder.m_20299_(partial);
        if(!hand.isFinite() || hand.distanceSquared(vec(eye.m_82546_(camera)))>4)return;
        var back=world.invert();
        var look=holder.m_20252_(partial);
        var aim=back.transformDirection(vec(look)).normalize();
        float dot=aim.dot(bore);
        if(!Float.isFinite(dot))return;
        float age=shot==null ? 0 : (float)(holder.m_9236_().m_46467_()+(double)partial-shot.born);
        boolean active=shot!=null && shot.tracking(eye,look,age);
        // Straighten the cross-body rifle carry before shooting. Leave large
        // arm gestures alone when there is no discharge.
        if(!active && dot<.70f)return;
        var carry=new Quaternionf().rotationTo(bore,aim);
        if(dot<.89f)carry=new Quaternionf().slerp(carry,RailRipples.smooth((dot-.70f)/.19f));
        var turn=carry;
        if(active) {
            var target=back.transformPosition(vec(shot.ray.end().m_82546_(camera)));
            turn=sight(grip,tip,bore,target);
            if(turn==null || !turn.isFinite())return;
            turn.slerp(carry,RailRipples.smooth((age-shot.life+3)/3));
            // Push into the shoulder along the rail axis, without lifting
            // the muzzle through the beam or changing first-person recoil.
            float kick=.095f*RailRipples.smooth(age/1.5f)*(1-RailRipples.smooth((age-1.5f)/5));
            var pull=turn.transform(bore).mul(-kick);
            pose.m_252880_(pull.x,pull.y,pull.z);
        }
        pose.m_252880_(grip.x,grip.y,grip.z);
        pose.m_252781_(turn);
        pose.m_252880_(-grip.x,-grip.y,-grip.z);
        if(!active)return;
        pose.m_85850_().m_252922_().transformPosition(tip);
        inverseView.transformPosition(tip);
        if(tip.isFinite())shot.capture(camera.m_82520_(tip.x,tip.y,tip.z));
    }
}
