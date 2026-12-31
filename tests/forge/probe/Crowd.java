package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import rf2.reticles.Satchel;

/** Vanilla full-server tick-time ring, plus frames actually completed by the renderer.
 * Paired paths with/without devices. The tester stays in the same world throughout. */
final class Crowd {
    static final boolean smoke=flags.contains("crowdcheck");
    static final int N=smoke?60:1200, R=smoke?1:3, W=smoke?35:100;
    static final int[] layout={0,64,64,256,256};
    static final int[] spacing={1,1,2,1,2};
    static final AtomicLong frames=new AtomicLong();
    // Fixed-size circular buffer, no per-frame allocation. Publish after storing.
    static final long[] frameTimes=new long[1<<16];
    static final int MASK=frameTimes.length-1;
    static int frameIndex(long i){return (int)(i&MASK);}
    static final ArrayList<Satchel> list=new ArrayList<>();
    static final AABB AREA=new AABB(-30,-8,-22,30,18,48);
    static int test=-1,step,age,valid,shifts,contacts;
    static int count,distance;
    static long start,base;
    static LivingEntity target;
    static final long[] sample=new long[N];
    static final Path data=Path.of("timings.csv");
    static volatile int picture;
    static int taken;
    static void render(TickEvent.RenderTickEvent e){
        if(e.phase==TickEvent.Phase.END){
            frameTimes[frameIndex(frames.get())]=System.nanoTime();
            frames.incrementAndGet();
        }
    }
    static void client(net.minecraft.client.Minecraft mc)throws Exception{
        if(picture>taken){
            if(!flags.contains("nolod") && taken==0){
                log("DEVICE "+org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_RENDERER)
                    +" / Java "+System.getProperty("java.version")+" / "+mc.m_91268_().m_85441_()+"x"+mc.m_91268_().m_85442_());
                var model=field(rf2.reticles.FieldClient.Load.class,"far");
                ok(model!=null,"far contact model baked");
            }
            taken=picture;Ward.save(mc,"layout"+taken);
        }
    }
    static BlockPos at(int i){
        int width=(int)Math.sqrt(count);
        return new BlockPos((i%width-width/2)*distance,-1,2+(i/width)*distance);
    }
    static void begin()throws Exception{
        if(++test==layout.length){
            ok(contacts==640 && shifts==640,"all 640 supports and independent targets");
            done=true;log("PASS");return;
        }
        count=layout[test];distance=spacing[test];list.clear();
        p.m_8999_(w,.5,0,-5.5,0,13);
        for(int i=0;i<count;i++)ContactTrial.stone(at(i));
        for(int i=0;i<count;i++)list.add(ContactTrial.place(p,true,at(i),Direction.UP));
        age=0;step=0;
        log("LAYOUT "+test+" n="+count+" spacing="+distance);
    }
    static void sample(String movement,int series,int i)throws Exception{
        var s=w.m_7654_();
        if(i==0){start=System.nanoTime();base=frames.get();}
        // Reading the previous, completed server tick excludes the CSV write.
        sample[i]=s.f_129748_[Math.floorMod(s.m_129921_()-1,100)];
        if(i!=N-1)return;
        long end=System.nanoTime(),shown=frames.get();
        double seconds=(end-start)*1e-9,fps=(shown-base)/seconds;
        var order=sample.clone();Arrays.sort(order);
        String tag=test+","+count+","+distance+","+movement+","+series+",";
        log("METRIC "+tag+String.format(Locale.ROOT,"%d,%.3f,%.4f,%.4f,%.4f,%.2f",N,seconds,
                order[N/2]*1e-6,order[(int)Math.ceil(.95*N)-1]*1e-6,order[N-1]*1e-6,fps));
        if(order[0]<=0 || shown<=base)throw new AssertionError("invalid timer");
        int n=Math.toIntExact(shown-base)-1;
        if(n<2 || n>=frameTimes.length-2)throw new AssertionError("frame buffer overflow "+n);
        long[] intervals=new long[n];int slow=0;
        for(int k=0;k<n;k++){
            long dt=frameTimes[frameIndex(base+k+1)]-frameTimes[frameIndex(base+k)];
            intervals[k]=dt;
            if(dt>33_333_333L)slow++;
        }
        Arrays.sort(intervals);
        if(intervals[0]<=0)throw new AssertionError("frame order");
        log("FRAMETIME "+tag+String.format(Locale.ROOT,"%d,%.4f,%.4f,%.4f,%.4f,%d",n,
                intervals[n/2]*1e-6,intervals[(int)Math.ceil(n*.95)-1]*1e-6,intervals[(int)Math.ceil(n*.99)-1]*1e-6,intervals[n-1]*1e-6,slow));
        var csv=new StringBuilder();
        for(int v=0;v<N;v++)csv.append(tag).append(v).append(',').append(sample[v]).append('\n');
        Files.writeString(data,csv,StandardOpenOption.APPEND);
        ok(w.m_45976_(Satchel.class,AREA).size()==count && list.stream().allMatch(c->!c.m_213877_() && c.side()==1),
                "unchanged quantity and no owner triggers, layout "+test);
    }
    static void run(ServerLevel level,ServerPlayer actor)throws Exception{
        if(tick==24){
            setup(level,actor);
            p.m_8999_(w,.5,0,-5.5,0,13);
            Files.writeString(data,"layout,count,spacing,condition,series,tick,nanos\n");
        }
        if(tick<=100)return;
        if(test==-1){begin();return;}
        if(step<2){
            if(step==1){
                // Same triangle wave in the empty world and in all four layouts.
                int k=age%400;
                double z=-5.5+Math.min(k,400-k)*.20;
                p.m_8999_(w,.5,0,z,k<=200?0:180,19);
            }
            if(step==0 && age==18)picture=test+1;
            if(age>=W)sample(step==0?"still":"cross",1+(age-W)/N,(age-W)%N);
            if(++age==W+N*R){step++;age=0;}
            return;
        }
        if(count==0){begin();return;}
        if(step==2){
            if(age==0){
                p.m_8999_(w,.5,0,-11.5,0,12);
                for(int i=0;i<count;i++)ContactTrial.air(at(i));
            }
            if(age==1)ok(list.stream().allMatch(c->c.side()==-1),"all detached "+count);
            if(age==28){
                int attached=0;
                for(var c:list)if(c.side()==1 && c.m_20186_()<-.9 && c.m_20186_()>-1 && !c.m_213877_())attached++;
                ok(attached==count && w.m_45976_(Satchel.class,AREA).size()==count,"all reattached "+attached);
                shifts+=attached;
                p.m_8999_(w,.5,0,-5.5,0,13);
            }
            if(age>=W+28)sample("settled",1,age-W-28);
            if(++age>=W+28+N){p.m_8999_(w,.5,0,-11.5,0,12);age=0;step++;valid=0;}
            return;
        }
        if(tick%2==0){
            if(target!=null){
                ContactTrial.gone(target);target=null;
                if(!ContactTrial.boom(list.get(valid)))throw new AssertionError("miss on "+test+"/"+valid);
                ++valid;++contacts;
            }
            if(valid<count){
                var at=at(valid);
                target=husk(at.m_123341_()+.5,at.m_123343_()+.5);
                target.m_6034_(at.m_123341_()+.5,-1,at.m_123343_()+.5);
            }else{
                ok(w.m_45976_(Satchel.class,AREA).isEmpty() && contacts==ContactTrial.exploded.size(),"no missed or duplicated contacts "+count);
                for(int i=0;i<count;i++)ContactTrial.stone(at(i));
                begin();
            }
        }
    }
}
