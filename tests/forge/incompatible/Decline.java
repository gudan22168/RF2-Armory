package localqa;

import net.minecraft.client.Minecraft;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("localqa")
public class Decline {
    int ticks,failed;
    public Decline(){
        var nonce=System.getProperty("rf2.qa.session","");
        if(!nonce.matches("[0-9a-f]{32}") || !java.nio.file.Files.isRegularFile(java.nio.file.Path.of(".rf2-"+nonce)))
            throw new IllegalStateException("Isolated QA only");
        MinecraftForge.EVENT_BUS.addListener(this::client);
    }
    void client(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.m_91087_();var s=mc.f_91080_;
        if(Loopback.startup(mc))return;
        if(s!=null){
            String name=s.getClass().getName();
            if(name.contains("Mismatch") || name.contains("Disconnected") || name.contains("Incompatible")){
                if(++failed==20)try{
                    try(var shot=net.minecraft.client.Screenshot.m_92279_(mc.m_91385_())){
                        shot.m_85066_(java.nio.file.Path.of("reject.png"));
                    }
                    System.out.println("RFTEST REJECTED "+name+" "+s.m_96636_().getString());
                    System.out.println(name.contains("Mismatch")?"RFTEST PASS":"RFTEST FAIL not a protocol mismatch");mc.m_91395_();
                }catch(Exception ex){throw new RuntimeException(ex);}
            }
        }
        if(++ticks>2460 || mc.f_91074_!=null){System.out.println("RFTEST FAIL unexpected join/timeout");mc.m_91395_();}
    }
}
