package localqa;
import static localqa.Probe.*;
import static localqa.Range.*;
import com.tacz.guns.api.entity.*;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.effect.*;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import rf2.reticles.*;
import java.util.*;

final class FuseTrial {
    static final Map<EntityKineticBullet,Integer> blasts=new IdentityHashMap<>();
    static EntityKineticBullet shot;
    static int fired,first,expected,stock,shorter;
    static final List<EntityKineticBullet> batch=new ArrayList<>();
    static final Map<EntityKineticBullet,Integer> starts=new IdentityHashMap<>();
    static final Map<EntityKineticBullet,Vec3> ground=new IdentityHashMap<>();
    static void seen(EntityJoinLevelEvent e){
        if(e.getLevel() instanceof ServerLevel && e.getEntity() instanceof EntityKineticBullet b && APFuse.NANO.equals(b.getGunId()))shot=b;
    }
    static void blast(ExplosionEvent.Detonate e){
        if(e.getExplosion().m_253049_() instanceof EntityKineticBullet b && b.m_9236_() instanceof ServerLevel && APFuse.NANO.equals(b.getGunId())){
            if(blasts.put(b,(int)w.m_46467_())!=null)throw new AssertionError("duplicate explosion");
        }
    }
    static boolean bouncing(EntityKineticBullet b){return ((APBounce.Carrier)b).rf2$bouncing();}
    static ItemStack gun(boolean quick,FireMode mode)throws Exception{
        ItemStack g=equip(p,"nano_gl",mode);
        g.m_41714_(net.minecraft.network.chat.Component.m_237113_(quick?"Alpha":"Bravo"));
        IGun.getIGunOrNull(g).setCurrentAmmoCount(g,quick?3:5);
        if(quick)call(rf("NanoFuse"),"install",g,true);
        return g;
    }
    static void run(ServerLevel l,ServerPlayer player)throws Exception{
        if(tick==24){
            setup(l,player);
            p.m_7292_(new MobEffectInstance(MobEffects.f_19606_,1600,4,false,false,false));
            stock=(int)call(rf("NanoFuse"),"stock");
            shorter=(int)call(rf("NanoFuse"),"shortened",stock);
            ok(stock==(flags.contains("fuse4")?4:flags.contains("fuse10")?10:flags.contains("fuse120")?120:38)
                    && shorter==Math.round(stock*10f/19),"server timers "+stock+"/"+shorter);
        }
        if(tick<30)return;
        int period=stock+58,idx=(tick-30)/period,frame=(tick-30)%period,now=(int)l.m_46467_();
        if(idx<3){
            boolean quick=idx!=1;
            if(frame==0){
                p.m_8999_(l,.5,0,1.5,0,37);
                gun(quick,idx==2?FireMode.SEMI:FireMode.AUTO);
                expected=quick?shorter:stock;
                shot=null;first=-1;
            }
            if(frame==24){
                fired=now;
                var held=p.m_21205_();var ig=IGun.getIGunOrNull(held);
                var result=IGunOperator.fromLivingEntity(p).shoot(()->37f,()->0f);
                ok(result==ShootResult.SUCCESS && shot!=null && ig.getCurrentAmmoCount(held)==(quick?2:4),
                    "native launch "+idx+" "+result);
                ig.setFireMode(held,idx==2?FireMode.AUTO:FireMode.SEMI);
                p.m_8061_(EquipmentSlot.MAINHAND,ItemStack.f_41583_);
            }
            if(shot!=null && bouncing(shot) && first<0)first=now;
            if(frame==period-2){
                int end=blasts.getOrDefault(shot,-1);
                ok(shot.m_213877_() && end>fired && (idx==2?first<0&&end-fired<14:first>fired&&end-first==expected),
                    "launch "+idx+" fired="+fired+" first="+first+" blast="+end+(idx==2?" impactTicks="+(end-fired):" delay="+(end-first)));
            }
        }else{
            if(idx==3&&frame==0){
                // Same 12 angles, exact initial vectors, and an extra long free flight.
                for(int i=0;i<=Bank.ANGLES.length;i++)for(boolean shortPart:new boolean[]{false,true}){
                    double a=Math.toRadians(i==12?0:Bank.ANGLES[i]);
                    gun(shortPart,FireMode.AUTO);
                    var b=ammo(p,new Vec3(-6+i, i==12?44:1.6,3),new Vec3(0,-1.45*Math.sin(a),1.45*Math.cos(a)));
                    batch.add(b);
                }
                p.m_8061_(EquipmentSlot.MAINHAND,ItemStack.f_41583_);
                fired=now;
            }
            for(int i=0;i<batch.size();i++){
                var b=batch.get(i);
                if(bouncing(b))starts.putIfAbsent(b,now);
                if(stock==38 && i<24 && !b.m_213877_() && bouncing(b)){
                    var pt=b.m_20182_();
                    var origin=ground.computeIfAbsent(b,k->pt);
                    log("MATCHTRACE "+i+" "+Bank.ANGLES[i/2]+" "+(now-starts.get(b))+" "+
                        Math.hypot(pt.f_82479_-origin.f_82479_,pt.f_82481_-origin.f_82481_)+" "+(pt.f_82480_-origin.f_82480_));
                }
                if(i%2==1&&!b.m_213877_()&&b.m_20182_().m_82554_(batch.get(i-1).m_20182_())>1e-6)throw new AssertionError("trajectory "+i);
            }
            if(tick==30+3*period+stock+51){
                for(int i=0;i<batch.size();i++){
                    var b=batch.get(i);int t=starts.getOrDefault(b,-1),end=blasts.getOrDefault(b,-1);
                    ok(b.m_213877_()&&t>fired&&end-t==(i%2==0?stock:shorter)&&(i<24||t-fired>20),
                       "matched id="+i+" launch="+fired+" contact="+t+" burst="+end+" at="+b.m_20182_());
                }
                ok(blasts.size()==29,"one explosion per projectile with no timer reset");
                done=true;log("PASS");
            }
        }
    }
}
