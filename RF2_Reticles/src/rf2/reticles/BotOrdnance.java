package rf2.reticles;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.extensions.IForgeEntity;
import rf2.reticles.FieldKit.Kind;

/** Per-life kit. Keep spent counts on the bot, not in a transient AI action or on its chosen gun. */
final class BotOrdnance {
    private static final String PIN="rf2:grenades_used",DEVICE="rf2:spiders_used";
    private BotOrdnance(){}
    static boolean tryThrow(ServerLevel level,LivingEntity actor,LivingEntity target,boolean cluster,boolean covered){
        if(!Arena.bot(actor) || actor.m_9236_()!=level || target.m_9236_()!=level
                || !actor.m_6084_() || !Combat.hostile(actor,target))return false;
        var tag=((IForgeEntity)actor).getPersistentData();
        int grenades=tag.m_128451_(PIN),devices=tag.m_128451_(DEVICE);
        double range=actor.m_20270_(target);
        if(range<7 || range>17)return false;
        Kind kind;
        if(!cluster && range<12 && devices<CombatConfig.DRONES.get())kind=Kind.DUEL;
        else if(grenades<CombatConfig.GRENADES.get()){
            kind=covered || !cluster?Kind.SHOCK:grenades%2==0?Kind.FRAG:Kind.FIRE;
        }else return false;
        double radius=kind.spider()?ArmoryRules.value("spider_bomb","radius"):ArmoryRules.value(kind.id,"radius");
        if(range<=radius+2)return false;
        Vec3 start=actor.m_146892_().m_82520_(0,kind.spider()?-.43:-.1,0);
        Vec3 end=target.m_20182_().m_82520_(0,.27,0);
        var near=level.m_6443_(LivingEntity.class,new AABB(start,end).m_82400_(radius+1),
                e->e!=actor && e!=target && e.m_6084_() && !e.m_5833_() && !(e instanceof SpiderBomb));
        for(var e:near){
            if(e.m_20280_(target)<(radius+1)*(radius+1) && !Combat.hostile(actor,e))return false;
        }
        if(kind.spider()){
            var direction=end.m_82546_(start).m_82542_(1,0,1).m_82541_();
            Vec3 ahead=start.m_82549_(direction.m_82490_(2.1));
            if(!free(level,actor,start,ahead,near,.32) || !level.m_45756_(actor,
                    new AABB(start.m_82549_(direction.m_82490_(.4)),ahead).m_82400_(.31)))return false;
            if(!SpiderBomb.launch(level,actor,new ItemStack(kind.item()),direction))return false;
        }else{
            Vec3 toss=trajectory(level,actor,start,end,near);
            if(toss==null)return false;
            var shot=new Grenade(FieldKit.GRENADE.get(),actor,level,kind);
            shot.m_20256_(toss);
            if(!level.m_7967_(shot))return false;
            FieldKit.play(level,start,FieldKit.PIN,.72f,1);
        }
        tag.m_128405_(kind.spider()?DEVICE:PIN,(kind.spider()?devices:grenades)+1);
        FieldKit.play(level,start,FieldKit.CAST,.8f,1);
        return true;
    }
    // Simulate the grenade's actual tick drag/gravity. Test every segment for overhead beams,
    // walls and crossing teammates before committing a projectile or spending a kit item.
    private static Vec3 trajectory(ServerLevel level,LivingEntity actor,Vec3 start,Vec3 end,List<LivingEntity> near){
        Vec3 diff=end.m_82546_(start);
        int ticks=(int)Math.ceil(diff.m_82553_()/.85);
        for(int count=ticks;count<=ticks+4;count+=2){
            double sum=(1-Math.pow(.986,count))/.014;
            Vec3 velocity=diff.m_82520_(0,.052*(count-sum)/.014,0).m_82490_(1/sum);
            if(velocity.m_82553_()>1.12)continue;
            Vec3 p=start,v=velocity;
            boolean clear=true;
            for(int i=0;i<count;i++){
                Vec3 next=p.m_82549_(v);
                if(!free(level,actor,p,next,near,.15)){clear=false;break;}
                p=next;v=v.m_82490_(.986).m_82520_(0,-.052,0);
            }
            if(clear)return velocity;
        }
        return null;
    }
    private static boolean free(ServerLevel level,LivingEntity actor,Vec3 start,Vec3 end,List<LivingEntity> near,double pad){
        if(level.m_45547_(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,actor))
                .m_6662_()!=HitResult.Type.MISS)return false;
        for(var e:near)if(e.m_20191_().m_82400_(pad).m_82371_(start,end).isPresent())return false;
        return true;
    }
}
