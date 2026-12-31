package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import static localqa.Bench.*;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.*;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.resource.modifier.AttachmentCacheProperty;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import rf2.reticles.NanoFuse;

/** One manufactured part and the same two named launchers throughout six
 * native shots. No QA code edits the part tag or the projectile timer. */
final class TwinTrial {
    static final int[] rounds={3,5};
    static int first,release,impact;
    static ItemEntity dropped;

    static void part(int installed){
        int total=parts();
        for(int slot=0;slot<2;slot++){
            var s=get(slot);
            if(NanoFuse.fitted(s))total++;
            var gun=IGun.getIGunOrNull(s);
            ok(gun!=null && s.m_41786_().getString().equals(slot==0?"Alpha":"Bravo")
                    && gun.getCurrentAmmoCount(s)==rounds[slot] && NanoFuse.fitted(s)==(slot==installed),
                    "launcher "+slot+" rounds="+rounds[slot]+" fitted="+(slot==installed));
        }
        ok(total==1,"one part in circulation");
    }
    static void work(int phase)throws Exception{
        place(w,ORIGIN);open(w,ORIGIN,p);
        if(phase==0){
            supply(1);buy("MAKE",-1,1);part(-1);
            buy("FIT",0,1);part(0);
        }else if(phase==2){
            var before=IGun.getIGunOrNull(get(0)).getFireMode(get(0));
            buy("REMOVE",0,1);part(-1);
            ok(IGun.getIGunOrNull(get(0)).getFireMode(get(0))==before,"old launcher retained its mode");
            buy("FIT",1,1);part(1);
        }else{
            buy("REMOVE",1,1);part(-1);
        }
        p.m_6915_();w.m_7471_(ORIGIN,false);
    }
    static void hold(int slot,FireMode mode){
        p.m_150109_().f_35977_=slot;
        var held=p.m_21205_();
        var gun=IGun.getIGunOrNull(held);
        gun.setFireMode(held,mode);
        var data=TimelessAPI.getCommonGunIndex(gun.getGunId(held)).orElseThrow().getGunData();
        var op=IGunOperator.fromLivingEntity(p);
        op.initialData();op.draw(p::m_21205_);
        var props=new AttachmentCacheProperty();props.eval(held,data);op.updateCacheProperty(props);
    }
    static void run(ServerLevel level,ServerPlayer actor)throws Exception{
        if(tick==24){
            setup(level,actor);
            p.m_7292_(new MobEffectInstance(MobEffects.f_19606_,1200,4,false,false,false));
            clear();
            var b=FuseTrial.gun(false,FireMode.AUTO).m_41777_();
            var a=FuseTrial.gun(false,FireMode.AUTO);
            a.m_41714_(Component.m_237113_("Alpha"));
            IGun.getIGunOrNull(a).setCurrentAmmoCount(a,3);
            p.m_150109_().m_6836_(1,b);
        }
        if(tick<31)return;
        int phase=(tick-31)/84,frame=(tick-31)%84,slot=phase%2;
        if(phase==6){
            p.m_8999_(level,.5,0,1.5,0,37);
            work(phase);
            ok(rounds[0]==0 && rounds[1]==2 && parts()==1 && FuseTrial.blasts.size()==6,"six shots, one returned part, six explosions");
            done=true;log("PASS");return;
        }
        int installed=phase<2?0:1;
        boolean direct=phase>=4;
        if(frame==0){
            p.m_8999_(level,.5,0,1.5,0,37);
            if(phase==0 || phase==2)work(phase);
            part(installed);
            hold(slot,direct?FireMode.SEMI:FireMode.AUTO);
            first=-1;FuseTrial.shot=null;
        }
        int now=(int)level.m_46467_();
        if(frame==27){
            release=now;
            var held=p.m_21205_();var gun=IGun.getIGunOrNull(held);
            var result=IGunOperator.fromLivingEntity(p).shoot(()->37f,()->0f);
            rounds[slot]--;
            ok(result==ShootResult.SUCCESS && FuseTrial.shot!=null && gun.getCurrentAmmoCount(held)==rounds[slot],
                    "shot "+phase+" fired by "+held.m_41786_().getString());
            gun.setFireMode(held,direct?FireMode.AUTO:FireMode.SEMI);
            p.m_150109_().m_6836_(slot,ItemStack.f_41583_);
            p.m_150109_().f_35977_=1-slot;
            if(slot==0)p.m_150109_().m_6836_(40,held);
            else{
                dropped=new ItemEntity(level,-8.5,0,.5,held);
                dropped.m_32010_(200);
                ok(level.m_7967_(dropped),"launcher became a world item before impact");
            }
        }
        if(FuseTrial.shot!=null && first<0 && FuseTrial.bouncing(FuseTrial.shot))first=now;
        if(frame!=79)return;
        int end=FuseTrial.blasts.getOrDefault(FuseTrial.shot,-1);
        int duration=end-(direct?release:first);
        if(direct && slot==0)impact=duration;
        ok(end>release && FuseTrial.shot.m_213877_() && FuseTrial.blasts.size()==phase+1
                && (direct?first<0 && duration<=3 && impact==duration:first>release && duration==(slot==installed?20:38)),
                "twin "+phase+" slot="+slot+" part="+(slot==installed)+" direct="+direct+" fired="+release+
                " first="+first+" burst="+end+" duration="+duration);
        if(slot==0){
            p.m_150109_().m_6836_(slot,get(40));
            p.m_150109_().m_6836_(40,ItemStack.f_41583_);
        }else{
            if(dropped.m_213877_())throw new AssertionError("dropped launcher gone");
            p.m_150109_().m_6836_(slot,dropped.m_32055_().m_41777_());
            dropped.m_146870_();dropped=null;
        }
        part(installed);
    }
}
