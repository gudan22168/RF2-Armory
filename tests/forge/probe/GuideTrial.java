package localqa;
import static localqa.Probe.*;
import static localqa.Range.*;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.*;
import rf2.reticles.*;

final class GuideTrial {
    private static final float[] yaw={-23,8,-15,0}, pitch={-7,10,-4,-5};
    private static final String[] scene={"wall","floor","corner"};
    private static final Map<String,BlockState> palette=new HashMap<>();
    private static void put(int x,int y,int z,String color){
        var b=palette.computeIfAbsent(color,k->ForgeRegistries.BLOCKS.getValue(new ResourceLocation("minecraft",k)).m_49966_());
        w.m_46597_(new BlockPos(x,y,z),b);
    }
    static void room(ServerLevel level,ServerPlayer actor){
        setup(level,actor);Bench.clear();
        for(int x=-12;x<=5;x++)for(int z=-4;z<=35;z++){
            boolean rim=x==-11 || x==3;
            int n=(z+6)%6;
            String tile=rim?"polished_blackstone":n==0?"polished_andesite":"smooth_stone";
            if(x==-3 || x==-4)tile=n==0?"light_gray_concrete":"cyan_concrete";
            if(x==2 || x==-10)tile=n<4?"yellow_concrete":"gray_concrete";
            if(x==-1 && n==3)tile="gray_concrete";
            put(x,-1,z,tile);
            put(x,7,z,n==0?"deepslate_tiles":x==-7 || x==0?(n==1?"polished_blackstone":"sea_lantern"):"gray_concrete");
            if(x==4 || x==-12 || z==34 || z==-4){
                for(int y=0;y<7;y++){
                    boolean post=z==34 || z==-4?(x+12)%5==0:n==0;
                    String wall=y==0?"polished_deepslate":y==5?"orange_concrete":y==6?"deepslate_tiles":
                            y==4?"gray_concrete":"stone_bricks";
                    if(y==1)wall="deepslate_bricks";
                    if(y==2 || y==3)wall=n==2?"cyan_terracotta":"gray_terracotta";
                    if(y==3 && n==2)wall="polished_basalt";
                    if(post)wall=(y==2 || y==3 || y==6)?"sea_lantern":"polished_basalt";
                    if(z==34 && x>=-6 && x<=-1 && y<=4)wall=y==4?"orange_concrete":x==-6 || x==-1?"yellow_concrete":"black_concrete";
                    put(x,y,z,wall);
                }
            }
        }
        for(int z=0;z<34;z+=6)for(int x=-11;x<=3;x++){
            put(x,6,z,"polished_blackstone_bricks");
            if(x==-8 || x==-7 || x==-1 || x==0)put(x,6,z,"sea_lantern");
        }
        for(int z:new int[]{8,20,28}){
            for(int x=-11;x<-6;x++)for(int y=0;y<4;y++)put(x,y,z,y==2?"orange_concrete":"deepslate_tiles");
            for(int y=0;y<5;y++)put(-7,y,z-1,y==1||y==2?"shroomlight":"polished_blackstone");
        }
        for(int x=-3;x<=0;x++)for(int y=0;y<2;y++)for(int z=15;z<17;z++)
            put(x,y,z,y==1?(x%2==0?"yellow_concrete":"black_concrete"):"polished_deepslate");
        for(int x=1;x<4;x++)for(int y=0;y<4;y++)put(x,y,24,y==2?"cyan_concrete":"deepslate_bricks");
        launcher=equip(p,"nano_gl",FireMode.AUTO);
        p.f_36095_.m_182423_();
    }
    private static final String[] names={"wall-module","wall-both","floor-module","floor-both","corner-module","corner-both",
            "bare","fuse","direct","hip","contact","off","third","hidden","restored","long-module","long-both","cover"};
    static final boolean enabled=flags.contains("guide") || flags.contains("guide4");
    private static final boolean tuned=flags.contains("guide4");
    private static EntityKineticBullet round;
    private static net.minecraft.world.item.ItemStack launcher;
    private static volatile int active=-1,captured=-1;
    private static int index,frame,started,first,lastFrame=-1,raised;
    private static volatile NanoPath.Trace preview;
    private static volatile NanoGuide.Flight profile;
    private static NanoPath.Trace exact;
    private static Vec3 landed;
    private static final List<Vec3> after=new ArrayList<>();
    private static boolean quick(int i){return i<6?(i&1)==1:i!=6 && i!=15;}
    private static boolean guide(int i){return i!=6 && i!=7;}
    private static boolean shows(int i){return i<6 || i==10 || i>=14 && i<17;}
    private static void limits()throws Exception{
        // Elevated lane outside the firing gallery. A low wall hides a point that
        // a lofted shot can still reach. No entity is queried by the renderer.
        var eye=new Vec3(8.5,13.5,.5);
        var arc=new Vec3(0,.65,1);
        var spec=new NanoGuide.Flight(1,.14f,0,60,38,.64);
        for(int z=0;z<20;z++)put(8,11,z,"stone");
        var clear=NanoPath.predict(p,eye,arc,spec,false,true);
        ok(clear!=null && clear.contact().f_82481_>10,"lofted contact visible on open ground");
        put(8,12,4,"stone");put(8,13,4,"stone");
        ok(NanoPath.predict(p,eye,arc,spec,false,true)==null,"no hint for hidden first contact over cover");
        put(8,12,4,"air");put(8,13,4,"air");
        var drop=new Vec3(0,-1,1);
        var open=NanoPath.predict(p,eye,drop,spec,false,true);
        put(8,12,3,"stone");put(8,13,3,"stone");
        var cut=NanoPath.predict(p,eye,drop,spec,false,true);
        ok(cut!=null && open!=null && cut.contact().equals(open.contact()) && cut.length()>0 && cut.length()<open.length()
                && cut.departure().stream().allMatch(pos->pos.f_82481_<3),"second wall cuts only the visible direction");
        ok(NanoPath.predict(p,eye,drop,new NanoGuide.Flight(1,.14f,0,1,38,.64),false,true)==null,"no prediction after projectile life");
        ok(NanoPath.predict(p,eye,new Vec3(0,110,0),spec,false,true)==null,"empty sky beyond range");
        ok(NanoPath.predict(p,eye,new Vec3(0,Double.NaN,1),spec,false,true)==null,"reject non-finite input");
        var unknown=eye.m_82520_(2048,0,0);
        ok(w.m_7726_().m_7131_(128,0)==null && NanoPath.predict(p,unknown,drop,spec,false,true)==null &&
                w.m_7726_().m_7131_(128,0)==null,"unknown chunks remain unloaded");
        var pos=new Vec3(8.5,13.5,2.84);
        ok(NanoPath.predict(p,pos,new Vec3(0,0,1),spec,false,true)==null,"no marker against the camera");
    }
    private static void timings(Minecraft mc)throws Exception{
        var p=mc.f_91074_;
        var origin=(Vec3)field(rf("NanoSight"),"source");
        var motion=(Vec3)field(rf("NanoSight"),"initial");
        long[] ns=new long[256];
        for(int i=-64;i<ns.length;i++){
            long start=System.nanoTime();
            var result=NanoPath.predict(p,origin,motion,profile,false,true);
            long end=System.nanoTime();
            if(i>=0)ns[i]=end-start;
            if(result==null || !result.equals(preview))throw new AssertionError("unstable estimate");
        }
        Arrays.sort(ns);
        log("FORECAST samples="+ns.length+" medianNs="+ns[127]+" p95Ns="+ns[243]+" approach="+preview.tick()+" departure="+preview.departure().size());
    }
    static void observe(EntityJoinLevelEvent e){
        if(e.getLevel() instanceof ServerLevel && e.getEntity() instanceof EntityKineticBullet b &&
           b.m_19749_()==p && b.getGunId().toString().equals("rf2:nano_gl"))round=b;
    }
    static void run(ServerLevel level,ServerPlayer actor)throws Exception{
        if(tick>2660)throw new AssertionError("No full ADS frame at "+index+" stage "+frame+" captured "+captured);
        if(tick==28)room(level,actor);
        if(tick<42)return;
        if(index==(tuned?6:names.length)){
            limits();
            ok(FuseTrial.blasts.size()==6,"six live shots, six explosions");
            log("PASS");done=true;return;
        }
        int i=index,angle=i<6?i/2:i>=15?3:0,now=(int)level.m_46467_();
        String tag=names[i];
        if(frame==0){
            p.m_8999_(level,(i==15 || i==16)?-4.5:.5,0,.5,yaw[angle],pitch[angle]);
            ok(p.m_21205_()==launcher,"same physical launcher "+tag);
            call(rf("NanoFuse"),"install",launcher,quick(i));
            call(rf("NanoGuide"),"install",launcher,guide(i));
            var gun=com.tacz.guns.api.item.IGun.getIGunOrNull(launcher);
            gun.setFireMode(launcher,i==8?FireMode.SEMI:FireMode.AUTO);gun.setCurrentAmmoCount(launcher,6);
            p.f_36095_.m_182423_();
            active=i;
        }
        if(frame==30 && captured!=i)return;
        if(i>=6 && frame==31){frame=0;index++;return;}
        if(frame==33){
            started=now;first=-1;round=null;landed=null;after.clear();
            var fired=IGunOperator.fromLivingEntity(p).shoot(()->pitch[angle],()->yaw[angle]);
            ok(fired==ShootResult.SUCCESS && round!=null,"TaCZ fired "+tag+" "+fired);
            var pos=round.m_20182_();var velocity=round.m_20184_();
            exact=NanoPath.predict(p,pos,velocity,profile,quick(i),true);
            log("SHOT "+tag+" origin="+pos+" initial="+velocity+" speed="+velocity.m_82553_()+" expected="+(exact==null?null:exact.contact()));
        }
        if(round!=null && !round.m_213877_() && FuseTrial.bouncing(round)){
            if(first<0){first=now;landed=round.m_20182_();}
            after.add(round.m_20182_());
        }
        if(frame==(tuned?55:90)){
            int burst=FuseTrial.blasts.getOrDefault(round,-1);
            int duration=quick(i)?(tuned?2:20):(tuned?4:38);
            ok(first>started && (burst-first)==duration && round.m_213877_() && after.size()==duration,
                    "TIMES "+tag+" hit="+(first-started)+" duration="+(burst-first)+" landed="+landed);
            ok(exact!=null,"actual launch is in view "+tag);
            double physics=exact.contact().m_82554_(landed),delta=preview.contact().m_82554_(landed),tail=0;
            // The last step can be shortened by the second surface, fuse or length cap.
            for(int k=1;k<Math.min(after.size(),exact.departure().size()-1);k++)
                tail=Math.max(tail,exact.departure().get(k).m_82554_(after.get(k)));
            log("FLIGHT "+tag+" liveTick="+(first-started)+" predictedTick="+preview.tick()+" matchedTick="+exact.tick()+
                " fuse="+duration+" marker="+delta+" replay="+physics+" tail="+tail+" length="+preview.length()+" nodes="+preview.departure().size());
            ok(exact.tick()==first-started && physics<.001 && tail<.001,"contact and outgoing samples match "+tag);
            ok(preview.length()<=4.40001 && preview.departure().size()<=duration+1,"fuse and range bounds "+tag);
            round=null;frame=0;index++;return;
        }
        frame++;
    }
    @SuppressWarnings("unchecked")
    static void client(Minecraft mc)throws Exception{
        int i=active;
        if(done || i<0 || mc.f_91074_==null || mc.f_91080_!=null)return;
        mc.m_91300_().m_94919_();mc.f_91065_.m_93076_().m_93795_(false);
        var op=IClientPlayerGunOperator.fromLocalPlayer(mc.f_91074_);
        boolean aim=i!=9;
        com.tacz.guns.client.input.AimKey.setControllerAimDown(aim);op.aim(aim);
        if(lastFrame!=i){
            lastFrame=i;raised=0;
            mc.f_91066_.f_92062_=i==13;
            mc.f_91066_.m_92157_(i==12?net.minecraft.client.CameraType.THIRD_PERSON_BACK:net.minecraft.client.CameraType.FIRST_PERSON);
            ((net.minecraftforge.common.ForgeConfigSpec.ConfigValue<String>)field(rf("FieldKit"),"TRAJECTORY")).set(i==10?"contact":i==11?"off":"full");
            return;
        }
        if(captured==i)return;
        var stack=mc.f_91074_.m_21205_();
        if(NanoGuide.fitted(stack)!=guide(i) || NanoFuse.fitted(stack)!=quick(i)
             || !NanoFuse.launcher(stack) || (com.tacz.guns.api.item.IGun.getIGunOrNull(stack).getFireMode(stack)==FireMode.SEMI)!=(i==8))return;
        float progress=op.getClientAimingProgress(1);
        if(aim?progress<.97f:progress>.03f){raised=0;return;}
        if(++raised<(i==0?42:18))return;
        profile=(NanoGuide.Flight)field(rf("NanoSight"),"flight");
        preview=(NanoPath.Trace)field(rf("NanoSight"),"path");
        Ward.save(mc,names[i]);
        log("SIGHT "+names[i]+" aim="+progress+" profile="+profile+" eye="+field(rf("NanoSight"),"source")+" velocity="+field(rf("NanoSight"),"initial")+
                " point="+(preview==null?"none":preview.contact())+" mode="+mc.f_91066_.m_92176_());
        ok((preview!=null)==shows(i),"visibility "+names[i]);
        if(shows(i)){
            ok(profile.valid() && Math.abs(profile.speed()-(tuned?2.4:2.9))<1e-5 && profile.ticks()==(tuned?4:38)
                && Math.abs(profile.rebound()-(tuned?.45:.64))<1e-5,"server profile "+names[i]);
            ok((preview.length()==0)==(i==10),"direction toggle "+names[i]);
        }
        if(i==17)ok(field(rf("NanoSight"),"initial")!=null,"active sight suppressed by real cover");
        if(i==0)timings(mc);
        captured=i;
    }
}
