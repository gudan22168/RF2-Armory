package rf2.reticles;

import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.modifier.ParameterizedCachePair;
import com.tacz.guns.resource.modifier.custom.RecoilModifier;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.util.time.GunTime;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Pose;
import org.apache.commons.math3.analysis.polynomials.PolynomialSplineFunction;
import java.util.EnumMap;

/** TaCZ keeps one recoil curve for the whole camera. A pair needs one per hand
 * so starting a shot on one side doesn't erase the other side's recovery. */
final class DualRecoil {
    private static final EnumMap<InteractionHand,DualRecoil> shots=new EnumMap<>(InteractionHand.class);
    private final long start=GunTime.nowMillis();
    private final PolynomialSplineFunction pitch,yaw;
    private double lastPitch,lastYaw;

    private DualRecoil(LocalPlayer player,GunData data) {
        float stance=!player.m_6069_() && player.m_20089_()==Pose.SWIMMING ? data.getCrawlRecoilMultiplier() : 1f;
        var cache=IGunOperator.fromLivingEntity(player).getCacheProperty();
        ParameterizedCachePair<?,?> modifier=cache==null ? null : cache.getCache(RecoilModifier.ID);
        float vertical=modifier==null ? stance : (float)modifier.left().eval(stance);
        float horizontal=modifier==null ? stance : (float)modifier.right().eval(stance);
        pitch=data.getRecoil().genPitchSplineFunction(vertical*1.25f);
        yaw=data.getRecoil().genYawSplineFunction(horizontal*1.15f);
    }

    static void fire(LocalPlayer player,InteractionHand hand,GunData data) {
        // Like TaCZ, a new shot before recovery carries the remaining climb forward.
        // Finish sampling that hand even if the next packet arrived between frames.
        if (shots.containsKey(hand)) apply(player);
        shots.put(hand,new DualRecoil(player,data));
    }

    static boolean active() { return !shots.isEmpty(); }
    static void clear() { shots.clear(); }

    private static double sample(PolynomialSplineFunction curve,long ms) {
        return curve!=null && curve.isValidPoint(ms) ? curve.value(ms) : 0;
    }

    static void apply(LocalPlayer player) {
        long now=GunTime.nowMillis();
        double up=0,side=0;
        float viewPitch=player.m_146909_();
        var it=shots.values().iterator();
        while (it.hasNext()) {
            var shot=it.next();
            long ms=now-shot.start;
            if (ms<0) { it.remove(); continue; }
            double pitch=sample(shot.pitch,ms),yaw=sample(shot.yaw,ms);
            // At the vertical limit, only recover the climb actually applied.
            pitch=Math.min(pitch,shot.lastPitch+Math.max(0,90+viewPitch-up));
            up+=pitch-shot.lastPitch;
            side+=yaw-shot.lastYaw;
            shot.lastPitch=pitch;
            shot.lastYaw=yaw;
            if ((shot.pitch==null || !shot.pitch.isValidPoint(ms)) &&
                (shot.yaw==null || !shot.yaw.isValidPoint(ms))) it.remove();
        }
        // Apply deltas so mouse input during recovery is preserved.
        player.m_146926_(Math.max(-90,Math.min(90,viewPitch-(float)up)));
        player.m_146922_(player.m_146908_()-(float)side);
    }
}
