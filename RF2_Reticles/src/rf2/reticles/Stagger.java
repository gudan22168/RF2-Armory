package rf2.reticles;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.IdentityHashMap;

/** Six server ticks of footwork. Never clear a mob's target, teleport it, or turn its AI off. */
@Mod.EventBusSubscriber(modid=FieldKit.MOD)
public final class Stagger {
    private record Step(ServerLevel level, Vec3 direction, long until, double speed, int duration) {}
    private static final IdentityHashMap<Mob,Step> steps=new IdentityHashMap<>();
    private static boolean grounded(Mob m){
        return m.m_6084_() && !m.m_21525_() && !m.m_20159_() && !m.m_20160_() && m.m_20096_()
                && !m.m_20072_() && !m.m_20077_() && !m.m_21255_() && !m.m_5803_();
    }
    private static boolean clear(Mob m,Vec3 delta) {
        var level=m.m_9236_();
        var box=m.m_20191_().m_82383_(delta);
        if(!level.m_45756_(m,box) || level.m_46855_(box))return false;
        BlockPos pos=BlockPos.m_274446_(m.m_20182_().m_82549_(delta).m_82520_(0,.02,0));
        var base=pos.m_7495_();
        return level.m_8055_(base).m_60783_(level,base,Direction.UP)
                && !level.m_8055_(pos).m_204336_(BlockTags.f_13076_);
    }
    static void kick(LivingEntity target,Vec3 origin,float strength){
        if(!(target instanceof Mob mob) || !(mob instanceof Enemy) || !(mob.m_9236_() instanceof ServerLevel level)
            || !(mob.m_21573_() instanceof GroundPathNavigation) || mob.m_21233_()>80 || !grounded(mob))return;
        Vec3 facing=mob.m_20154_().m_82542_(1,0,1).m_82541_();
        if(facing.m_82556_()<.1)facing=origin.m_82546_(mob.m_20182_()).m_82542_(1,0,1).m_82541_();
        if(facing.m_82556_()<.1)return;
        int sign=((mob.m_19879_()+(int)level.m_46467_())&1)==0?1:-1;
        var side=new Vec3(-facing.f_82481_*sign,0,facing.f_82479_*sign);
        Vec3 back=facing.m_82490_(-1);
        int duration=ArmoryRules.ticks("shock_grenade","stagger_ticks");
        if(duration==0)return;
        double speed=.135+.096*strength;
        for(Vec3 direction:new Vec3[]{side,side.m_82490_(-1),back}){
            if(!clear(mob,direction.m_82490_(.36)) || !clear(mob,direction.m_82490_(speed*Math.max(1,duration-1))))continue;
            mob.m_21573_().m_26573_();
            steps.put(mob,new Step(level,direction,level.m_46467_()+duration,speed,duration));
            return;
        }
    }
    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent e){
        if(e.phase!=TickEvent.Phase.END || !(e.level instanceof ServerLevel level) || steps.isEmpty())return;
        var it=steps.entrySet().iterator();
        while(it.hasNext()){
            var pair=it.next();
            var mob=pair.getKey();var step=pair.getValue();
            if(step.level!=level)continue;
            long left=step.until-level.m_46467_();
            if(left<=0 || mob.m_9236_()!=level || !grounded(mob) || !clear(mob,step.direction.m_82490_(.35))){
                it.remove();continue;
            }
            mob.m_21573_().m_26573_();
            Vec3 v=step.direction.m_82490_(step.speed*(.39+.61*left/step.duration));
            mob.m_20334_(v.f_82479_,mob.m_20184_().f_82480_,v.f_82481_);
            mob.f_19812_=true;
        }
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload e){
        if(e.getLevel() instanceof ServerLevel l)steps.values().removeIf(s->s.level==l);
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent e){steps.clear();}
    private Stagger(){}
}
