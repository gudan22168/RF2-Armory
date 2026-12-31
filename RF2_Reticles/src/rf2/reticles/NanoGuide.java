package rf2.reticles;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.config.common.AmmoConfig;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;

/** Sight hardware on the actual stack. The projectile never reads this flag. */
@Mod.EventBusSubscriber(modid=FieldKit.MOD)
public final class NanoGuide {
    private static final String PART="rf2:trajectory_module";
    private static final Map<ServerPlayer,Flight> last=new IdentityHashMap<>();
    private NanoGuide(){}
    public static boolean fitted(ItemStack stack){
        var tag=stack.m_41783_();
        return tag!=null && tag.m_128471_(PART) && NanoFuse.launcher(stack);
    }
    static boolean active(ItemStack stack){
        return fitted(stack) && ((IGun)stack.m_41720_()).getFireMode(stack)==FireMode.AUTO;
    }
    static void install(ItemStack stack,boolean enable){
        if(!NanoFuse.launcher(stack))throw new IllegalArgumentException("Expected Nano GL");
        if(enable)stack.m_41784_().m_128379_(PART,true);else stack.m_41749_(PART);
    }

    /** Server ballistics only. No aiming information, world geometry or target data is sent. */
    public record Flight(float speed,float gravity,float drag,int life,int ticks,double rebound){
        public boolean valid(){
            return speed>0 && speed<=128 && gravity>=0 && Float.isFinite(gravity)
                && drag>=0 && drag<=1 && life>0 && ticks>0 && ticks<=120 && rebound>=0 && rebound<=1;
        }
        public int duration(boolean quick){return quick?NanoFuse.shortened(ticks):ticks;}
        void write(FriendlyByteBuf b){
            b.writeFloat(speed);b.writeFloat(gravity);b.writeFloat(drag);
            b.writeInt(life);b.writeInt(ticks);b.writeDouble(rebound);
        }
        static Flight read(FriendlyByteBuf b){
            return new Flight(b.readFloat(),b.readFloat(),b.readFloat(),b.readInt(),b.readInt(),b.readDouble());
        }
    }
    private static final Flight UNAVAILABLE=new Flight(0,0,0,0,0,0);
    private static Flight read(){
        var index=TimelessAPI.getCommonGunIndex(APFuse.NANO).orElse(null);
        if(index==null)return UNAVAILABLE;
        var gun=index.getGunData();
        var data=gun.getBulletData();
        if(data==null)return UNAVAILABLE;
        // Nano GL has no TaCZ attachment slots. Match AmmoSpeedModifier.initCache
        // from this gun's AUTO profile, never the operator's previous hand cache.
        var mode=gun.getFireModeAdjustData(FireMode.AUTO);
        float speed=data.getSpeed()+(mode==null?0:mode.getSpeed());
        float velocity=(float)(speed*AmmoConfig.GLOBAL_BULLET_SPEED_MODIFIER.get())/20f;
        return new Flight(velocity,Math.max(0,data.getGravity()),Math.max(0,data.getFriction()),
                Math.max(1,(int)(data.getLifeSecond()*20)),NanoFuse.stock(),ArmoryRules.value("nano_gl","rebound"));
    }
    static void register(){
        DualPistols.NET.registerMessage(9,Flight.class,Flight::write,Flight::read,(s,c)->{
            var context=c.get();
            context.enqueueWork(()->NanoSight.update(s));
            context.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    @SubscribeEvent public static void refresh(TickEvent.PlayerTickEvent event){
        if(event.phase!=TickEvent.Phase.END || !(event.player instanceof ServerPlayer p))return;
        if(!active(p.m_21205_())){last.remove(p);return;}
        // Refresh an equipped sight after a pack reload without streaming predictions.
        if(last.containsKey(p) && (p.f_19797_ & 7)!=0)return;
        var current=read();
        if(!current.equals(last.put(p,current)))
            DualPistols.NET.send(PacketDistributor.PLAYER.with(()->p),current);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){last.remove(e.getEntity());}
    @SubscribeEvent public static void clone(PlayerEvent.Clone e){last.remove(e.getOriginal());}
    @SubscribeEvent public static void stop(ServerStoppedEvent e){last.clear();}
}
