package rf2.reticles;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.client.particle.ThirdPersonMuzzleParticleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Reuse the pack's actual bolt, magazine, cover and belt tracks in third person.
 * Cache node lookups once per model, then restore exactly what TaCZ supplied.
 * A dropped item, a rack, the inventory and an idle third-person gun keep the
 * normal baked mesh. The renderer holds no reference to a world or a player.
 */
public final class FieldPose {
    private final BedrockPart[] parts;
    private final float[] reset;
    private int changed;
    private final ResourceLocation id;
    private Tracks tracks;
    private boolean checked;

    record Tracks(int feedMs,int durationMs,int shotMs,Curve[] reload,Curve[] shoot) {}
    record Curve(int part,boolean rotate,float[] values) {
        void sample(FieldPose pose, float time) {
            int end=values.length-4;
            if(time<=0 || time>=values[end])return;
            int lo=0,hi=end/4;
            while(hi-lo>1) {
                int mid=(lo+hi)>>>1;
                if(values[4*mid]<time)lo=mid;else hi=mid;
            }
            int j=lo*4;
            float f=(time-values[j])/(values[j+4]-values[j]);
            float x=values[j+1]+(values[j+5]-values[j+1])*f;
            float y=values[j+2]+(values[j+6]-values[j+2])*f;
            float z=values[j+3]+(values[j+7]-values[j+3])*f;
            if(x==0&&y==0&&z==0)return;
            var p=pose.capture(part);
            if(p==null)return;
            if(rotate) {p.xRot+=x;p.yRot+=y;p.zRot+=z;}
            else {p.offsetX+=x;p.offsetY+=y;p.offsetZ+=z;}
        }
    }
    private FieldPose(BedrockGunModel model,ResourceLocation gun) {
        id=gun;
        parts=new BedrockPart[]{model.getNode("rf2_action"),model.getNode("magazine"),
            model.getNode("feed_cover"),model.getNode("feed_belt"),model.getNode("rf2_pulse_illuminated"),
            model.getNode("lefthand"),model.getRootNode()};
        reset=new float[parts.length*6];
    }
    public static FieldPose create(BedrockGunModel model,ItemStack stack) {
        var gun=DualPistols.gunId(stack);
        return gun!=null && "rf2".equals(gun.m_135827_()) ? new FieldPose(model,gun) : null;
    }
    private BedrockPart capture(int i) {
        var node=parts[i];
        if(node==null || (changed&(1<<i))!=0)return node;
        int j=i*6;
        reset[j]=node.offsetX;reset[j+1]=node.offsetY;reset[j+2]=node.offsetZ;
        reset[j+3]=node.xRot;reset[j+4]=node.yRot;reset[j+5]=node.zRot;
        changed|=1<<i;
        return node;
    }
    public void restore() {
        while(changed!=0) {
            int i=Integer.numberOfTrailingZeros(changed);
            int j=i*6;
            var node=parts[i];
            node.offsetX=reset[j];node.offsetY=reset[j+1];node.offsetZ=reset[j+2];
            node.xRot=reset[j+3];node.yRot=reset[j+4];node.zRot=reset[j+5];
            changed&=changed-1;
        }
    }
    private static LivingEntity holder(ItemStack stack) {
        var current=ThirdPersonMuzzleParticleManager.currentEntity;
        if(current!=null && current.m_21205_()==stack)return current;
        var local=Minecraft.m_91087_().f_91074_;
        return local!=null && local.m_21205_()==stack ? local : null;
    }
    private static boolean held(ItemDisplayContext ctx) {
        return ctx==ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || ctx==ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
    }
    public static boolean moving(ResourceLocation id,ItemStack stack,ItemDisplayContext ctx) {
        if(!held(ctx) || id==null || !"rf2".equals(id.m_135827_()))return false;
        switch(id.m_135815_()) {
            case "assault_rifle","silenced_smg","sniper_rifle","hmg","nano_gl","wasp" -> {}
            default -> {return false;}
        }
        var owner=holder(stack);
        if(owner==null)return false;
        var op=IGunOperator.fromLivingEntity(owner);
        return op.getSynShootCoolDown()>0 || op.getSynReloadState().getStateType().isReloading();
    }
    public void apply(ItemStack stack,ItemDisplayContext ctx) {
        if(ctx==ItemDisplayContext.FIRST_PERSON_RIGHT_HAND || ctx==ItemDisplayContext.FIRST_PERSON_LEFT_HAND) {
            var mc=Minecraft.m_91087_();
            if(parts[4]!=null && mc.f_91073_!=null) {
                double t=mc.f_91073_.m_46467_()%28+mc.m_91296_();
                capture(4).offsetX+=(float)Math.sin(t*Math.PI/14)*.0785f;
            }
            float age=FieldClient.tossTime();
            if(age>=0 && mc.f_91074_!=null && id.equals(DualPistols.gunId(mc.f_91074_.m_21205_())))cast(age);
            return;
        }
        if(!held(ctx) || parts[0]==null)return;
        var owner=holder(stack);
        if(owner==null)return;
        if(!checked){checked=true;tracks=FieldTracks.lookup(id.m_135815_());}
        if(tracks==null)return;
        var op=IGunOperator.fromLivingEntity(owner);
        var state=op.getSynReloadState();
        if(state.getStateType().isReloading()) {
            var until=state.getStateType().isReloadFinishing()?tracks.durationMs:tracks.feedMs;
            float t=until-state.getCountDown();
            for(var c:tracks.reload)c.sample(this,t);
        } else {
            var left=op.getSynShootCoolDown();
            if(left<=0 || !(stack.m_41720_() instanceof IGun gun))return;
            var info=TimelessAPI.getCommonGunIndex(id);
            if(info.isEmpty())return;
            float t=info.get().getGunData().getShootInterval(owner,gun.getFireMode(stack),stack)-left;
            if(t>0 && t<tracks.shotMs)for(var c:tracks.shoot)c.sample(this,t);
        }
    }
    private void cast(float age) {
        if(parts[5]==null || parts[6]==null)return;
        float alpha=Math.min(1,Math.max(0,Math.min(age/3.5f,(14-age)/9)));
        float amount=alpha*alpha*(3-2*alpha);
        var hand=capture(5);
        hand.offsetX+=.372f*amount;
        hand.offsetY-=.076f*amount;
        hand.offsetZ-=.193f*amount;
        hand.xRot+=.195f*amount;
        hand.yRot+=.365f*amount;
        var root=capture(6);
        root.offsetX-=.067f*amount;
        root.zRot-=.061f*amount;
    }
}
