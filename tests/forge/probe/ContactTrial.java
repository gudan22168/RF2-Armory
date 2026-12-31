package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import com.tacz.guns.api.item.gun.FireMode;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.level.ExplosionEvent;
import rf2.reticles.*;

final class ContactTrial {
    static final Set<UUID> exploded=new HashSet<>();
    static final BlockPos FACE=new BlockPos(0,1,5),FLOOR=new BlockPos(0,-1,5);
    static final AABB ALL=new AABB(-8,-8,-8,8,14,18);
    static Satchel pad,timer,near;
    static LivingEntity target,second;
    static void detonate(ExplosionEvent.Detonate e){
        if(e.getExplosion().m_253049_() instanceof Satchel s && s.m_9236_() instanceof ServerLevel){
            if(!exploded.add(s.m_20148_()))throw new AssertionError("duplicate blast");
            log("DETONATION "+s.m_20148_()+" t="+tick+" variant="+s.contact());
        }
    }
    static Satchel launch(LivingEntity owner,boolean contact,Vec3 from,Vec3 velocity)throws Exception{
        var s=new Satchel(FieldKit.PROJECTILE.get(),owner,w);
        if(contact && !(boolean)call(s,"configure",w,owner))throw new AssertionError("configuration refused");
        s.m_6034_(from.f_82479_,from.f_82480_,from.f_82481_);s.m_20256_(velocity);
        if(!w.m_7967_(s))throw new AssertionError("satchel spawn");
        return s;
    }
    static Satchel place(LivingEntity owner,boolean contact,BlockPos at,Direction d)throws Exception{
        var center=new Vec3(at.m_123341_()+.5,at.m_123342_()+.5,at.m_123343_()+.5);
        var n=Vec3.m_82528_(d.m_122436_());
        var s=launch(owner,contact,center.m_82549_(n.m_82490_(1.45)),n.m_82490_(-1.28));
        s.m_8119_();
        if(s.side()!=d.ordinal() || contact!=s.contact() || s.m_213877_())
            throw new AssertionError("attachment "+d+" "+s.side()+" "+s.contact()+" "+s.m_20182_());
        return s;
    }
    static Satchel wall()throws Exception{return place(p,true,FACE,Direction.NORTH);}
    static Satchel ground()throws Exception{return place(p,true,FLOOR,Direction.UP);}
    static void stone(BlockPos pos){w.m_46597_(pos,Blocks.f_50069_.m_49966_());}
    static void air(BlockPos pos){w.m_46597_(pos,Blocks.f_50016_.m_49966_());}
    static void gone(Entity e){if(e!=null)e.m_146870_();}
    static boolean boom(Satchel s){return exploded.contains(s.m_20148_());}
    static Satchel reload(Satchel s)throws Exception{
        var tag=s.m_20240_(new CompoundTag());
        s.m_146870_();
        var copy=new Satchel(FieldKit.PROJECTILE.get(),w);
        copy.m_20258_(tag);
        ok(copy.contact() && copy.m_20148_().equals(s.m_20148_()) && copy.side()==s.side()
                && copy.m_19749_()==p && w.m_7967_(copy),"reload UUID, owner, panel, side "+copy.side());
        return copy;
    }
    static void run(ServerLevel l,ServerPlayer player)throws Exception{
        if(tick==24){
            setup(l,player);red.m_83355_(true);
            for(int x=-4;x<=4;x++)for(int z=-1;z<=14;z++)stone(new BlockPos(x,-1,z));
            stone(FACE);
            for(var d:Direction.values()){
                var s=place(p,true,FACE,d);s.m_8119_();
                var box=s.m_20191_();
                ok(s.side()==d.ordinal() && Math.abs(box.m_82362_()*box.m_82376_()*box.m_82385_()-.02916)<.001,
                        "true projectile "+d+" aligned "+box);
                gone(s);
            }
            timer=place(p,false,FACE,Direction.NORTH);pad=wall();
            p.m_8061_(EquipmentSlot.MAINHAND,ItemStack.f_41583_);
            for(var charge:new Satchel[]{timer,pad}){
                int count=Bench.number(FieldKit.SENSOR.get());
                var result=p.m_36157_(charge,InteractionHand.MAIN_HAND);
                ok(!result.m_19077_() && !charge.m_7111_(p,Vec3.f_82478_,InteractionHand.MAIN_HAND).m_19077_() && !charge.m_213877_() && Bench.number(FieldKit.SENSOR.get())==count,
                        "empty hand cannot reclaim either charge");
            }
            log("RECLAIM timed=false contact=false");
            var damage=p.m_269291_().m_269075_(p);
            ok(!timer.m_6469_(damage,1) && !timer.m_6087_() && pad.m_6087_(),"only panel can be targeted");
            ok(!pad.m_6469_(p.m_269291_().m_269036_(timer,p),10),"nearby blast rejected");
        }
        if(tick==96){
            ok(boom(timer) && !boom(pad) && !pad.m_213877_() && pad.side()==2 && exploded.size()==1,
                    "stock 70 ticks, panel survives actual explosion");
            pad=reload(pad);
        }
        if(tick==99){
            ok(pad.m_6469_(p.m_269291_().m_269075_(p),1) && pad.m_213877_() && !boom(pad),"owner direct melee disables");
            pad=wall();
            var arrow=new Arrow(w,p);arrow.m_6034_(.5,1.5,3.4);arrow.m_20256_(new Vec3(0,0,2.2));w.m_7967_(arrow);
        }
        if(tick==102){
            ok(pad.m_213877_() && !boom(pad),"ordinary arrow disables");
            pad=wall();equip(p,"pistol",FireMode.SEMI);
            ammo(p,new Vec3(.5,1.5,1.8),new Vec3(0,0,5));
        }
        if(tick==105){
            ok(pad.m_213877_() && !boom(pad),"native TaCZ pistol disables");
            pad=wall();
            ammo(p,new Vec3(.87,1.5,1.8),new Vec3(0,0,5));
        }
        if(tick==108){
            ok(!pad.m_213877_(),"bullet outside silhouette misses");
            gone(pad);air(FACE);
            target=husk(.5,4.5);
            pad=launch(p,true,new Vec3(.5,1,1.5),new Vec3(0,0,1));
        }
        if(tick==113){
            ok(!boom(pad) && pad.side()<0,"no mid-air detonation");gone(pad);gone(target);
            stone(new BlockPos(0,4,6));stone(new BlockPos(0,1,5));
            pad=place(p,true,new BlockPos(0,4,6),Direction.NORTH);
            air(new BlockPos(0,4,6));
        }
        if(tick==115){
            ok(pad.side()<0 && !pad.m_213877_(),"support lost");
            pad=reload(pad);
        }
        if(tick==134){
            ok(pad.side()==Direction.UP.ordinal() && Math.abs(pad.m_20186_()-2.052)<.01,"reattach to second surface");
            air(FACE);
        }
        if(tick==136)ok(pad.side()<0 && !boom(pad),"second drop unarmed");
        if(tick==156){
            ok(pad.side()==1 && Math.abs(pad.m_20186_()-.052)<.01,"reattach to floor");
            pad=reload(pad);
            p.m_8999_(w,.5,0,5.9,0,0);
            target=husk(.5,6.65);
        }
        if(tick==161){
            ok(!boom(pad) && !pad.m_213877_(),"owner and near miss do not trigger");
            p.m_21051_(net.minecraft.world.entity.ai.attributes.Attributes.f_22276_).m_22100_(100);
            p.m_21153_(100);
            target.m_6034_(.55,0,5.85);second=husk(.4,5.85);
        }
        if(tick==166){
            log("self position="+p.m_20182_()+" hp="+p.m_21223_()+" total="+exploded.size()+" enemy="+target.m_21223_());
            ok(boom(pad) && exploded.size()==2 && p.m_21223_()<100,"owner does not block enemy, self splash, no double blast");
            p.m_8999_(w,.5,0,.5,0,0);gone(target);gone(second);
            target=husk(1.01,6.01);pad=ground();near=place(p,true,new BlockPos(2,-1,5),Direction.UP);
        }
        if(tick==170){
            ok(!boom(pad) && !boom(near),"octagonal corner clearance");
            target.m_6034_(-.7,0,6.7);
        }
        if(tick==174){
            ok(!boom(pad),"edge remained clear");target.m_6034_(1.65,0,4.3);
        }
        if(tick==178){
            ok(boom(pad) && !boom(near) && !near.m_213877_(),"swept crossing, no chain");gone(target);gone(near);
            pad=ground();
            Entity cow=EntityType.f_20557_.m_20615_(w);
            cow.m_6034_(.5,0,5.5);
            if(cow instanceof net.minecraft.world.entity.Mob mob)mob.m_21557_(true);
            w.m_7967_(cow);
            w.m_7967_(new net.minecraft.world.entity.item.ItemEntity(w,.5,0,5.5,new ItemStack(net.minecraft.world.item.Items.f_42416_)));
        }
        if(tick==184){
            ok(!boom(pad) && !pad.m_213877_(),"passive and dropped item ignored");
            gone(pad);stone(FACE);
            pad=wall();target=husk(.5,6.31);
        }
        if(tick==189){
            ok(!boom(pad),"solid partition ignored");gone(target);gone(pad);Bench.clear();
            Bench.put(0,"rf2_reticles:satchel_contact",3);
            ok((boolean)call(FieldKit.class,"start",p,FieldKit.Kind.CONTACT,InteractionHand.MAIN_HAND,false),"hand cast");
        }
        if(tick==211){
            ok(Bench.number(FieldKit.SENSOR.get())==2 && w.m_45976_(Satchel.class,ALL).stream().anyMatch(s->s.contact() && s.side()>=0),
                    "held contact spent exactly one, attached");
            p.m_150109_().m_6836_(3,p.m_21205_().m_41777_());
            equip(p,"pistol",FireMode.SEMI);
        }
        if(tick==233)ok((boolean)call(FieldKit.class,"start",p,FieldKit.Kind.CONTACT,InteractionHand.OFF_HAND,true),"mounted quick cast");
        if(tick==255){
            ok(Bench.number(FieldKit.SENSOR.get())==1 && w.m_45976_(Satchel.class,ALL).stream().filter(s->s.contact() && s.side()>=0).count()==2,
                    "mounted contact spent one, second attached");
            done=true;log("PASS");
        }
    }
}
