package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import java.util.BitSet;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeConfigSpec;
import rf2.reticles.CombatConfig;

/** Same hit point and a real TaCZ projectile every time. No direct manipulation of port damage. */
final class PerforationRange {
    static final String[] GUNS={"pistol","nano_mp","nicw","assault_rifle","precision_rifle","hmg","sniper_rifle","tacz:m95"};
    static final String[] NAMES={"planks","concrete","polished_deepslate","iron","double_concrete"};
    static final Block[] TYPES={Blocks.f_50705_,Blocks.f_50497_,Blocks.f_152555_,Blocks.f_50075_,Blocks.f_50497_};
    static final BlockPos FRONT=new BlockPos(0,1,5),NEXT=new BlockPos(0,1,6);
    static final int END=30+GUNS.length*TYPES.length*2;
    static int count;
    static LivingEntity target;
    static void param(String key,double scale)throws Exception{
        ((ForgeConfigSpec.DoubleValue)field(CombatConfig.class,key)).set(scale);
    }
    static void block(BlockPos at,Block material){
        w.m_46597_(at,Blocks.f_50016_.m_49966_());
        w.m_46597_(at,material.m_49966_());
    }
    static int depth(BlockPos pos,int x,int y)throws Exception{
        var s=Cover.scar(pos);
        if(s==null)return 0;
        var mask=(BitSet)field(s,"holes");
        int dz=0;
        while(dz<16&&mask.get(dz*256+y*16+x))dz++;
        return dz;
    }
    static void fire(LivingEntity who,Vec3 start,Vec3 motion){
        var b=ammo(who,start,motion);
        b.m_8119_();
        if(!b.m_213877_())b.m_146870_();
    }
    static void test(ServerLevel level,ServerPlayer actor)throws Exception{
        if(tick==24){
            setup(level,actor);
            target=husk(.55,7.6);
            if(flags.contains("stockport"))param("IMPACT",0);
        }
        if(tick<28||tick%2!=0||count>=GUNS.length*TYPES.length)return;
        int row=count++;
        int mat=row%TYPES.length;
        String gun=GUNS[row/TYPES.length];
        boolean pair=mat==4;
        block(FRONT,TYPES[mat]);
        block(NEXT,pair?TYPES[mat]:Blocks.f_50016_);
        if(Cover.scar(FRONT)!=null||Cover.scar(NEXT)!=null)throw new AssertionError("stale wall");
        equip(p,gun,null);
        target.f_19802_=0;
        target.m_21153_(500);target.m_7311_(0);target.m_21219_();
        target.m_20256_(Vec3.f_82478_);
        target.m_6034_(.55,0,7.6);
        int first=0,pass=0,cut=0,initial=0,firstDepth=0;
        // Shoot the middle of a 4x4 port panel, slightly off the cell boundary.
        for(int n=1;n<=96;n++){
            fire(p,new Vec3(.552,1.446,1.5),new Vec3(0,0,11));
            int size=Cover.size(FRONT);
            if(n==1){initial=size;firstDepth=depth(FRONT,8,7);}
            if(first==0&&size>0)first=n;
            if(cut==0&&depth(FRONT,8,7)==16)cut=n;
            if(Cover.gone(FRONT)||pair&&Cover.gone(NEXT))throw new AssertionError("removed wall "+gun);
            if(target.m_21223_()<500){pass=n;break;}
        }
        log(String.format(Locale.ROOT,"COVER %s %s first=%d cut=%d pass=%d voxels=%d depth=%d final=%d second=%d damage=%.3f",gun,NAMES[mat],first,cut,pass,initial,firstDepth,Cover.size(FRONT),Cover.size(NEXT),500-target.m_21223_()));
        if(pass==0&&cut!=0&&!pair)throw new AssertionError("empty channel control failed "+gun+" at "+target.m_20182_());
        if(count==GUNS.length*TYPES.length)target.m_146870_();
        if(!flags.contains("stockport")&&!flags.contains("oldport")&&mat==1){
            int limit=switch(gun){case "pistol"->8;case "nano_mp"->17;case "assault_rifle","nicw"->3;
                case "hmg","sniper_rifle","precision_rifle"->1;default->96;};
            if(pass<=0||pass>limit)throw new AssertionError("concrete "+gun+" took "+pass);
        }
        if(count==GUNS.length*TYPES.length)ok(Cover.items()==0,"perforation matrix, no drops");
    }
}
