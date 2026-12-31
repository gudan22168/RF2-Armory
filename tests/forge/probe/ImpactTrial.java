package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import java.nio.file.*;
import java.util.Locale;

/** Fire actual TaCZ rounds. Only the initial vectors and test scenery are scripted.
 * impact7 is a regression witness on the previous JAR, never an acceptance test. */
final class ImpactTrial {
    static final boolean legacy=flags.contains("impact7"), enabled=legacy || flags.contains("impact");
    static final boolean record=enabled && flags.contains("film");
    static volatile int sample=-1;
    static volatile boolean flushed;
    static final Path clips=Path.of("impacts");
    static int index;
    static EntityKineticBullet round;
    static Husk target;
    static int first,release,contacts;
    static Husk obstacle;
    static Vec3 crossed;
    static void damage(LivingDamageEvent e){
        if(e.getEntity()==target && e.getAmount()>0)contacts++;
    }
    static void put(int x,int y,int z,String id){
        w.m_46597_(new BlockPos(x,y,z),ForgeRegistries.BLOCKS.getValue(new ResourceLocation(id)).m_49966_());
    }
    static void set(ServerLevel l,ServerPlayer a){
        setup(l,a);
        for(int x=-15;x<15;x++){
            int col=Math.floorMod(x,6);
            for(int z=-5;z<8;z++)put(x,-1,z,z==6?"cyan_concrete":
                z==0?(col<4?"yellow_concrete":"gray_concrete"):col==0?"polished_andesite":"smooth_stone");
            for(int y=0;y<11;y++)put(x,y,7,col==0?"polished_deepslate":y==3?"cyan_concrete":
                col==3 && (y==1 || y==2 || y==6)?"sea_lantern":y==0?"polished_blackstone":"deepslate_tiles");
        }
        put(0,3,-4,"polished_andesite");
        p.m_8999_(l,.25,4,-3.75,0,27);
    }
    static void screen(boolean up){
        for(int x=-1;x<=0;x++)for(int y=0;y<2;y++)
            put(x,y,4,up?(y==1?"yellow_concrete":"gray_concrete"):"air");
    }
    static void client(Minecraft mc)throws Exception{
        if(!record || mc.f_91073_==null || mc.f_91074_==null)return;
        mc.f_91066_.f_92062_=true;
        int n=sample;
        if(n>=0 && n<160){
            if(index==0)Files.createDirectory(clips);
            BenchFilm.capture(mc,clips.resolve(String.format(Locale.ROOT,"%03d_%03d.png",n,index++)));
        }else if(n>=160 && !flushed){
            BenchFilm.flush();flushed=true;
        }
    }
    static void run(ServerLevel l,ServerPlayer a)throws Exception{
        if(tick==23)set(l,a);
        if(tick<67)return;
        int t=tick-67, i=t/80, k=t%80, now=(int)w.m_46467_();
        sample=t;
        if(i<2){
            if(k==0){
                screen(i==1);
                target=husk(-3.1,4.23);contacts=0;
                FuseTrial.gun(false,FireMode.AUTO);
            }
            if(k==17){
                release=now;first=-1;
                round=i==0?ammo(p,new Vec3(5.7,1.35,4.23),new Vec3(-1.28,.16,0)):
                           ammo(p,new Vec3(5.7,1.35,1.5),new Vec3(-1.05,.235,1.05));
            }
            if(k>=17 && k<35){
                if(first<0 && FuseTrial.bouncing(round))first=now;
                log("PATH "+i+" t="+(now-release)+" where="+round.m_20182_()+" gone="+round.m_213877_());
            }
            if(k==72){
                int burst=FuseTrial.blasts.getOrDefault(round,-1);
                float loss=500-target.m_21223_();
                log("IMPACT scene="+i+" flight="+(burst-release)+" bank="+(first<0?-1:first-release)+" at="+round.m_20182_()+" damage="+loss);
                ok(round.m_213877_() && burst>release,"round consumed");
                if(legacy)ok(first>release && burst-first==38 && loss==0 && contacts==0,"old fuse expired after contact");
                else ok((i==0?first<0 && burst-release==7:first-release==6 && burst-release==11) && loss>0 && contacts==1
                    && Math.abs(round.m_20185_()+3.1)<.40 && Math.abs(round.m_20189_()-4.23)<.40 && round.m_20186_()>.20,
                    "one airborne detonation on body "+i);
                target.m_146870_();
            }
            return;
        }
        if(t==160)screen(false);
        if(t<165)return;
        if(!legacy && t<165+cases.length*54){
            check((t-165)/54,(t-165)%54,now);return;
        }
        if(record && !flushed)return;
        ok(FuseTrial.blasts.size()==(legacy?2:2+cases.length),"single explosion per launch");
        done=true;log("PASS");
    }

    // Exercise actual team members from either bot mod. Advance only the
    // projectile in each trial so the roster and body positions stay fixed.
    static void arenaBlast(net.minecraftforge.event.level.ExplosionEvent.Detonate e){
        if(!(e.getExplosion().m_253049_() instanceof EntityKineticBullet b) || b.m_9236_()!=w)return;
        log("BOT blast at="+b.m_20182_()+" opponent="+e.getAffectedEntities().contains(Cs.opponent)+" ally="+e.getAffectedEntities().contains(Cs.ally));
    }
    static void arenaDamage(net.minecraftforge.event.entity.living.LivingAttackEvent e){
        if(e.getEntity()==Cs.opponent || e.getEntity()==Cs.ally)
            log("BOT attempt type="+e.getSource()+" amount="+e.getAmount()+" cancelled="+e.isCanceled());
    }
    static void bots(ServerLevel l,ServerPlayer a)throws Exception{
        if(tick==28){
            Cs.start(l,a);Cs.set(Cs.d,"paused",true);
            for(int x=-5;x<=5;x++)for(int y=0;y<4;y++)put(x,y,7,"polished_deepslate");
        }
        if(tick<42 || (tick-42)%24!=0 && (tick-42)%24!=5)return;
        int i=(tick-42)/24;
        if(i==5){
            ok(FuseTrial.blasts.size()==5,"one blast per arena launch");done=true;log("PASS");return;
        }
        Cs.set(Cs.d,"paused",false);
        try{
            boolean friend=i==2, direct=i==0, bot=i>=3;
            var shooter=bot?Cs.shooter:p;
            var victim=friend?Cs.ally:Cs.opponent;
            if((tick-42)%24==0){
                Cs.position(Cs.peer,8.5,17.5);Cs.position(Cs.shooter,6,1);
                Cs.position(Cs.ally,-9.5,12);Cs.position(Cs.opponent,-8.5,12);
                Cs.position(victim,-3.1,4.23);
                victim.f_19802_=0;victim.m_21153_(500);
                p.m_8999_(l,8.5,0,3,0,0);
                if(i==4)Cs.side(victim,Cs.R);
                log("BOT initial "+i+" box="+victim.m_20191_()+" ray="+com.tacz.guns.util.HitboxHelper.getFixedBoundingBox(victim,shooter));
                return;
            }
            // Teleporting a target this tick makes TaCZ compensate its warp
            // as if it were movement. Wait for the hitbox to settle before firing.
            var box=com.tacz.guns.util.HitboxHelper.getFixedBoundingBox(victim,shooter);
            log("BOT live "+i+" box="+victim.m_20191_()+" ray="+box+" pickable="+victim.m_6087_()
                +" ignored="+com.tacz.guns.util.EntityUtil.isBulletDamageIgnored(victim)+" seat="+Cs.seat(victim));
            ok(box.m_82390_(new Vec3(-3.1,.95,4.23)) && victim.m_6087_(),"settled bot on target "+i);
            if(bot)Cs.kit("nano_gl",FireMode.AUTO);
            else FuseTrial.gun(i==2,FireMode.AUTO);
            var relation=friend || i==4 ? rf2.reticles.Combat.Relation.FRIEND:rf2.reticles.Combat.Relation.OTHER;
            ok(rf2.reticles.Combat.relation(shooter,victim)==relation,"arena launch team "+i);
            float before=victim.m_21223_();
            var b=direct?ammo(shooter,new Vec3(5.7,1.35,4.23),new Vec3(-1.28,.16,0)):
                    ammo(shooter,new Vec3(5.7,1.35,1.5),new Vec3(-1.05,.235,1.05));
            int age=0,wall=-1;
            while(!b.m_213877_() && age<50){
                b.m_8119_();age++;
                if(wall<0 && FuseTrial.bouncing(b)){
                    wall=age;
                    if(i==4)Cs.side(victim,Cs.B);
                }
            }
            float loss=before-victim.m_21223_();
            log("ARENA impact="+i+" first="+wall+" flight="+age+" loss="+loss+" hp="+before+" pos="+b.m_20182_());
            ok(FuseTrial.blasts.containsKey(b) && wall==(direct?-1:6) && age==(direct?7:friend?26:11)
                && (friend?loss==0:loss>0),"arena collision "+i);
        }finally{Cs.set(Cs.d,"paused",true);}
    }

    // A face at X=-2 reflects the outgoing ray again partway through tick 10.
    // The second target is reachable only in the unused fraction of that tick.
    static final String[] cases={"short-direct","short-bank","two-faces","cover","shield","switch",
            "moving","roll","nearest","invulnerable","shield-off","switch-back"};
    static void check(int i,int k,int now)throws Exception{
        String name=cases[i];
        boolean quick=i==0 || i==1 || i==4 || i==5 || i==7 || i==9;
        if(k==0){
            first=-1;contacts=0;obstacle=null;
            if(i==2 || i==3)for(int y=0;y<3;y++)put(-3,y,5,"polished_deepslate");
            if(i==10){red.m_83355_(true);flag("BLAST",false);}
            target=switch(i){
                case 2 -> husk(-1.59,4.68);
                case 3 -> husk(-3.45,4.10);
                case 6 -> husk(-4.8,4.23);
                case 7 -> husk(2.6,4.23);
                case 8 -> husk(-2.30,5.04);
                default -> husk(-3.1,4.23);
            };
            if(i==4 || i==8)obstacle=husk(i==4?-2.1:-3.1,i==4?5.04:4.23);
            if(i==4)w.m_6188_().m_6546_(obstacle.m_6302_(),red);
            if(i==5 || i==10)w.m_6188_().m_6546_(target.m_6302_(),red);
            if(i==9)target.m_20331_(true);
            FuseTrial.gun(quick,FireMode.AUTO);
        }
        if(k==6){
            release=now;
            round=switch(i){
                case 0 -> ammo(p,new Vec3(5.7,1.35,4.23),new Vec3(-1.28,.16,0));
                case 7 -> ammo(p,new Vec3(4.5,.03,4.23),new Vec3(-.90,-.065,0));
                default -> ammo(p,new Vec3(5.7,1.35,1.5),new Vec3(-1.05,.235,1.05));
            };
            p.m_8061_(EquipmentSlot.MAINHAND,ItemStack.f_41583_);
        }
        if(k<6)return;
        if(first<0 && FuseTrial.bouncing(round))first=now;
        if(k==13 && (i==5 || i==11))w.m_6188_().m_6546_(target.m_6302_(),i==5?blue:red);
        if(k==16 && i==6){
            crossed=round.m_20182_();
            target.m_6034_(crossed.f_82479_,0,crossed.f_82481_);
        }
        if(k==17 && (i==3 || i==4 || i==9 || i==11))
            ok(!round.m_213877_() && round.m_20184_().f_82479_>0,name+" reflected toward shooter side");
        if(k!=52)return;
        int burst=FuseTrial.blasts.getOrDefault(round,-1);
        int flight=burst-release;
        float loss=500-target.m_21223_();
        log("CONTACT "+name+" flight="+flight+" first="+(first<0?-1:first-release)
            +" at="+round.m_20182_()+" damage="+loss+" hits="+contacts);
        ok(round.m_213877_() && flight>0,name+" consumed");
        if(i==3 || i==4 || i==9 || i==11){
            ok(first-release==6 && burst-first==(quick?20:38) && contacts==0 && loss==0
                    && (obstacle==null || obstacle.m_21223_()==500),name+" preserved timer and shielding");
        }else{
            int expected=switch(i){case 0 -> 7;case 2,8 -> 10;default -> 11;};
            ok((i==0?first<0:first>release && first<burst) && loss>0 && contacts==1
                && (i==7?flight<=9 && round.m_20186_()<=.099:flight==expected),name+" one impact");
            if(i==6)ok(crossed.m_82554_(round.m_20182_())<1e-6,"moving target at start of segment");
        }
        if(i==2 || i==3)for(int y=0;y<3;y++)put(-3,y,5,"air");
        if(i==10){flag("BLAST",true);red.m_83355_(false);}
        target.m_146870_();
        if(obstacle!=null)obstacle.m_146870_();
    }
}
