package rf2.reticles;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageTypes;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;

/** Short-lived, server-only coordination for spiders approaching the same living target.
 * No tags on mobs, no timer persisted to a save, and no per-tick world scan.
 * Neither the key nor the slot keeps a player, chunk, or level loaded. */
final class SpiderVolley {
    // In MC 1.20.1 an equal hit is rejected while invulnerableTime > 10.
    // Leave three extra ticks after a spider hit for movement and tick ordering.
    private static int spacing(){return ArmoryRules.ticks("spider_bomb","spacing_ticks");}
    private static final int PROTECTED=10;
    private static final WeakHashMap<LivingEntity,Slot> slots=new WeakHashMap<>();
    private static final class Slot {
        WeakReference<SpiderBomb> leader;
        long ready,expires;
        boolean occupied(SpiderBomb candidate,LivingEntity target) {
            var first=leader==null?null:leader.get();
            return first!=null && first!=candidate && first.committedTo(target)
                && expires>=target.m_9236_().m_46467_();
        }
    }
    private static int delay(LivingEntity target,Slot slot){
        long now=target.m_9236_().m_46467_();
        int remaining=slot==null?0:(int)Math.max(0,Math.min(spacing(),slot.ready-now));
        // Also respect recent non-spider damage. Never shorten or clear the victim's timer.
        int vanilla=target.f_19802_-PROTECTED;
        if(vanilla<=0)return remaining;
        // Suffocation repeats at the exact vanilla hurt interval. Waiting for
        // a fully free tick here would never finish. Vanilla can accept the
        // excess damage of a stronger hit. Preserve our own volley spacing
        // and never write to hurtTime, invulnerableTime or lastHurt.
        var last=target.m_21225_();
        if(last!=null && last.m_276093_(DamageTypes.f_268612_)
                && ArmoryRules.value("spider_bomb","damage")>1)return remaining;
        return Math.max(remaining,vanilla+2);
    }
    static boolean busy(SpiderBomb candidate,LivingEntity target){
        var slot=slots.get(target);
        return slot!=null && slot.occupied(candidate,target);
    }
    static boolean onTime(SpiderBomb candidate,LivingEntity target,int eta){
        var slot=slots.get(target);
        if(slot!=null && slot.occupied(candidate,target))return false;
        int remaining=delay(target,slot);
        if(remaining>eta)return false;
        if(remaining>0 && eta>0){
            // Don't commit to an old eye position during the strongest part of a launch.
            double dy=target.m_20186_()-target.f_19855_;
            double dx=target.m_20185_()-target.f_19854_,dz=target.m_20189_()-target.f_19856_;
            if(Math.abs(dy)>.11 || dx*dx+dz*dz>.09 || target.m_20184_().m_165925_()>.09)
                return remaining<=2;
        }
        return true;
    }
    static boolean reserve(SpiderBomb candidate,LivingEntity target,int eta){
        if(!onTime(candidate,target,eta))return false;
        var slot=slots.computeIfAbsent(target,k->new Slot());
        slot.leader=new WeakReference<>(candidate);
        // A non-ticking chunk must not reserve a victim indefinitely.
        slot.expires=target.m_9236_().m_46467_()+spacing()+2;
        return true;
    }
    static void landed(LivingEntity target){
        // Only record successful hits. Splash can also protect a different group's target.
        if(target.m_6084_())slots.computeIfAbsent(target,k->new Slot()).ready=target.m_9236_().m_46467_()+spacing();
        else slots.remove(target);
    }
    private SpiderVolley(){}
}
