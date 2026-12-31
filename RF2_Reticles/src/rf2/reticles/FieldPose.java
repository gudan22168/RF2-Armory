package rf2.reticles;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.gameplay.ClientAmmoCount;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.client.particle.ThirdPersonMuzzleParticleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import java.util.WeakHashMap;

/**
 * Reuse the pack's actual bolt, magazine, cover and belt tracks in third person.
 * Cache node lookups once per model, then restore exactly what TaCZ supplied.
 * A dropped item, a rack, the inventory and an idle third-person gun keep the
 * normal baked mesh. The renderer holds no reference to a world or a player.
 */
public final class FieldPose {
    private final BedrockPart[] parts;
    private final BedrockPart timer,guide,carrier;
    private final BedrockPart[] chambers;
    private int chamberMask;
    private org.joml.Quaternionf savedHubRotation;
    private boolean carrierVisible,spareVisible;
    private boolean timerWasVisible,guideWasVisible;
    private final float[] reset;
    private int changed;
    private final ResourceLocation id;
    private Tracks tracks;
    private boolean checked;

    record Tracks(int feedMs,int durationMs,int shotMs,Curve[] reload,Curve[] shoot,Curve[] empty) {}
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
        guide=APFuse.NANO.equals(id)?model.getNode("rf2_guide_illuminated"):null;
        timer=APFuse.NANO.equals(id)?model.getNode("rf2_short_timer"):null;
        carrier=APFuse.NANO.equals(id)?model.getNode("rf2_drum_carrier"):null;
        parts=new BedrockPart[]{model.getNode("rf2_action"),model.getNode("magazine"),
            model.getNode("feed_cover"),model.getNode("feed_belt"),model.getNode("rf2_pulse_illuminated"),
            model.getNode("lefthand"),model.getRootNode(),
            carrier==null?null:model.getAdditionalMagazineNode(),carrier==null?null:model.getNode("rf2_drum_gate"),
            carrier==null?null:model.getNode("rf2_payload"),carrier==null?null:model.getNode("rf2_rotor"),
            carrier==null?null:model.getNode("rf2_carousel")};
        BedrockPart[] sockets=null;
        if(parts[1]!=null && parts[7]!=null && parts[8]!=null && parts[9]!=null && parts[10]!=null && parts[11]!=null){
            sockets=new BedrockPart[6];
            for(int i=0;i<sockets.length;i++){
                sockets[i]=model.getNode("rf2_chamber_"+i);
                if(sockets[i]==null){sockets=null;break;}
            }
        }
        chambers=sockets;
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
    // X enables the full drum. Y disables the spent one. Both channels are
    // authored in the same reload clip, so a cancelled reload needs no timer.
    private void exchange(){
        if(carrier==null || parts[7]==null || parts[8]==null)return;
        var gate=parts[8];
        parts[7].visible=gate.offsetX>.03125f;
        carrier.visible=!(gate.offsetY<-.03125f);
    }
    // The six sockets are ordered counterclockwise in model space. The parent
    // armature flips Y at import, so the next live socket advances by -60 deg.
    // Derive the rest detent from the stack even when the model was never drawn.
    private static final float PITCH=(float)(Math.PI/3);
    private static final WeakHashMap<LivingEntity,Index> drives=new WeakHashMap<>();
    // Numbers only. No player or stack is retained by a map value.
    private static final class Index {
        int amount=-1,slot,detent,incoming=-1;
        double last,seatUntil,start=Double.NEGATIVE_INFINITY;
        double exchangeTick=Double.NEGATIVE_INFINITY;
        float playhead;
        int exchangeSlot;
        org.joml.Vector3f socket;
        void track(LivingEntity who,int loaded){
            int selected=who instanceof Player p?p.m_150109_().f_35977_:-1;
            double now=who.f_19797_+(double)Minecraft.m_91087_().m_91296_();
            boolean reset=amount<0 || selected!=slot || now-last>6 || now<last;
            if(reset || loaded!=amount){
                if(!reset && loaded==amount-1){
                    detent=detent%6+1;
                    start=now;
                    incoming=-1;
                }else{
                    // Both magazines can be visible in one draw, so the new
                    // one enters at the same detent as the departing empty one.
                    if(!reset && incoming>=0 && now<=seatUntil && loaded>amount)incoming=loaded;
                    else{detent=6-loaded;incoming=-1;}
                    start=Double.NEGATIVE_INFINITY;
                }
            }
            last=now;slot=selected;amount=loaded;
        }
        int displayed(LivingEntity who,ItemStack stack,IGun gun,boolean spare){
            if(spare){
                if(incoming<0){
                    // TaCZ's HUD cache includes boxes. Other players' reserves
                    // are private; use a full drum until the held stack syncs.
                    var local=Minecraft.m_91087_().f_91074_;
                    incoming=who==local && !local.m_7500_()
                        ?Math.min(6,amount+Math.max(0,Math.min(6,ClientAmmoCount.getCached(local,stack,gun)))):6;
                }
                seatUntil=last+7;
            }else if(incoming>=0 && (last>seatUntil || amount>=incoming ||
                    !IGunOperator.fromLivingEntity(who).getSynReloadState().getStateType().isReloading())){
                incoming=-1;
            }
            // Bridge the few frames between the authored seat and the inventory
            // packet. This value is visual only and is thrown out on cancellation.
            return incoming<0?amount:incoming;
        }
        float travel(){
            // Short dwell at release, accelerate, brake, then engage the stop.
            // Sample by game time, not by render count (shaders can draw twice).
            float t=(float)(last-start);
            if(t>=5.1f)return 0;
            if(t<.28f)return 1;
            if(t<4.14f){
                float u=(t-.28f)/3.86f;
                return 1-1.018f*u*u*(3-2*u);
            }
            float u=(t-4.14f)/.96f;
            return -.018f*(1-u*u*(3-2*u));
        }
    }
    // The server countdown is stepwise. Interpolating its raw value separately
    // in each render pass made a late tick replay the handoff at the belt.
    static float exchangeTime(LivingEntity who,float elapsed){
        var drive=drives.computeIfAbsent(who,k->new Index());
        int slot=who instanceof Player p?p.m_150109_().f_35977_:-1;
        double now=who.f_19797_+(double)Minecraft.m_91087_().m_91296_();
        float delta=(float)((now-drive.exchangeTick)*50);
        if(delta>300 || delta<0 || slot!=drive.exchangeSlot || elapsed<drive.playhead-400){
            drive.playhead=elapsed<210?0:elapsed;
        }else if(delta>0){
            // Follow the live state with bounded speed correction, never rewind.
            float next=drive.playhead+delta;
            float error=(elapsed+24-next)*.28f;
            next+=Math.max(-delta*.24f,Math.min(delta*.24f,error));
            drive.playhead=Math.max(drive.playhead,Math.min(elapsed+85,next));
        }
        drive.exchangeSlot=slot;
        drive.exchangeTick=now;
        return drive.playhead;
    }
    static org.joml.Vector3f socket(Player p){
        var drive=drives.computeIfAbsent(p,k->new Index());
        if(drive.socket==null)drive.socket=new org.joml.Vector3f(Float.NaN);
        return drive.socket;
    }
    private static Index index(LivingEntity owner,int rounds){
        if(owner==null)return null;
        var drive=drives.computeIfAbsent(owner,k->new Index());
        drive.track(owner,Math.max(0,Math.min(6,rounds)));
        return drive;
    }
    // The incoming drum needs one set of cartridge bases. On an empty
    // exchange both drums overlap, but the discarded shell has no rounds.
    // Tactical exchanges stow the old drum before the new one comes up.
    private void cartridges(ItemStack stack,ItemDisplayContext ctx){
        if(chambers==null || !(stack.m_41720_() instanceof IGun gun))return;
        var hub=capture(9);
        var drum=parts[parts[7].visible?7:1];
        hub.offsetX=drum.offsetX;hub.offsetY=drum.offsetY;hub.offsetZ=drum.offsetZ;
        hub.xRot=drum.xRot;hub.yRot=drum.yRot;hub.zRot=drum.zRot;
        // TaCZ stores the animated first-person twist outside the Euler fields.
        // Borrow it for this draw only. The hub has the same pivot as both drums.
        hub.additionalQuaternion=drum.additionalQuaternion;
        boolean first=ctx==ItemDisplayContext.FIRST_PERSON_RIGHT_HAND || ctx==ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        var owner=held(ctx)?holder(stack):null;
        if(first){
            // TaCZ can keep the previous draw stack for one frame after a
            // server update. Read the main hand once, never the offhand copy.
            var me=Minecraft.m_91087_().f_91074_;
            if(me!=null && (me.m_5737_()==net.minecraft.world.entity.HumanoidArm.RIGHT)==
                    (ctx==ItemDisplayContext.FIRST_PERSON_RIGHT_HAND) && NanoFuse.launcher(me.m_21205_())){
                owner=me;
                stack=me.m_21205_();
            }
        }
        int rounds=Math.max(0,Math.min(6,gun.getCurrentAmmoCount(stack)));
        var motor=index(owner,rounds);
        int detent=motor==null?6-rounds:motor.detent;
        float remaining=motor==null?0:motor.travel();
        if(motor!=null)rounds=motor.displayed(owner,stack,gun,parts[7].visible);
        else if(parts[7].visible)rounds=6;
        if(!carrier.visible && !parts[7].visible)rounds=0;
        // Only the top shell is released. The carrier, dark sockets and live
        // bases turn together, even on the last shot. Never touch the housing.
        float turn=(remaining-detent)*PITCH;
        capture(10).zRot+=turn;
        capture(11).zRot+=turn;
        for(int i=0;i<chambers.length;i++){
            int fromBore=(11-detent-i)%6;
            chambers[i].visible=fromBore<rounds;
        }
    }
    public void restore() {
        if(chambers!=null){
            parts[9].additionalQuaternion=savedHubRotation;
            for(int i=0;i<chambers.length;i++)chambers[i].visible=(chamberMask&(1<<i))!=0;
        }
        if(carrier!=null && parts[7]!=null){
            carrier.visible=carrierVisible;
            parts[7].visible=spareVisible;
        }
        if(timer!=null)timer.visible=timerWasVisible;
        if(guide!=null)guide.visible=guideWasVisible;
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
        if(id==null || !"rf2".equals(id.m_135827_()))return false;
        if(APFuse.NANO.equals(id) && stack.m_41720_() instanceof IGun gun){
            int rounds=gun.getCurrentAmmoCount(stack);
            // TaCZ's shared VBO key distinguishes empty and nonempty, but
            // cannot distinguish five loaded sockets from one, or RF2 parts.
            var motor=held(ctx)?index(holder(stack),rounds):null;
            if(motor!=null && (motor.travel()!=0 || motor.detent%6!=0))return true;
            if(rounds>0 && rounds<6 || NanoGuide.fitted(stack) || NanoFuse.fitted(stack))return true;
        }
        if(!held(ctx))return false;
        switch(id.m_135815_()) {
            case "assault_rifle","silenced_smg","sniper_rifle","hmg","nano_gl","wasp" -> {}
            default -> {return false;}
        }
        var owner=holder(stack);
        if(owner==null)return false;
        var op=IGunOperator.fromLivingEntity(owner);
        return op.getSynShootCoolDown()>0 || op.getSynReloadState().getStateType().isReloading();
    }
    public void apply(ItemStack stack,ItemDisplayContext ctx,PoseStack draw) {
        if(chambers!=null){
            savedHubRotation=parts[9].additionalQuaternion;
            chamberMask=0;
            for(int i=0;i<chambers.length;i++)if(chambers[i].visible)chamberMask|=1<<i;
        }
        pose(stack,ctx,draw);
        if(chambers!=null)cartridges(stack,ctx);
    }
    private void pose(ItemStack stack,ItemDisplayContext ctx,PoseStack draw) {
        if(carrier!=null && parts[7]!=null){
            carrierVisible=carrier.visible;spareVisible=parts[7].visible;
            carrier.visible=true;parts[7].visible=false;
        }
        if(guide!=null){guideWasVisible=guide.visible;guide.visible=NanoGuide.fitted(stack);}
        if(timer!=null){
            timerWasVisible=timer.visible;
            timer.visible=NanoFuse.fitted(stack);
        }
        if(ctx==ItemDisplayContext.FIRST_PERSON_RIGHT_HAND || ctx==ItemDisplayContext.FIRST_PERSON_LEFT_HAND) {
            exchange();
            var mc=Minecraft.m_91087_();
            // Keep the original lower ranging marks clear of the raised glass.
            // Model-space shift only, smoothly weighted by the actual ADS animation.
            boolean guiding=guide!=null && guide.visible && NanoSight.enabled(stack);
            if(timer!=null && (timer.visible || guiding) && mc.f_91074_!=null && parts[6]!=null){
                float aim=com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator.fromLocalPlayer(mc.f_91074_).getClientAimingProgress(mc.m_91296_());
                // Leave a consistent sight window with either upper housing.
                if(aim>0)capture(6).offsetY+=(guiding?.148f:.053f)*aim;
            }
            if(parts[4]!=null && mc.f_91073_!=null) {
                double t=mc.f_91073_.m_46467_()%28+mc.m_91296_();
                // Keep the moving scan bar between the two inset guide lamps.
                float travel=guide!=null && guide.visible?.057f:.0785f;
                capture(4).offsetX+=(float)Math.sin(t*Math.PI/14)*travel;
            }
            float age=FieldClient.tossTime();
            if(age>=0 && mc.f_91074_!=null && id.equals(DualPistols.gunId(mc.f_91074_.m_21205_())))cast(age);
            return;
        }
        if(!held(ctx) || parts[0]==null)return;
        var owner=holder(stack);
        if(owner==null)return;
        if(!checked){checked=true;tracks=chambers==null?FieldTracks.lookup(id.m_135815_()):DrumGrip.CLIP;}
        if(tracks==null)return;
        var op=IGunOperator.fromLivingEntity(owner);
        var state=op.getSynReloadState();
        if(state.getStateType().isReloading()) {
            var until=state.getStateType().isReloadFinishing()?tracks.durationMs:tracks.feedMs;
            float t=until-state.getCountDown();
            var playback=tracks.empty!=null && state.getStateType().isReloadingEmpty()?tracks.empty:tracks.reload;
            if(chambers!=null){
                // The first-person release path is much longer than a player arm.
                // Keep the real latch timing, but attach each drum to the palm.
                t=exchangeTime(owner,t);
                for(var c:playback)if(c.part==0)c.sample(this,t);
                boolean hand=DrumGrip.ready(owner);
                if(hand)t=DrumGrip.carrierTime(t);
                boolean fresh=hand && t>=1080 && t<2052;
                carrier.visible=!hand || t<981 || t>=2052;
                parts[7].visible=fresh;
                DrumGrip.move(t,draw,parts[6],parts[9],capture(fresh?7:1),hand);
            }else{
                for(var c:playback)c.sample(this,t);
                exchange();
            }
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
