package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.api.entity.*;
import com.tacz.guns.client.input.AimKey;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.simple.SimpleChannel;
import rf2.reticles.*;

/** Inventory regression: live Lua magazine swap, pickup, separate paired gun packets and sightline. */
final class KitTrial {
    static ItemStack gun;
    static SpiderBomb trap;
    static volatile int phase;
    static int age;
    static boolean fired;
    static int rounds(ItemStack g){return IGun.getIGunOrNull(g).getCurrentAmmoCount(g);}
    static void verify(int buck,int fire,boolean incendiary){
        String id=IGun.getIGunOrNull(gun).getGunId(gun).toString();
        int a=incendiary?gun.m_41784_().m_128451_("RF2Buck"):rounds(gun);
        int b=incendiary?rounds(gun):gun.m_41784_().m_128451_("RF2FireShells");
        ok(a==buck && b==fire && id.equals(incendiary?"rf2:shotgun_fire":"rf2:shotgun"),"shells "+id+" "+a+"/"+b);
    }
    static void server(ServerLevel l,ServerPlayer actor)throws Exception{
        if(tick==25){
            Ward.setupScene(l,actor);Bench.clear();
            if(flags.contains("sightline")){
                equip(p,"nano_mp",null);
                var dummy=husk(.5,5.7);dummy.m_146922_(180);dummy.m_5618_(180);
                phase=1;return;
            }
            gun=equip(p,"shotgun",FireMode.AUTO);
            IGun.getIGunOrNull(gun).setCurrentAmmoCount(gun,5);
            gun.m_41784_().m_128405_("RF2FireShells",3);
        }
        if(tick<26)return;
        if(flags.contains("sightline")){
            if(tick>360)throw new AssertionError("sightline timeout");
            return;
        }
        var api=IGunOperator.fromLivingEntity(p);
        if(tick==55 || tick==102){
            var result=api.shoot(()->0f,()->0f);
            ok(result==ShootResult.SUCCESS,"native shotgun "+result);
        }
        if(tick==65)verify(4,3,false);
        if(tick==78 || tick==129)api.fireSelect();
        if(tick==94)verify(4,3,true);
        if(tick==114)verify(4,2,true);
        if(tick==146){verify(4,2,false);Bench.clear();}
        if(tick==152 || tick==223){
            var kind=tick==152?FieldKit.HUNTER.get():FieldKit.DUELIST.get();
            p.m_8999_(w,.5,0,.5,0,0);
            ok((boolean)call(SpiderBomb.class,"launch",w,p,new ItemStack(kind),new Vec3(0,-.31,1).m_82541_()),"throw idle spider");
            trap=w.m_45976_(SpiderBomb.class,ContactTrial.ALL).get(0);
        }
        if(tick==198 || tick==269){
            ok(trap.m_20096_() && !trap.m_213877_(),"landed spider");
            p.m_8999_(w,trap.m_20185_(),0,trap.m_20189_()-1.4,0,20);
        }
        if(tick==205 || tick==276){
            var kind=tick==205?FieldKit.HUNTER.get():FieldKit.DUELIST.get();
            ok(p.m_21205_().m_41619_() && p.m_36157_(trap,InteractionHand.MAIN_HAND).m_19077_()
                && trap.m_213877_() && Bench.number(kind)==1 && p.m_21205_().m_41619_(),"idle spider returned to bag "+kind);
        }
        if(tick==290){
            Bench.clear();
            p.m_8999_(w,.5,0,.5,0,0);
            var a=equip(p,"nano_mp",null);
            var b=a.m_41777_();IGun.getIGunOrNull(a).setCurrentAmmoCount(a,7);IGun.getIGunOrNull(b).setCurrentAmmoCount(b,4);
            p.m_8061_(EquipmentSlot.OFFHAND,b);p.f_36095_.m_182423_();
            ok(DualPistols.paired(p),"paired Nano MP");
            phase=2;
        }
        if(tick>308 && phase==3){
            int a=rounds(p.m_21205_()),b=rounds(p.m_21206_());
            ok(a==6 && b==3,"paired Nano MP after packets "+a+"/"+b);
            done=true;log("PASS");
        }
        if(tick>435)throw new AssertionError("client did not acknowledge");
    }
    static void client(Minecraft mc)throws Exception{
        if(done || mc.f_91074_==null || mc.f_91080_!=null || phase==0)return;
        var local=mc.f_91074_;
        int t=++age;
        if(phase==1){
            var op=IClientPlayerGunOperator.fromLocalPlayer(local);
            if(t==44)Ward.save(mc,"mp-hip");
            if(t>=47 && t<113){AimKey.setControllerAimDown(true);op.aim(true);}
            if(t==108){
                float progress=op.getClientAimingProgress(1);
                Ward.save(mc,"mp-aim");
                ok(progress>.95f,"Nano MP ADS "+progress+" focus="+mc.m_91302_());
            }
            if(t>112){AimKey.setControllerAimDown(false);op.aim(false);}
            if(t==146){Ward.save(mc,"mp-return");done=true;log("PASS");}
        }else if(phase==2 && DualPistols.paired(local)){
            if(t>=37 && !fired && rounds(local.m_21205_())==7 && rounds(local.m_21206_())==4){
                Ward.save(mc,"mp-paired");
                var net=(SimpleChannel)field(DualPistols.class,"NET");
                Class<?> type=rf("DualPistols$Action");
                var ctor=rf("DualPistols$Move").getDeclaredConstructor(InteractionHand.class,type);
                ctor.setAccessible(true);
                for(var hand:InteractionHand.values())net.sendToServer(ctor.newInstance(hand,type.getEnumConstants()[0]));
                fired=true;
            }
            if(fired && rounds(local.m_21205_())==6 && rounds(local.m_21206_())==3)phase=3;
        }
    }
}
