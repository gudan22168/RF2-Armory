package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import static localqa.PerforationRange.*;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.gun.FireMode;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.LivingEntity;

/** Native TaCZ operation at 11.5 or 5.5 m. No custom projectiles, spread, timers, hit locations or velocities. */
final class Drill {
    private record Test(String gun,FireMode mode,int rounds,int interval,boolean witness){}
    private static final Test[] TESTS={
        new Test("hmg",FireMode.AUTO,6,4,true),
        new Test("assault_rifle",FireMode.AUTO,10,4,true),
        new Test("precision_rifle",FireMode.SEMI,3,8,true),
        new Test("sniper_rifle",FireMode.SEMI,1,1,true),
        new Test("nano_gl",FireMode.SEMI,1,1,false),
        new Test("wasp",FireMode.SEMI,1,1,false),
        new Test("railgun",null,1,1,true),
        new Test("nicw",FireMode.AUTO,10,4,true)
    };
    private static final Test[] CLOSE={
        new Test("pistol",FireMode.SEMI,12,5,true),
        new Test("machine_pistol",FireMode.AUTO,18,5,true),
        new Test("nano_mp",FireMode.AUTO,24,4,true),
        new Test("silenced_smg",FireMode.AUTO,24,4,true),
        new Test("shotgun",FireMode.AUTO,8,11,true),
        new Test("shotgun_fire",FireMode.SEMI,8,13,true),
        new Test("nicw_gl",FireMode.SEMI,2,15,false),
        new Test("mkap97",FireMode.AUTO,1,1,false)
    };
    private static final boolean NEAR=flags.contains("close");
    private static final Test[] LIST=NEAR?CLOSE:TESTS;
    private static final int SPAN=NEAR?140:85;
    static final int END=30+LIST.length*SPAN;
    private static final BlockPos AT=new BlockPos(0,1,NEAR?6:12);
    private static int fired,hit,first,initial;
    private static LivingEntity dummy;
    static void test(ServerLevel l,ServerPlayer actor)throws Exception{
        if(tick==24)setup(l,actor);
        if(tick<30||tick>=END)return;
        var test=LIST[(tick-30)/SPAN];int time=(tick-30)%SPAN;
        var op=IGunOperator.fromLivingEntity(p);
        if(time==0){
            fired=hit=first=initial=0;
            for(int x=-2;x<=2;x++)for(int y=0;y<4;y++)block(new BlockPos(x,y,AT.m_123343_()),Blocks.f_50497_);
            dummy=test.witness?husk(.5,AT.m_123343_()+2.5):null;
            equip(p,test.gun,test.mode);
        }
        if(time>=4&&time<SPAN-5)op.aim(true);
        if(time>=30&&time<SPAN-5){
            int n=Cover.size(AT);
            if(first==0&&n>0)first=fired;
            if(fired==1)initial=n;
            if(hit==0&&dummy!=null&&dummy.m_21223_()<500)hit=fired;
            if(fired<test.rounds&&(time-30)%test.interval==0){
                var r=op.shoot(()->0f,()->0f);
                if(r==ShootResult.SUCCESS)fired++;
                else log("trigger "+test.gun+" at "+time+" "+r);
            }
        }
        if(time==SPAN-5){
            op.aim(false);
            log("DRILL "+test.gun+" rounds="+fired+" first="+first+" initial="+initial+" hit="+hit+" final="+Cover.size(AT));
            if(fired!=test.rounds||Cover.gone(AT)||Cover.items()!=0)throw new AssertionError(test.gun+" shot count, wall or drops");
            if(!NEAR&&!flags.contains("olddrill")&&Cover.size(AT)==0)throw new AssertionError("no visible cuts "+test.gun);
            if(dummy!=null)dummy.m_146870_();
        }
    }
}
