package localqa;

import static localqa.Probe.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import java.nio.file.*;
import java.util.Locale;
import java.util.concurrent.*;

/** Short silent walkthrough. Frames come only from this throwaway Minecraft framebuffer.
 * One sample per client tick, including the actual server replies and 3D item renderer. */
final class BenchFilm {
    static final boolean enabled=flags.contains("film") && flags.contains("ward");
    static int index;
    // PNG compression must not stall render or a LAN tick. Reading pixels
    // remains on Minecraft's render thread. Bound memory to twelve images.
    static final ExecutorService pool=Executors.newFixedThreadPool(3,task->{
        Thread worker=new Thread(task,"rf2-test-png");
        worker.setDaemon(true);
        return worker;
    });
    static final Semaphore slots=new Semaphore(12);
    static final java.util.Queue<Future<?>> saves=new ConcurrentLinkedQueue<>();
    static void capture(Minecraft mc,Path path)throws Exception{
        slots.acquire();
        var frame=Screenshot.m_92279_(mc.m_91385_());
        saves.add(pool.submit(()->{
            try(frame){frame.m_85066_(path);}
            finally{slots.release();}
            return null;
        }));
    }
    static void flush()throws Exception{
        pool.shutdown();
        for(var f:saves)f.get(20,TimeUnit.SECONDS);
        log("recorded "+saves.size()+" game frames");
    }
    static final Path folder=Path.of("workbench");
    static int pause(int stage) {
        if(!enabled)return 6;
        return switch(stage){
            case 3->21; case 4,10->38;case 5,7->21; case 6->28;
            case 8->14;case 9->17;case 11->21;case 12->35;case 13->16;default->6;
        };
    }
    static void sample(Minecraft mc,int stage,int age)throws Exception{
        if(!enabled || stage<1 || stage>=17 || stage==1 && age<3 || stage==16 && age>=10)return;
        if(index==0)Files.createDirectory(folder);
        if(index>=870)throw new AssertionError("recording unexpectedly long");
        String file=String.format(Locale.ROOT,"%04d_%02d.png",index++,stage);
        capture(mc,folder.resolve(file));
    }
    static void drag(Screen screen,int tick)throws Exception{
        var x=(int)field(screen,"left")+58;var y=(int)field(screen,"top")+56;
        // Arc across the preview, keeping the mouse within its clipped rectangle.
        if(tick==0)screen.m_6375_(x,y,0);
        if(tick>0 && tick<=44){
            double k=Math.PI/44,dx=1.25*(Math.cos(k*tick)-Math.cos(k*(tick-1)))*19;
            double dy=8*(Math.sin(k*tick)-Math.sin(k*(tick-1)));
            screen.m_7979_(x+24*(Math.cos(k*tick)-1),y+8*Math.sin(k*tick),0,dx,dy);
        }
        if(tick==44)screen.m_6348_(x-47,y,0);
    }
}
