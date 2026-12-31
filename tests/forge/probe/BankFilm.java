package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import java.nio.file.*;
import java.util.Locale;

/** Two parallel lanes at different heights. Both rounds use the production entity, timer and bounce. */
final class BankFilm {
    static final int[] first=new int[2];
    static final EntityKineticBullet[] shots=new EntityKineticBullet[2];
    static final Path folder=Path.of("lanes");
    static volatile int at;
    static int previous=-1;
    static void sign(double x,double y,String text,String color)throws Exception{
        String snbt="{id:'minecraft:text_display',Rotation:[180f,0f],background:0,shadow:1b,"+
                "brightness:{block:15,sky:15},alignment:'center',line_width:400,"+
                "transformation:{translation:[0f,0f,0f],scale:[1.75f,1.75f,1.75f],"+
                "left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]},"+
                "text:'{\"text\":\""+text+"\",\"color\":\""+color+"\",\"bold\":true}'}";
        var tag=TagParser.m_129359_(snbt);
        var label=EntityType.m_20645_(tag,w,e->e);
        label.m_6034_(x,y,1.85);
        ok(w.m_7967_(label),"lane marker "+text);
    }
    static void create(ServerLevel level,ServerPlayer actor)throws Exception{
        setup(level,actor);Bench.clear();
        for(int x=-21;x<=20;x++)for(int z=-13;z<=2;z++)for(int y=-1;y<=13;y++){
            var block=Blocks.f_50016_;
            boolean edge=x==-11||x==10;
            if(z==2){
                block=Blocks.f_50497_;
                if(y==3||y==8)block=Blocks.f_50505_;
                if(y==-1||y==4||y==9)block=Blocks.f_152559_;
                if(edge||Math.abs(x)>11)block=(y+4)%5==0 ? Blocks.f_50386_:Blocks.f_152555_;
            }else if(z>=0 && (y==-1 || y==4 || y==9)){
                block=Blocks.f_152555_;
                if(y<9 && x>=-10 && x<10 && z==0)block=(x+10)%5==0?Blocks.f_50075_:y<0?Blocks.f_50499_:Blocks.f_50543_;
            }else if(z>=0 && edge)block=Blocks.f_152555_;
            else if(z<0 && y==-1)block=Blocks.f_50505_;
            else if(y==1 && z<=-10 && x>=-1 && x<=0)block=Blocks.f_50470_;
            if(z>=0 || block!=Blocks.f_50016_)w.m_46597_(new BlockPos(x,y,z),block.m_49966_());
        }
        sign(6.5,8.12,"原装  /  38 刻","#ffbd77");
        sign(6.5,3.12,"短延时  /  20 刻","#6af0dc");
        for(double y:new double[]{3.12,8.12})sign(-6.5,y,"NANO GL    /    45°","#eeeeed");
        p.m_8999_(w,0,2,-9.5,0,0);
    }
    static void run(ServerLevel l,ServerPlayer player)throws Exception{
        if(tick==25)create(l,player);
        if(tick<30)return;
        at=tick;
        if(tick==113){
            double v=1.45/Math.sqrt(2);
            for(int i=0;i<2;i++){
                FuseTrial.gun(i==1,FireMode.AUTO);
                shots[i]=ammo(p,new Vec3(8.5,1.6+(1-i)*5,.5),new Vec3(-v,-v,0));
            }
            Bench.clear();
        }
        if(tick>113 && tick<180){
            int now=(int)l.m_46467_();
            for(int i=0;i<2;i++)if(first[i]==0 && FuseTrial.bouncing(shots[i]))first[i]=now;
            if(!shots[1].m_213877_() && shots[0].m_20182_().m_82520_(0,-5,0).m_82554_(shots[1].m_20182_())>1e-6)
                throw new AssertionError("lanes diverged "+tick);
        }
        if(tick==211){
            for(int i=0;i<2;i++){
                int t=FuseTrial.blasts.getOrDefault(shots[i],-1)-first[i];
                ok(t==(i==0?38:20) && shots[i].m_213877_(),"lane "+i+" delay="+t+" burst="+shots[i].m_20182_());
            }
            ok(FuseTrial.blasts.size()==2,"both visible blasts");BenchFilm.flush();
            done=true;log("PASS");
        }
    }
    static void client(Minecraft mc)throws Exception{
        if(done || at<55 || at>203 || mc.f_91074_==null || mc.f_91080_!=null)return;
        mc.f_91066_.f_92062_=true;
        if(at<80 || previous==at)return;
        int tick=at;
        previous=tick;
        Files.createDirectories(folder);
        BenchFilm.capture(mc,folder.resolve(String.format(Locale.ROOT,"%04d.png",tick)));
    }
}
