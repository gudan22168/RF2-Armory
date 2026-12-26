package localqa;
import static localqa.Probe.*;
import static localqa.Range.*;
import static localqa.Cs.*;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.GameType;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import rf2.reticles.*;
import java.util.*;
/** Controlled upper-body aim. Let the real client strafe and the real server apply its projectile damage. */
public class Pilot {
    static final int HALF=12;
    static int count,last=-500,minGap=Integer.MAX_VALUE,damageTick;
    static volatile boolean walking;
    static boolean goRight;
    static int[] landed={0,0};
    static float[] taken={0,0};
    static double minX=0,maxX=0;
    static void client(Minecraft mc){
        var me=mc.f_91074_;if(me==null)return;
        if(me.m_20185_()<-2.8)goRight=true;
        if(me.m_20185_()>3.8)goRight=false;
        boolean left=Math.cos(Math.toRadians(me.m_146908_()))>0?goRight:!goRight;
        mc.f_91066_.f_92086_.m_7249_(walking && left);
        mc.f_91066_.f_92088_.m_7249_(walking && !left);
    }
    static void launch(EntityJoinLevelEvent e){
        if(!flags.contains("pilot")||shooter==null||!(e.getLevel() instanceof ServerLevel)
                || !(e.getEntity() instanceof EntityKineticBullet bullet)
                || bullet.m_19749_()!=shooter || !RailShot.GUN.equals(bullet.getGunId()))return;
        int gap=tick-last;
        minGap=Math.min(minGap,gap);last=tick;count++;
        log(String.format(Locale.ROOT,"PILOT fire=%d t=%d gap=%d x=%.2f z=%.2f targetPlayer=%b",count,tick,gap,p.m_20185_(),p.m_20189_(),shooter.m_5448_()==p));
    }
    static void damage(LivingDamageEvent e){
        if(!flags.contains("pilot") || p==null || e.getEntity()!=p || e.getSource().m_7639_()!=shooter || e.getAmount()<=0)return;
        int idx=count>HALF?1:0;
        if(tick!=damageTick){landed[idx]++;damageTick=tick;}
        taken[idx]+=e.getAmount();
        log("PILOT hit="+count+" delay="+(tick-last)+" hp="+e.getAmount());
    }
    static void run(ServerLevel level,ServerPlayer player)throws Exception{
        if(tick==28){
            start(level,player);
            for(var mob:List.of(opponent,peer,ally)){
                side(mob,R);
                mob.m_8061_(EquipmentSlot.MAINHAND,ItemStack.f_41583_);
                set(mob,"gunStack",ItemStack.f_41583_);
            }
            position(opponent,-22,12);position(peer,22,12);position(ally,12,2);
            side(p,B);
            p.m_143403_(GameType.SURVIVAL);p.m_8999_(w,.5,0,20.5,180,0);
            p.m_21051_(Attributes.f_22276_).m_22100_(500);p.m_21153_(500);
            shooter.m_21557_(false);
            kit("railgun",FireMode.SEMI);
            Live.shield(true);
        }
        if(tick<28)return;
        position(shooter,.5,.5);shooter.m_6710_(p);
        if(tick==72){
            if(p.m_7500_())p.m_143403_(GameType.SURVIVAL);
            p.m_8999_(w,.5,0,20.5,180,0);
            ok(Combat.relation(shooter,p)==Combat.Relation.OTHER,"rail pilot eligible");
            Live.shield(false);
        }
        if(tick<=88&&count!=0)throw new AssertionError("rail fired before lock");
        if(p.m_21223_()<240)p.m_21153_(500);
        if(count>=HALF && tick>last+8)walking=true;
        if(walking){
            minX=Math.min(minX,p.m_20185_());maxX=Math.max(maxX,p.m_20185_());
            if(minX< -5 || maxX>6 || Math.abs(p.m_20189_()-20.5)>1.25)
                throw new AssertionError("pilot outside 20-block lane "+p.m_20182_()+" yaw="+p.m_146908_());
        }
        if(tick%400==0)log("PILOT status "+tick+" count="+count+" side="+seat(p)+" hp="+p.m_21223_()+" ammo="+rounds()+" watching="+(p==shooter.m_5448_()));
        if(tick>3250 || count>=2*HALF && tick>last+10){
            walking=false;
            log(String.format(Locale.ROOT,"PILOT summary d=20 shots=%d still=%d moving=%d minGap=%d span=%.2f damage=%.2f/%.2f",count,landed[0],landed[1],minGap,maxX-minX,taken[0],taken[1]));
            ok(count==2*HALF && minGap>=70 && maxX-minX>5,"24 genuine AI rail shots and client movement");
            ok(landed[0]<HALF && landed[1]<HALF,"rail accuracy leaves evasion window");
            done=true;log("PASS");
        }
    }
}
