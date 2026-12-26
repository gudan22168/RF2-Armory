package localqa;
import static localqa.Probe.*;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.resource.modifier.AttachmentCacheProperty;
import com.tacz.guns.config.common.AmmoConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.effect.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.common.ForgeConfigSpec;
import rf2.reticles.*;
import java.util.*;
import java.lang.reflect.*;
public class Range {
    static ServerLevel w;
    static ServerPlayer p;
    static LivingEntity front,back;
    static PlayerTeam red,blue;
    static ItemStack equip(LivingEntity owner,String name,FireMode mode){
        var id=new ResourceLocation(name.contains(":")?name:"rf2:"+name);
        var data=TimelessAPI.getCommonGunIndex(id).orElseThrow(()->new IllegalStateException(id.toString())).getGunData();
        var st=GunItemBuilder.create().setId(id).setAmmoCount(data.getAmmoAmount()).setAmmoInBarrel(false)
            .setFireMode(mode==null?data.getFireModeSet().get(0):mode).build();
        owner.m_8061_(EquipmentSlot.MAINHAND,st);
        var op=IGunOperator.fromLivingEntity(owner);
        op.initialData();op.draw(owner::m_21205_);
        var props=new AttachmentCacheProperty();props.eval(st,data);op.updateCacheProperty(props);
        return st;
    }
    static EntityKineticBullet ammo(LivingEntity owner,Vec3 from,Vec3 motion){
        var held=owner.m_21205_();var gun=(IGun)held.m_41720_();var id=gun.getGunId(held);
        var data=TimelessAPI.getCommonGunIndex(id).orElseThrow().getGunData();
        var b=new EntityKineticBullet(w,owner,held,data.getAmmoId(),id,false,data,data.getBulletData());
        b.m_6034_(from.f_82479_,from.f_82480_,from.f_82481_);b.m_20256_(motion);
        if(!w.m_7967_(b))throw new IllegalStateException("round add");
        return b;
    }
    static EntityKineticBullet shoot(String name,FireMode mode) {
        equip(p,name,mode);
        var b=ammo(p,new Vec3(.5,1,1.5),new Vec3(0,0,11));b.m_8119_();
        log("impact "+name+" front="+front.m_21223_()+" back="+back.m_21223_()+" fire="+front.m_20094_()+" gone="+b.m_213877_());
        return b;
    }
    static Husk husk(double x,double z){
        var h=new Husk(EntityType.f_20458_,w);
        h.m_21557_(true);h.m_6034_(x,0,z);
        h.m_21051_(Attributes.f_22276_).m_22100_(500);h.m_21153_(500);
        if(!w.m_7967_(h))throw new IllegalStateException("husk spawn");
        return h;
    }
    static void reset(){
        for(LivingEntity mob:List.of(front,back)){
            mob.f_19802_=0;mob.m_21153_(500);mob.m_7311_(0);mob.m_21219_();mob.m_20256_(Vec3.f_82478_);
        }
    }
    static Grenade grenade(LivingEntity who,FieldKit.Kind kind,Vec3 at)throws Exception{
        var c=Grenade.class.getDeclaredConstructor(EntityType.class,LivingEntity.class,net.minecraft.world.level.Level.class,FieldKit.Kind.class);
        c.setAccessible(true);var g=c.newInstance(FieldKit.GRENADE.get(),who,w,kind);
        g.m_6034_(at.f_82479_,at.f_82480_,at.f_82481_);
        if(!w.m_7967_(g))throw new IllegalStateException("grenade spawn");
        call(g,"burst",w);g.m_146870_();return g;
    }
    static void satchel(LivingEntity who,Vec3 at){
        var c=new Satchel(FieldKit.PROJECTILE.get(),who,w);
        c.m_6034_(at.f_82479_,at.f_82480_,at.f_82481_);
        var data=new CompoundTag();
        c.m_7380_(data);data.m_128405_("Surface",1);data.m_128405_("Countdown",1);
        c.m_7378_(data);
        if(!w.m_7967_(c))throw new IllegalStateException("satchel spawn");
        c.m_8119_();
        ok(c.m_213877_(),"timed charge detonated");
    }
    static void flag(String key,boolean on)throws Exception{
        ((ForgeConfigSpec.BooleanValue)field(CombatConfig.class,key)).set(on);
    }
    static void setup(ServerLevel level,ServerPlayer actor){
        w=level;p=actor;
        p.m_143403_(GameType.SURVIVAL);
        p.m_8999_(w,.5,0,.5,0,0);
        red=w.m_6188_().m_83492_("RFRed");
        blue=w.m_6188_().m_83492_("RFBlue");
        red.m_83355_(false);
        w.m_6188_().m_6546_(p.m_6302_(),red);
        for(int x=-2;x<=3;x++)for(int z=0;z<=12;z++)for(int y=0;y<=4;y++)
            w.m_46597_(new BlockPos(x,y,z),Blocks.f_50016_.m_49966_());
    }
    static void run(ServerLevel level,ServerPlayer player)throws Exception{
        if(tick==24){
            setup(level,player);
            front=husk(.5,5.5);back=husk(.5,8);
            w.m_6188_().m_6546_(front.m_6302_(),red);w.m_6188_().m_6546_(back.m_6302_(),blue);
        }
        if(tick==36){
            ok(AmmoConfig.IGNORE_TEAM_FRIENDLY_FIRE.get()==flags.contains("ignore"),"TaCZ ignore="+AmmoConfig.IGNORE_TEAM_FRIENDLY_FIRE.get());
            ok(Combat.relation(p,front).direct()&&!Combat.relation(p,back).direct(),"scoreboard relation");
            var hit=shoot("pistol",null);
            ok(hit.m_213877_() && front.m_21223_()==500 && back.m_21223_()==500,"non-penetrating bullet stopped at ally");
            reset();shoot("sniper_rifle",null);
            ok(front.m_21223_()==500 && back.m_21223_()<500,"sniper penetration");
            reset();shoot("railgun",null);
            ok(front.m_21223_()==500 && back.m_21223_()<500,"rail penetration");
            reset();front.m_7311_(31);shoot("shotgun_fire",null);
            ok(front.m_21223_()==500 && front.m_20094_()==31,"preexisting burn intact");
            reset();shoot("wasp",null);
            ok(front.m_21223_()==500 && front.m_20184_().m_82556_()==0 && back.m_21223_()<500,"impact warhead selective damage+knockback");
            reset();
            var center=new Vec3(.5,.95,6.5);
            satchel(p,center);
            ok(front.m_21223_()==500 && front.m_20184_().m_82556_()==0 && back.m_21223_()<500,"satchel selective damage+knockback");
            reset();grenade(p,FieldKit.Kind.FRAG,center);
            ok(front.m_21223_()==500 && front.m_20184_().m_82556_()==0 && back.m_21223_()<500,"frag selective damage+knockback");
            reset();grenade(p,FieldKit.Kind.FIRE,center);
            ok(front.m_21223_()==500 && front.m_20094_()<=0 && back.m_21223_()<500 && back.m_20094_()>0,"incendiary selective fire");
            reset();front.m_7292_(new MobEffectInstance(MobEffects.f_19597_,25,0));
            grenade(p,FieldKit.Kind.SHOCK,center);
            ok(front.m_21023_(MobEffects.f_19597_) && front.m_21124_(MobEffects.f_19597_).m_19557_()==25 &&
                !front.m_21023_(MobEffects.f_19613_) && back.m_21023_(MobEffects.f_19597_) && back.m_21023_(MobEffects.f_19613_),"shock and existing slowness");
            reset();var bounce=shoot("nano_gl",FireMode.AUTO);
            ok(((APBounce.Carrier)bounce).rf2$bouncing() && !bounce.m_213877_(),"nano bounce on ally");bounce.m_146870_();
            reset();var sticky=shoot("mkap97",FireMode.AUTO);
            ok(sticky.m_213877_() && !((Map<?,?>)field(APFuse.class,"ACTIVE")).isEmpty(),"MKAP-97 attached to ally");
            w.m_6188_().m_6546_(front.m_6302_(),blue);w.m_6188_().m_6546_(back.m_6302_(),red);
        }
        if(tick==102){
            log("delayed "+front.m_21223_()+" "+back.m_21223_());
            ok(front.m_21223_()<500 && back.m_21223_()==500,"sticky hit-time allegiance after switch");
            red.m_83355_(true);w.m_6188_().m_6546_(front.m_6302_(),red);
            // Give the Forge file watcher time to finish the prior write. Back-to-back
            // autosaves can reload an intermediate value while the second key is set.
            reset();flag("DIRECT",false);
        }
        if(tick==112){
            reset();shoot("shotgun_fire",null);
            ok(front.m_21223_()<500 && front.m_20094_()<=0,"direct protection independently off");
            reset();flag("DIRECT",true);
        }
        if(tick==122)flag("EFFECTS",false);
        if(tick==132){
            reset();shoot("shotgun_fire",null);
            ok(front.m_21223_()==500 && front.m_20094_()>0,"effects protection independently off");
            reset();flag("EFFECTS",true);
        }
        if(tick==142)flag("BLAST",false);
        if(tick==152){
            reset();
            grenade(p,FieldKit.Kind.FRAG,new Vec3(.5,1,6.5));ok(front.m_21223_()<500,"explosions independently off");flag("BLAST",true);
        }
        if(tick==162){
            reset();red.m_83355_(false);
            var other=shoot("tacz:glock_17",null);
            ok(front.m_21223_()==500==flags.contains("ignore"),"other pack unchanged");other.m_146870_();
        }
    }
}
