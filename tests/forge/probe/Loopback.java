package localqa;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;

/** Start from the normal title screen, after the first resource reload.
 * Limit retries to the stock client timeout before the first join. A dropped
 * game connection, mismatch or other rejection must never turn into a pass. */
final class Loopback {
    static int tries,elapsed;
    static boolean connected;
    static boolean startup(Minecraft mc){
        if(mc.f_91074_!=null)connected=true;
        if(connected || mc.f_91080_==null)return false;
        if(mc.f_91080_ instanceof TitleScreen){
            if(mc.m_91265_()==null && ++elapsed==42){
                int port=Integer.getInteger("rf2.localport",-1);
                if(port<1024 || port>65535)throw new IllegalStateException("Unexpected loopback fixture");
                String url="127.0.0.1:"+port;
                System.out.println("RFTEST LOCALJOIN "+(++tries));
                ConnectScreen.m_278792_(new TitleScreen(),mc,ServerAddress.m_171864_(url),
                        new ServerData("Local QA",url,false),false);
            }
            return true;
        }
        if(mc.f_91080_.getClass()==DisconnectedScreen.class && tries>0 && tries<3){
            try{
                var field=DisconnectedScreen.class.getDeclaredField("f_95988_");field.setAccessible(true);
                var reason=((Component)field.get(mc.f_91080_)).getString();
                if(reason.equals("连接超时") || reason.equalsIgnoreCase("Timed out")){
                    System.out.println("RFTEST LOGIN_TIMEOUT "+tries+" before joining");
                    elapsed=0;mc.m_91152_(new TitleScreen());return true;
                }
            }catch(ReflectiveOperationException ignored){return false;}
        }
        return false;
    }
}
