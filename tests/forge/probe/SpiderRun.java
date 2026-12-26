package localqa;
import static localqa.Probe.*;
import static localqa.Range.*;
import static localqa.Cs.*;
import java.util.*;
import rf2.reticles.*;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.common.extensions.IForgeEntity;
public final class SpiderRun {
    static SpiderBomb spider,trap;
    static int previous=-1,leap=-1;
    static boolean sawRun,sawLeap,success,landing,switched,collateral;
    static void damage(LivingDamageEvent event){
        var hit=event.getEntity();
        var cause=event.getSource();
        if(hit==p||hit==ally)log("friend HP source "+hit.m_6302_()+" "+event.getAmount()+" source="+cause.m_7640_()+" by="+cause.m_7639_()+" at="+tick);
        if(cause.m_7640_() instanceof SpiderBomb unit){
            if(hit==p||hit==ally||hit==shooter)collateral=true;
            log("spider dealt "+event.getAmount()+" to "+hit.m_19879_()+" shooter="+(cause.m_7639_()==shooter));
            if(unit==spider && hit==opponent && cause.m_7639_()==shooter && event.getAmount()>0)success=true;
        }
    }
    static void run(ServerLevel level,ServerPlayer player)throws Exception{
        if(tick==28){
            start(level,player);
            for(var e:List.of(shooter,opponent,peer,ally)){
                e.m_8061_(EquipmentSlot.MAINHAND,ItemStack.f_41583_);
                set(e,"gunStack",ItemStack.f_41583_);
            }
            p.m_8999_(w,-7,0,1.5,0,0);
        }
        if(tick<28)return;
        position(shooter,tick>136?-26:.5,.5);position(ally,tick>136?-32:tick<=39?-5:2.65,tick<=39?0:10);
        position(opponent,.5,11.5);position(peer,30,30);
        if(tick==39){
            ok((boolean)call(rf("BotOrdnance"),"tryThrow",w,shooter,opponent,false,false),"bot issued one ambush spider");
            var items=w.m_45976_(SpiderBomb.class,shooter.m_20191_().m_82400_(2));
            ok(items.size()==1,"exactly one chassis launched");
            spider=items.get(0);
            p.m_8999_(w,flags.contains("close")?-.9:-1.85,0,flags.contains("close")?10.6:11.2,0,0);
        }
        if(tick>=39 && tick<135 && spider!=null && !spider.m_213877_()){
            int now=spider.phase();
            if(now!=previous){log("bot device "+tick+" phase="+now+" pos="+spider.m_20182_());previous=now;}
            if(now==SpiderBomb.RUN)sawRun=true;
            if(now==SpiderBomb.LEAP)sawLeap=true;
            if(field(spider,"quarry")!=null && field(spider,"quarry")!=opponent)throw new AssertionError("wrong bot target");
        }
        if(tick==136){
            log("target health "+opponent.m_21223_()+" ally "+ally.m_21223_()+" player "+p.m_21223_()+" shooter "+shooter.m_21223_());
            ok(sawRun&&sawLeap&&success&&opponent.m_21223_()<500&&spider.m_213877_(),"bot natural run, leap and attributable detonation");
            ok(!collateral&&(flags.contains("close")||p.m_21223_()>=20)&&ally.m_21223_()==500,"both nearby allied player and bot safe");
            ok(((IForgeEntity)shooter).getPersistentData().m_128451_("rf2:spiders_used")==1,"one persistent debit");
            p.m_21153_(20);p.m_8999_(w,.5,0,-.5,0,0);
        }
        if(tick==144){
            ok((boolean)call(SpiderBomb.class,"launch",w,p,new ItemStack(FieldKit.DUELIST.get()),new Vec3(0,0,1)),"second player spider");
            trap=w.m_45976_(SpiderBomb.class,p.m_20191_().m_82400_(1.5)).get(0);
        }
        if(tick>=145&&tick<256){
            if(!switched&&trap.phase()==SpiderBomb.LEAP){
                ok(field(trap,"quarry")==opponent,"second spider targets blue");
                leap=tick;side(p,B);switched=true;
                log("changing owner during physical leap "+leap);
            }else if(tick==leap+1){
                ok((boolean)field(trap,"disarmed")&&trap.phase()==SpiderBomb.WAIT&&field(trap,"quarry")==null,"actual leap canceled in one tick");
            }else if(switched&&!landing&&trap.m_20096_()&&tick>leap+4){
                ok(!trap.m_213877_() && !(boolean)field(trap,"spent"),"landed intact without a blast");landing=true;
                side(p,R);
                p.m_8999_(w,trap.m_20185_()+1.05,0,trap.m_20189_(),90,0);
                p.m_8061_(EquipmentSlot.MAINHAND,ItemStack.f_41583_);
            }else if(landing&&trap.m_20096_()&&!trap.m_213877_()){
                var tag=new net.minecraft.nbt.CompoundTag();trap.m_7380_(tag);
                ok(tag.m_128471_("RF2Safe"),"owner return does not rearm");
                log("reclaim alive="+p.m_6084_()+" spec="+p.m_5833_()+" held="+p.m_21205_()+" los="+p.m_142582_(trap)+" dist="+p.m_20270_(trap)+" phase="+trap.phase());
                var result=call(trap,"m_6071_",p,InteractionHand.MAIN_HAND);
                log("reclaim="+result);
                ok(result==InteractionResult.CONSUME && trap.m_213877_(),"empty-hand reclaim");
            }
        }
        if(tick==256)ok(landing&&switched&&trap.m_213877_(),"full natural midair swap sequence");
    }
}
