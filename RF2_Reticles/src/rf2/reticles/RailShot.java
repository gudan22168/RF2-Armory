package rf2.reticles;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import java.util.Optional;

public record RailShot(int shooter, Vec3 start, Vec3 end, int lead) {
    public static final ResourceLocation GUN=new ResourceLocation("rf2","railgun");
    public static final int RANGE=80;

    public static Vec3 echoPosition(LivingEntity target,float partial) {
        return target.m_20318_(partial).m_82520_(0,target.m_20206_()*.52,0);
    }

    public static boolean inRange(Vec3 origin,Vec3 echo) {
        return origin.m_82557_(echo)<=RANGE*RANGE;
    }

    private static void writePoint(FriendlyByteBuf buf,Vec3 point) {
        buf.writeDouble(point.f_82479_); buf.writeDouble(point.f_82480_); buf.writeDouble(point.f_82481_);
    }
    private static Vec3 readPoint(FriendlyByteBuf buf) {
        return new Vec3(buf.readDouble(),buf.readDouble(),buf.readDouble());
    }

    public static void register() {
        DualPistols.NET.registerMessage(2,RailShot.class,(s,b)->{
            b.m_130130_(s.shooter); writePoint(b,s.start); writePoint(b,s.end); b.m_130130_(s.lead);
        },b->new RailShot(b.m_130242_(),readPoint(b),readPoint(b),b.m_130242_()),(s,ctx)->{
            var context=ctx.get();
            context.enqueueWork(()->RailBeam.receive(s));
            context.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    public void broadcast(ServerLevel level) {
        var nearby=new PacketDistributor.TargetPoint(start.f_82479_,start.f_82480_,start.f_82481_,RANGE+96,level.m_46472_());
        DualPistols.NET.send(PacketDistributor.NEAR.with(()->nearby),this);
    }
}
