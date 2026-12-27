package localqa;
import static localqa.Probe.*;
import static localqa.Range.*;
import com.tacz.guns.api.item.IGun;
import java.util.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.*;
public class Cover {
    static final BlockPos WALL=new BlockPos(flags.contains("wall")?24:0,1,5);
    static int firstRemoved=-1;
    static LivingEntity behind;
    static Object scar(BlockPos at)throws Exception{
        Object data=call(Class.forName("dev.perforation.Scars"),"get",w.m_46745_(at));
        return ((Map<?,?>)field(data,"entries")).get(at.m_121878_());
    }
    static int size(BlockPos pos)throws Exception{
        var v=scar(pos);return v==null?0:((BitSet)field(v,"holes")).cardinality();
    }
    static boolean gone(BlockPos pos){return w.m_8055_(pos).m_60795_();}
    static long items(){return w.m_45976_(ItemEntity.class,new AABB(-4,-2,2,30,4,8)).size();}
    static void mark(BlockPos pos,LivingEntity actor,String gun,int k){
        String id=gun.contains(":")?gun:"rf2:"+gun;
        if(!(actor.m_21205_().m_41720_() instanceof IGun g)||!g.getGunId(actor.m_21205_()).toString().equals(id))
            equip(actor,id,null);
        int u=k<0?8:((k*37)%64)%8*2,v=k<0?8:((k*37)%64)/8*2;
        var start=new Vec3(pos.m_123341_()+(u+0.83)/16,pos.m_123342_()+(v+0.84)/16,1.7);
        var b=ammo(actor,start,new Vec3(0,0,10));b.m_8119_();
        if(!b.m_213877_())b.m_146870_();
    }
    static void build(BlockPos pos){w.m_46597_(pos,Blocks.f_50041_.m_49966_());}
    static void match(ServerLevel level,ServerPlayer player)throws Exception{
        BlockPos right=new BlockPos(27,1,5);
        if(tick==28){
            Cs.start(level,player);Cs.set(Cs.d,"paused",true);
            log("spawn="+w.m_220360_()+" radius="+w.m_7654_().m_6396_());
            ok((boolean)call(rf("Arena"),"protectedMap",w),"protected arena map");
            flag("BREAK_BLOCKS",true);flag("ALL_PACKS",false);
            build(WALL);build(right);back=husk(24.54,7.6);
            BlockPos spawnTest=new BlockPos(0,1,5);build(spawnTest);
            mark(spawnTest,Cs.shooter,"sniper_rifle",-1);
            mark(spawnTest,Cs.shooter,"railgun",-1);
            Breaches.rocket(Cs.shooter,"wasp",new Vec3(.5,1.5,5),new Vec3(0,0,2.1));
            ok(scar(spawnTest)==null&&!gone(spawnTest),"bot respected spawn radius");
        }
        if(tick==35){
            Cs.set(Cs.d,"paused",false);
            mark(WALL,Cs.shooter,"sniper_rifle",-1);
            Cs.set(Cs.d,"paused",true);
            log("first bot mask="+size(WALL)+" hp="+back.m_21223_());
            ok(size(WALL)>0&&back.m_21223_()<500,"bot cut and penetrated");
            back.m_146870_();
            mark(right,p,"tacz:m95",-1);
            ok(size(right)>0,"other pack player cut");
            var extra=new BlockPos(20,1,5);build(extra);
            var center=Vec3.m_82512_(extra);
            var destroy=com.tacz.guns.config.common.AmmoConfig.EXPLOSIVE_AMMO_DESTROYS_BLOCK;
            var initial=destroy.get();
            try{
                destroy.set(true);satchel(p,center);
                ok(!gone(extra),"arena timed charge cannot remove blocks");
                Breaches.rocket(p,"wasp",new Vec3(20.5,1.5,5),new Vec3(0,0,2.1));
                ok(size(extra)>900&&!gone(extra),"arena rocket opens reversible cover");
                for(String gun:List.of("wasp","tacz:m95")){
                    equip(p,gun,null);
                    var projectile=ammo(p,center,new Vec3(0,0,1));
                    com.tacz.guns.util.ExplodeUtil.createExplosion(p,projectile,10f,4f,true,true,center);
                    projectile.m_146870_();
                    ok(!gone(extra),"arena explosive packet kept cover "+gun);
                }
            }finally{destroy.set(initial);}
        }
        if(tick>=36&&tick<100){
            int i=tick-36;
            mark(WALL,Cs.shooter,i<42?"sniper_rifle":"tacz:m95",i);
            mark(right,p,i<42?"tacz:m95":"sniper_rifle",i);
            if(gone(WALL)||gone(right))throw new AssertionError("arena hole removed "+tick);
        }
        if(tick==102){
            log("match wall A="+size(WALL)+" B="+size(right)+" items="+items());
            for(var pos:List.of(WALL,right))
                ok(size(pos)*3>=4096*2&&size(pos)<4096&&!gone(pos)&&items()==0,"arena overrides break opt-in "+pos);
        }
        if(tick==715)for(var pos:List.of(WALL,right,new BlockPos(20,1,5)))ok(!gone(pos)&&scar(pos)==null,"arena recovered "+pos);
    }
    static void test(ServerLevel level,ServerPlayer player)throws Exception{
        if(tick==24){
            if(flags.contains("reuse")){
                w=level;p=player;
                ok(size(WALL)>0&&!gone(WALL),"scar reload n="+size(WALL));
                return;
            }
            setup(level,player);
            build(WALL);back=husk(.54,7.6);
            if(flags.contains("bot") || flags.contains("ap"))return;
            ok(items()==0,"no initial drops");
            var rail=new BlockPos(2,1,5);build(rail);
            behind=husk(2.54,7.6);
        }
        if(tick==34 && behind!=null){
            var rail=new BlockPos(2,1,5);
            mark(rail,p,"railgun",-1);
            log("rail control n="+size(rail)+" air="+gone(rail)+" health="+behind.m_21223_()+" at="+behind.m_20182_());
            ok(size(rail)>0 && size(rail)<250 && !gone(rail) && behind.m_21223_()<500,"rail penetrated with a narrow trace");
            behind.m_146870_();
        }
        if(flags.contains("reuse")){
            if(tick==650)ok(!gone(WALL) && scar(WALL)==null,"saved holes recovered");
            return;
        }
        if(tick==35){
            mark(WALL,p,"sniper_rifle",-1);
            log("perforation mask="+size(WALL)+" hp="+back.m_21223_());
            ok(size(WALL)>0&&back.m_21223_()<500,"real cut and projectile passthrough");
            back.m_146870_();
        }
        if(tick>=36&&tick<100){
            mark(WALL,p,"sniper_rifle",tick-36);
            if(gone(WALL))throw new AssertionError("unexpected removal "+tick);
        }
        if(tick==102){
            ok(size(WALL)*3>=4096*2 && size(WALL)<4096 && !gone(WALL)&&items()==0,"over threshold kept, no drops n="+size(WALL));
            if(flags.contains("savecase"))return;
            flag("ALL_PACKS",true);
            build(new BlockPos(3,1,5));
        }
        if(flags.contains("savecase"))return;
        if(tick>=104&&tick<168){
            var right=new BlockPos(3,1,5);
            mark(right,p,tick%2==0?"tacz:m95":"sniper_rifle",tick-104);
            if(gone(right))throw new AssertionError("all packs failed "+tick);
        }
        if(tick==169){
            var right=new BlockPos(3,1,5);
            ok(size(right)*3>=4096*2 && size(right)<4096&&!gone(right)&&items()==0,"mixed magazine all packs intact n="+size(right));
            flag("ALL_PACKS",false);build(new BlockPos(6,1,5));
        }
        if(tick>=170&&tick<236){
            var right=new BlockPos(6,1,5);
            if(!gone(right)){
                mark(right,p,tick<183?"sniper_rifle":"tacz:m95",tick-170);
                if(gone(right))firstRemoved=tick;
            }
        }
        if(tick==237){
            ok(firstRemoved>=183 && gone(new BlockPos(6,1,5)) && items()==1,"unmanaged last shot removed once, tick="+firstRemoved+" items="+items());
            flag("BREAK_BLOCKS",true);build(new BlockPos(9,1,5));
        }
        if(tick>=238&&tick<302){
            var right=new BlockPos(9,1,5);
            if(!gone(right))mark(right,p,"sniper_rifle",tick-238);
        }
        if(tick==303){
            ok(gone(new BlockPos(9,1,5)) && items()==2,"opt-in RF2 removal, one extra drop="+items());
            flag("BREAK_BLOCKS",false);
        }
        if(tick==688)ok(size(WALL)>0,"cut held before deadline");
        if(tick==714)ok(!gone(WALL)&&scar(WALL)==null,"recovered after 600t");
        if(tick==782)ok(!gone(new BlockPos(3,1,5)) && scar(new BlockPos(3,1,5))==null,"all packs recovered");
    }
}
