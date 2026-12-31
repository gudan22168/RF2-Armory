package localqa;

import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import rf2.reticles.*;

@Mod("localqa")
public final class Legacy11 {
    int t,n;
    volatile boolean done;
    Satchel satchel;
    public Legacy11(){
        String nonce=System.getProperty("rf2.qa.session","");
        if(!nonce.matches("[0-9a-f]{32}") || !java.nio.file.Files.isRegularFile(java.nio.file.Path.of(".rf2-"+nonce)))
            throw new IllegalStateException("Run in a disposable Forge world only");
        MinecraftForge.EVENT_BUS.addListener(this::server);
        MinecraftForge.EVENT_BUS.addListener(this::client);
    }
    void server(TickEvent.LevelTickEvent e){
        if(done || e.phase!=TickEvent.Phase.END || !(e.level instanceof ServerLevel l) || l.m_6907_().isEmpty() || l!=l.m_7654_().m_129783_())return;
        var p=l.m_6907_().get(0);
        if(++t==32){
            // Survival costs a fuse. The default creative fixture pays nothing.
            p.m_143403_(net.minecraft.world.level.GameType.SURVIVAL);
            if(p.m_7500_())throw new AssertionError("Legacy survival setup failed");
            System.out.println("RFTEST Legacy11 survival");
            p.m_8999_(l,.5,0,.5,0,0);
            var inv=p.m_150109_();inv.m_6211_();
            for(var k:FieldKit.Kind.values())inv.m_6836_(1+k.ordinal(),new ItemStack(k.item(),1+k.ordinal()));
            var gun=GunItemBuilder.create().setId(new ResourceLocation("rf2","nano_gl")).setAmmoCount(3)
                    .setAmmoInBarrel(false).setFireMode(FireMode.AUTO).build();
            gun.m_41714_(Component.m_237113_("Old / Nova"));
            inv.m_6836_(0,gun);
            l.m_46597_(new BlockPos(0,1,8),Blocks.f_50069_.m_49966_());
            satchel=new Satchel(FieldKit.PROJECTILE.get(),p,l);
            satchel.m_6034_(.5,1.5,6.85);satchel.m_20256_(new Vec3(0,0,1.5));l.m_7967_(satchel);
        }
        if(t==49){
            var tag=new net.minecraft.nbt.CompoundTag();satchel.m_7380_(tag);
            int remain=tag.m_128451_("Countdown");
            boolean ok=satchel.side()==2 && remain>45 && remain<64 && FieldKit.Kind.values().length==6;
            System.out.println("RFTEST Legacy11 "+satchel.m_20148_()+" side="+satchel.side()+" remaining="+remain);
            System.out.println("RFTEST "+(ok?"PASS":"FAIL bad 1.1 fixture"));done=true;
        }
    }
    void client(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.m_91087_();var s=mc.f_91080_;
        if(s!=null && s.m_96636_().getString().contains("实验性"))
            for(var el:s.m_6702_())if(el instanceof net.minecraft.client.gui.components.Button b && b.m_6035_().getString().equals("继续")){b.m_5691_();break;}
        if(++n>3000||done)mc.m_91395_();
    }
}
