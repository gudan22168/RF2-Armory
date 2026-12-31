package localqa;

import static localqa.Probe.*;
import io.netty.channel.*;
import io.netty.util.ReferenceCountUtil;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.concurrent.TimeUnit;
import net.minecraft.network.Connection;

/** Test mod only. Delay already decoded play messages on the existing local B channel.
 * No listening sockets. Phase barriers never carry gameplay data. */
final class TestDelay extends ChannelInboundHandlerAdapter {
    private static final int MS=80;
    private static TestDelay active;
    private final ArrayList<Long> samples=new ArrayList<>();
    static void start(Connection link) throws Exception {
        if(active!=null || !flags.contains("delay80"))return;
        Channel ch=(Channel)field(link,"f_129468_");
        if(!(ch.remoteAddress() instanceof InetSocketAddress r) || !r.getAddress().isLoopbackAddress()
                || !ch.isActive())throw new IllegalStateException("Local game fixture required");
        active=new TestDelay();
        ch.pipeline().addBefore("packet_handler","qa_delay80",active);
        log("DELAY local viewer B inbound 80ms");
    }
    @Override public void channelRead(ChannelHandlerContext ctx,Object message){
        long start=System.nanoTime();
        ctx.executor().schedule(()->{
            if(!ctx.channel().isActive()){ReferenceCountUtil.release(message);return;}
            synchronized(samples){samples.add(System.nanoTime()-start);}
            ctx.fireChannelRead(message);
        },MS,TimeUnit.MILLISECONDS);
    }
    @Override public void channelReadComplete(ChannelHandlerContext ctx){
        ctx.executor().schedule(()->{if(ctx.channel().isActive())ctx.fireChannelReadComplete();},MS,TimeUnit.MILLISECONDS);
    }
    static void finish(){
        if(!flags.contains("delay80"))return;
        long[] values;
        synchronized(active.samples){values=active.samples.stream().mapToLong(Long::longValue).sorted().toArray();}
        ok(values.length>10 && values[values.length/2]>=79_000_000L,"observed message delay");
        log("DELAYED count="+values.length+" medianMs="+values[values.length/2]/1e6+" p95Ms="+values[(values.length*95)/100]/1e6);
    }
}
