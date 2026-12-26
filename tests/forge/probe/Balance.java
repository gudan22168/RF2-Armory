package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.level.ExplosionEvent;
import rf2.reticles.APFuse;
import rf2.reticles.FieldKit;
import java.util.*;

/** Same Forge fixture for the previous jar, the new defaults and the two opt-outs.
 * No mutation of target hurt time or invulnerability during the volley. */
public final class Balance {
    static boolean selected(){return flags.contains("salvo")||flags.contains("baseline")||flags.contains("balance")||flags.contains("balanceoff");}
    static boolean tuned(){return flags.contains("balance");}
    static final int START=154, STEP=52;
    static final String[] CASES={"sticky","scatter","sticky-floor","scatter-floor","sticky-one","scatter-one",
        "sticky-pair","scatter-pair","sticky-split","scatter-split","sticky-free","scatter-free","sticky-ally","scatter-ally"};
    static final int END=flags.contains("salvo")?680:START+STEP*CASES.length;
    static final List<Integer> times=new ArrayList<>();
    static final List<String> hits=new ArrayList<>();
    static final Vec3 NEAR=new Vec3(.5,.9,1);
    static double normal;
    static Husk target;
    static float hp;
    static int start;
    static void blasts(ExplosionEvent.Detonate e){
        if(selected() && e.getExplosion().m_253049_() instanceof EntityKineticBullet b
                && APFuse.GUN.equals(b.getGunId()) && b.m_9236_() instanceof ServerLevel)
            times.add(tick-start);
    }
    static double speed(){return p.m_21133_(Attributes.f_22279_);}
    static void status()throws Exception{
        if(tick==26){
            normal=speed();
            target=husk(.5,8.5);
            w.m_6188_().m_6546_(target.m_6302_(),red);
            grenade(target,FieldKit.Kind.SHOCK,NEAR);
            ok(!p.m_21023_(FieldKit.SHOCK.get())&&!p.m_21023_(MobEffects.f_19597_)&&speed()==normal,"shock ally immune");
            w.m_6188_().m_6546_(target.m_6302_(),blue);
            grenade(target,FieldKit.Kind.SHOCK,NEAR);
            var blueHit=p.m_21124_(FieldKit.SHOCK.get());
            var slow=p.m_21124_(MobEffects.f_19597_);
            log("BAL shock near duration="+(blueHit==null?0:blueHit.m_19557_())+" speed="+speed()+" normal="+normal);
            ok(blueHit!=null && blueHit.m_19557_()==96,"close disorientation");
            ok(tuned() ? slow!=null && slow.m_19564_()==0 && slow.m_19557_()==96 && Math.abs(speed()/normal-.85)<.0001 :
                    slow==null && speed()==normal,"player slow matches preset");
        }
        if(tick==121)ok(p.m_21023_(FieldKit.SHOCK.get()) && p.m_21023_(MobEffects.f_19597_)==tuned(),"shock penultimate tick");
        if(tick==123){
            ok(!p.m_21023_(FieldKit.SHOCK.get()) && !p.m_21023_(MobEffects.f_19597_) && speed()==normal,"effects expire and speed restored");
            grenade(target,FieldKit.Kind.SHOCK,new Vec3(.5,.9,5.65));
            int time=p.m_21124_(FieldKit.SHOCK.get()).m_19557_();
            ok(time>0 && time<96 && (!tuned()||p.m_21124_(MobEffects.f_19597_).m_19557_()==time),"shock edge "+time);
            p.m_21219_();
            p.m_7292_(new MobEffectInstance(MobEffects.f_19597_,180,2));
            grenade(target,FieldKit.Kind.SHOCK,NEAR);
            var strong=p.m_21124_(MobEffects.f_19597_);
            ok(strong.m_19564_()==2 && strong.m_19557_()==180,"prior strong slow intact");
            p.m_21219_();
            for(int y=0;y<4;y++)w.m_46597_(new BlockPos(0,y,2),Blocks.f_50652_.m_49966_());
            grenade(target,FieldKit.Kind.SHOCK,new Vec3(.5,.9,4));
            ok(!p.m_21023_(FieldKit.SHOCK.get())&&!p.m_21023_(MobEffects.f_19597_),"cover stops effects");
            for(int y=0;y<4;y++)w.m_46597_(new BlockPos(0,y,2),Blocks.f_50016_.m_49966_());
            grenade(p,FieldKit.Kind.SHOCK,new Vec3(.5,.9,8.5));
            ok(target.m_21124_(MobEffects.f_19597_).m_19564_()==3 && target.m_21023_(MobEffects.f_19613_),"mob slow IV and weakness intact");
            target.m_146870_();
        }
    }
    static final List<EntityKineticBullet> shots=new ArrayList<>();
    static void round(EntityJoinLevelEvent e){
        if(flags.contains("salvo") && e.getLevel() instanceof ServerLevel &&
           e.getEntity() instanceof EntityKineticBullet b && APFuse.GUN.equals(b.getGunId()))shots.add(b);
    }
    // Real TaCZ+Lua trigger, original spread, partial magazines and swapping away
    // before impact. A short solid backstop keeps the five contacts together.
    static void salvo(ServerLevel level,ServerPlayer player)throws Exception{
        if(tick==24){
            setup(level,player);
            for(int x=-3;x<=3;x++)for(int y=0;y<5;y++)
                w.m_46597_(new BlockPos(x,y,5),Blocks.f_50652_.m_49966_());
        }
        if(tick<30)return;
        int scene=(tick-30)/80,frame=(tick-30)%80;
        boolean sticky=scene%2==0;
        int n=switch(scene/2){case 0->5;case 1->2;case 2->1;default->3;};
        if(scene>=8)return;
        if(frame==0){
            times.clear();shots.clear();
            var st=equip(p,"mkap97",sticky?FireMode.AUTO:FireMode.SEMI);
            IGun.getIGunOrNull(st).setCurrentAmmoCount(st,n);
        }
        if(frame==25){
            start=tick;
            var result=IGunOperator.fromLivingEntity(p).shoot(()->0f,()->0f);
            var st=p.m_21205_();
            ok(result==ShootResult.SUCCESS && shots.size()==n && IGun.getIGunOrNull(st).getCurrentAmmoCount(st)==0,
                "native MKAP "+scene+" result="+result+" projectiles="+shots.size()+" spent="+n);
            p.m_8061_(EquipmentSlot.MAINHAND,ItemStack.f_41583_);
        }
        if(frame==75){
            ok(times.size()==n && shots.stream().allMatch(b->b.m_213877_()),"spent exactly once "+scene+" ticks="+times);
            int first=Collections.min(times);
            ok(sticky?first>=26 && first<=30:first>=16 && first<=23,"launch mode retained after swap");
            long delayed=times.stream().filter(t->t-first>=10).count();
            ok(delayed==n/2,"follow-up count "+delayed);
        }
    }
    static void run(ServerLevel level,ServerPlayer player)throws Exception{
        if(flags.contains("salvo")){salvo(level,player);return;}
        if(tick==24)setup(level,player);
        if(tick<START){status();return;}
        if(tick>=END)return;
        int i=(tick-START)/STEP,elapsed=(tick-START)%STEP;
        String name=CASES[i];
        boolean sticky=name.startsWith("sticky"),floor=name.endsWith("floor"),ally=name.endsWith("ally");
        int count=name.endsWith("one")?1:name.endsWith("pair")||name.endsWith("split")?2:5;
        if(elapsed==0){
            start=tick;times.clear();hits.clear();
            equip(p,"mkap97",sticky?FireMode.AUTO:FireMode.SEMI);
            target=husk(.5,6.5);hp=target.m_21223_();
            w.m_6188_().m_6546_(target.m_6302_(),ally?red:blue);
            for(int round=0;round<count;round++){
                boolean isolated=name.endsWith("split")&&round>0;
                Vec3 from=isolated?new Vec3(.5,1,11.5):floor?new Vec3(.5,1,5.9):new Vec3(.5,1,4.5);
                Vec3 motion=floor||isolated?new Vec3(0,-2,0):new Vec3(0,0,3);
                var bullet=ammo(p,from,motion);
                // Same point and bounce seed in both versions. Preserve all TaCZ impact and damage code.
                bullet.getRandom().m_188584_(1000L+round);
                bullet.m_20256_(motion);
            }
        }
        if(target.m_21223_()!=hp){
            hits.add((elapsed)+":"+String.format(Locale.ROOT,"%.3f",hp-target.m_21223_()));
            hp=target.m_21223_();
        }
        if(!name.endsWith("free")){
            target.m_20256_(Vec3.f_82478_);target.m_6034_(.5,0,6.5);
        }
        if(elapsed==STEP-1){
            int span=times.isEmpty()?0:Collections.max(times)-Collections.min(times);
            log("BAL "+name+" ticks="+times+" hits="+hits+" damage="+(500-hp));
            ok(times.size()==count,name+" expected "+count+" blasts");
            if(ally)ok(hits.isEmpty(),"protected both waves");
            if(name.endsWith("split") || count==1 || !tuned())ok(span<=2,name+" original fuse");
            else ok(span>=10 && span<=15,name+" staggered");
            if(sticky && !ally && !name.contains("-"))ok(hits.size()==(tuned()?2:1),"sticky accepted hits");
            target.m_146870_();
        }
    }
}
