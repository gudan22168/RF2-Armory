package rf2.reticles;

import java.util.Arrays;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=FieldKit.MOD,value=Dist.CLIENT)
public final class IffClient {
    private static int[] contacts=new int[0];
    private IffClient(){}
    static void receive(int[] ids){contacts=ids;}
    static boolean hostile(Player viewer,LivingEntity e){
        if(viewer==null || viewer==e || !e.m_6084_() || e.m_5833_() || e.m_20145_())return false;
        return Arrays.binarySearch(contacts,e.m_19879_())>=0 || e instanceof Enemy && !viewer.m_7307_(e);
    }
    @SubscribeEvent public static void respawn(ClientPlayerNetworkEvent.Clone e){contacts=new int[0];}
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut e){contacts=new int[0];}
}
