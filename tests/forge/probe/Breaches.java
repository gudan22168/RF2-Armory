package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import static localqa.PerforationRange.*;
import com.tacz.guns.api.item.gun.FireMode;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeConfigSpec;
import rf2.reticles.CombatConfig;

final class Breaches {
    static final BlockPos AT=new BlockPos(0,1,9),SIDE=new BlockPos(1,1,9),REAR=new BlockPos(0,1,10);
    static final Vec3 POINT=new Vec3(.5,1.5,9);
    static final int END=716;
    static LivingEntity witness;
    static void rocket(LivingEntity who,String name,Vec3 center,Vec3 incoming){
        equip(who,name,name.equals("nano_gl")?FireMode.SEMI:name.equals("mkap97")?FireMode.AUTO:null);
        var b=ammo(who,center.m_82546_(incoming.m_82490_(.68)),incoming);
        b.m_20256_(incoming);b.m_8119_();
        ok(b.m_213877_(),"native projectile impact "+name);
    }
    static void strike(String name){
        rocket(p,name,POINT,new Vec3(0,0,2.1));
    }
    static int measure(String label)throws Exception{
        int lost=Cover.size(AT),d=depth(AT,8,8);
        log("BREACH "+label+" mask="+lost+" depth="+d+" next="+Cover.size(REAR)+" side="+Cover.size(SIDE));
        if(Cover.gone(AT)||lost>=4096)throw new AssertionError("missing cover "+label);
        return d;
    }
    static void resetWall(){
        block(AT,Blocks.f_50497_);block(SIDE,Blocks.f_50497_);block(REAR,Blocks.f_50016_);
    }
    static void beam(){
        equip(p,"railgun",null);
        fire(p,new Vec3(.5,1.5,6.2),new Vec3(0,0,11));
    }
    static void test(ServerLevel level,ServerPlayer actor)throws Exception{
        if(tick==24){
            setup(level,actor);
            resetWall();
            witness=husk(.5,11.7);
        }
        if(tick==34){
            strike("wasp");
            ok(measure("wasp")==16&&Cover.size(AT)>950,"rocket bored concrete");
            ok(witness.m_21223_()==500,"same explosion respects cover");
        }
        if(tick==35){
            equip(p,"pistol",null);
            fire(p,new Vec3(.5,1.5,6.2),new Vec3(0,0,9));
            ok(witness.m_21223_()<500,"pistol crossed actual rocket opening");
            witness.m_146870_();
        }
        if(tick==36){
            resetWall();block(REAR,Blocks.f_50497_);
            rocket(p,"wasp",new Vec3(.98,1.5,9),new Vec3(0,0,2.1));
            measure("seam");
            ok(Cover.size(AT)>600&&Cover.size(SIDE)>600&&Cover.size(REAR)==0,"both sides of seam, next layer intact");
        }
        if(tick==37){
            resetWall();strike("nano_gl");
            ok(measure("nano_gl")==16,"nano single concrete");
        }
        if(tick==38){
            resetWall();strike("nicw_gl");
            int d=measure("nicw_gl");
            ok(d>0&&d<16,"underbarrel partial");
            strike("nicw_gl");
            ok(measure("nicw_follow")==16,"underbarrel follow through");
        }
        if(tick==39){
            resetWall();
            satchel(p,new Vec3(.5,1.5,8.912));
            ok(measure("charge")==16,"charge opened wall");
        }
        if(tick==40){
            block(AT,Blocks.f_50075_);
            strike("wasp");
            int d=measure("iron");
            ok(d>0&&d<16,"iron holds first rocket");
            strike("wasp");
            ok(measure("iron_follow")==16,"repeated rocket deepens");
        }
        if(tick==41){
            resetWall();
            block(REAR,Blocks.f_50497_);
            BlockPos third=REAR.m_7918_(0,0,1);
            block(third,Blocks.f_50497_);
            beam();measure("beam");
            ok(depth(AT,8,8)==16&&depth(REAR,8,8)==16&&Cover.size(third)==0,"two rail traces");
            block(third,Blocks.f_50016_);
        }
        if(tick==42){
            for(var b:new net.minecraft.world.level.block.Block[]{Blocks.f_50752_, Blocks.f_50087_, Blocks.f_50080_}){
                block(AT,b);block(REAR,Blocks.f_50497_);strike("wasp");beam();
                ok(Cover.scar(AT)==null&&Cover.scar(REAR)==null&&!Cover.gone(AT),"stop special marks "+b);
            }
        }
        if(tick==43){
            resetWall();strike("tacz:rpg7");
            ok(Cover.scar(AT)==null,"other launcher unchanged");
        }
        if(tick==44){
            resetWall();param("BREACH",0);
            var key=(ForgeConfigSpec.IntValue)field(CombatConfig.class,"RAIL_CUTS");
            key.set(0);
            strike("wasp");beam();satchel(p,POINT.m_82520_(0,0,-.088));
            ok(Cover.scar(AT)==null,"special cuts disabled");
            param("BREACH",1);key.set(2);
        }
        if(tick==45){
            resetWall();strike("mkap97");
            ok(Cover.scar(AT)==null,"no premature adhesive cut");
        }
        if(tick==73){
            int d=measure("mkap97");
            ok(d>0&&d<16,"MKAP delayed partial");
            resetWall();
            for(int i=0;i<10;i++)rocket(p,"wasp",POINT.m_82520_((i%3-1)*.17,(i/3-1)*.13,0),new Vec3(0,0,2.1));
            measure("stress");
            ok(Cover.size(AT)>=2400&&Cover.size(AT)<3900&&!Cover.gone(AT)&&Cover.items()==0,"sustained blast leaves cover");
        }
        if(tick==645)ok(Cover.size(AT)>0,"blast persisted to deadline");
        if(tick==690)ok(!Cover.gone(AT)&&Cover.scar(AT)==null&&Cover.scar(SIDE)==null&&Cover.items()==0,"blast and adjacent masks recovered");
    }
}
