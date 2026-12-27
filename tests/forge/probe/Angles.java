package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import static localqa.PerforationRange.*;
import java.util.BitSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.level.ExplosionEvent;

/** Cover geometry, whitelist and cancellation regressions. */
final class Angles {
    static final BlockPos CELL=new BlockPos(0,4,9);
    static final Vec3 CENTER=Vec3.m_82512_(CELL),NORTH=CENTER.m_82520_(0,0,-.5),IN=new Vec3(0,0,2.2);
    static boolean cancel;
    static int vetoes;
    static final double[] SCALES={.25,1,1.5,1};
    static final int[] counts=new int[3];
    static void veto(ExplosionEvent.Start event){
        if(cancel&&event.getLevel()==w){event.setCanceled(true);vetoes++;}
    }
    static BitSet holes()throws Exception{
        Object scar=Cover.scar(CELL);
        return scar==null?new BitSet():(BitSet)field(scar,"holes");
    }
    static void test(ServerLevel l,ServerPlayer actor)throws Exception{
        if(tick==24)setup(l,actor);
        if(tick>=30&&tick<36){
            Direction d=Direction.values()[tick-30];
            Vec3 n=Vec3.m_82528_(d.m_122436_());
            int axis=d.m_122429_()!=0?0:d.m_122430_()!=0?1:2;
            block(CELL,Blocks.f_50497_);
            Breaches.rocket(p,"wasp",CENTER.m_82549_(n.m_82490_(.5)),n.m_82490_(-2.2));
            BitSet holes=holes();
            for(int q=0;q<16;q++)if(!holes.get(0x888+((q-8)<<(4*axis))))throw new AssertionError("solid axis "+d+" at "+q);
            ok(holes.cardinality()>2000&&!Cover.gone(CELL),"through "+d+" n="+holes.cardinality());
        }
        if(tick==37){
            block(CELL,Blocks.f_50404_);
            Breaches.rocket(p,"wasp",CENTER,new Vec3(0,-2.2,0));
            var cut=holes();
            for(int i=cut.nextSetBit(0);i>=0;i=cut.nextSetBit(i+1))
                if((i&128)!=0)throw new AssertionError("cut outside slab");
            ok(!cut.isEmpty()&&!Cover.gone(CELL)&&cut.get(0x808),"top of bottom slab n="+cut.cardinality());
        }
        if(tick==38){
            block(CELL,Blocks.f_50497_);
            cancel=true;
            try{Breaches.rocket(p,"wasp",NORTH,IN);}finally{cancel=false;}
            ok(vetoes==1&&Cover.scar(CELL)==null&&!Cover.gone(CELL),"Forge veto left wall pristine");
        }
        if(tick==39){
            block(CELL,Blocks.f_50497_);
            equip(p,"wasp",null);
            var b=ammo(p,CENTER.m_82520_(0,0,-2.5),IN);
            var blast=CENTER.m_82520_(0,0,-1.52);
            com.tacz.guns.util.ExplodeUtil.createExplosion(p,b,10f,4f,true,false,blast);
            b.m_146870_();
            ok(Cover.scar(CELL)==null,"airburst beyond contact range");
        }
        // Keep changes to the file-backed world config separate from shots.
        // Read back the exact multiplier after Forge has finished its reload.
        if(tick==40||tick==54||tick==68||tick==82)param("BREACH",SCALES[(tick-40)/14]);
        if(tick==50||tick==64||tick==78){
            int i=(tick-50)/14;
            double setting=((net.minecraftforge.common.ForgeConfigSpec.DoubleValue)
                    field(rf2.reticles.CombatConfig.class,"BREACH")).get();
            ok(setting==SCALES[i],"Forge blast scale "+setting);
            block(CELL,Blocks.f_50497_);
            Breaches.rocket(p,"wasp",NORTH,IN);
            counts[i]=Cover.size(CELL);
        }
        if(tick==79){
            ok(0<counts[0]&&counts[0]<counts[1]&&counts[1]<counts[2]&&counts[2]<4096,"blast scales "+java.util.Arrays.toString(counts));
        }
        if(tick==94){
            for(int x=0;x<=1;x++)for(int y=4;y<=5;y++)block(new BlockPos(x,y,9),Blocks.f_50497_);
            Breaches.rocket(p,"wasp",new Vec3(.985,4.985,9),new Vec3(.72,.82,2.2));
            int total=0;
            for(int x=0;x<=1;x++)for(int y=4;y<=5;y++){
                var pos=new BlockPos(x,y,9);
                int size=Cover.size(pos);total+=size;
                if(size<250||Cover.gone(pos))throw new AssertionError("seam "+pos+" "+size);
            }
            ok(total>=1900&&total<3600,"oblique strike across four corners n="+total);
        }
        if(tick==95){
            for(int x=0;x<=1;x++)for(int y=4;y<=5;y++)block(new BlockPos(x,y,9),Blocks.f_50497_);
            block(new BlockPos(1,4,8),Blocks.f_50497_);
            Breaches.rocket(p,"wasp",new Vec3(.95,4.5,9),IN);
            ok(Cover.size(CELL)>400&&Cover.scar(new BlockPos(1,4,9))==null,"adjacent concealed panel stays intact");
        }
        if(tick==96){
            block(CELL,Blocks.f_50497_);
            equip(p,"hmg",null);
            for(int i=0;i<16;i++){
                double u=.1+.8*(i%4)/3,v=.1+.8*(i/4)/3;
                fire(p,new Vec3(u,4+v,2.1),new Vec3(0,0,12));
            }
            ok(Cover.size(CELL)>1550&&!Cover.gone(CELL),"distributed HMG burst n="+Cover.size(CELL));
        }
    }
}
