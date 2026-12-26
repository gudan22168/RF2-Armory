package localqa;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
@Mod("localqa")
public class StableStart {
    int t,n;
    volatile boolean done;
    public StableStart(){
        // This is a fixture mod for a disposable world. Refuse ordinary launcher profiles.
        var dir=java.nio.file.Path.of("").toAbsolutePath().normalize();
        String nonce=System.getProperty("rf2.qa.session","");
        if(!nonce.matches("[0-9a-f]{32}") || !java.nio.file.Files.isRegularFile(dir.resolve(".rf2-"+nonce)))
            throw new IllegalStateException("Use tests/forge/run.py in an isolated RF2 test directory.");

        MinecraftForge.EVENT_BUS.addListener(this::server);
        MinecraftForge.EVENT_BUS.addListener(this::client);
    }
    void server(TickEvent.LevelTickEvent e){
        if(done || e.phase!=TickEvent.Phase.END || !(e.level instanceof ServerLevel l) || l.m_6907_().isEmpty() || l!=l.m_7654_().m_129783_())return;
        if(++t==45) {
            var damage=com.tacz.guns.api.TimelessAPI.getCommonGunIndex(new net.minecraft.resources.ResourceLocation("rf2","pistol")).orElseThrow().getGunData().getBulletData().getDamageAmount();
            System.out.println("RFTEST stable override "+damage);
            System.out.println("RFTEST "+(damage==7.75f?"PASS":"FAIL stable override"));
            done=true;
        }
    }
    void client(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.m_91087_();var screen=mc.f_91080_;
        if(screen!=null && screen.m_96636_().getString().contains("实验性")){
            for(var el:screen.m_6702_())if(el instanceof net.minecraft.client.gui.components.Button b && b.m_6035_().getString().equals("继续")){
                b.m_5691_();break;
            }
        }
        if(++n>2600 || done)mc.m_91395_();
    }
}
