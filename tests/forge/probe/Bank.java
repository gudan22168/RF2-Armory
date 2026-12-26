package localqa;
import static localqa.Probe.*;
import static localqa.Range.*;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.effect.*;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import rf2.reticles.APBounce;

public class Bank {
    static final int[] ANGLES={10,20,30,40,50,60,70,80,45,30,60,15};
    static EntityKineticBullet active;
    static Vec3 from;
    static int count;
    static void observe(EntityJoinLevelEvent event){
        if(flags.contains("bank") && event.getLevel() instanceof ServerLevel && event.getEntity() instanceof EntityKineticBullet b
                && b.m_19749_()==p && b.getGunId().toString().equals("rf2:nano_gl"))active=b;
    }
    static void run(ServerLevel level,ServerPlayer player)throws Exception{
        if(tick==25){
            setup(level,player);p.m_7292_(new MobEffectInstance(MobEffects.f_19606_,1400,4,false,false,false));
        }
        if(tick<28)return;
        int idx=(tick-28)/76,frame=(tick-28)%76;
        if(idx>=ANGLES.length)return;
        int pitch=ANGLES[idx];
        var op=IGunOperator.fromLivingEntity(p);
        if(frame==0){
            p.m_8999_(w,.5,0,1.5,0,pitch);
            if(idx%6==0)equip(p,"nano_gl",FireMode.AUTO);
            log("ANGLE "+idx+" "+pitch);
            active=null;from=null;count=0;
        }
        if(frame==25){
            var result=op.shoot(()->(float)pitch,()->0f);
            ok(result==ShootResult.SUCCESS,"native grenade launch "+pitch+" "+result);
        }
        if(active!=null&&!active.m_213877_()&&((APBounce.Carrier)active).rf2$bouncing()){
            var pt=active.m_20182_();
            if(from==null)from=pt;
            log("BOUNCE "+idx+" "+w.m_46467_()+" "+Math.hypot(pt.f_82479_-from.f_82479_,pt.f_82481_-from.f_82481_)+" "+(pt.f_82480_-from.f_82480_));count++;
        }
        if(frame==73)ok(count==38&&active!=null&&active.m_213877_(),"38 samples and spent "+pitch+" n="+count);
    }
}
