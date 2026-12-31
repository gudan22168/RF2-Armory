package localqa;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import rf2.reticles.NanoFuse;
import java.util.List;
import com.tacz.guns.api.item.builder.BlockItemBuilder;
import com.tacz.guns.block.GunSmithTableBlockB;
import com.tacz.guns.block.entity.GunSmithTableBlockEntity;
import com.tacz.guns.inventory.GunSmithTableMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.extensions.IForgeBlockEntity;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.ForgeRegistries;

/** The same probe is compiled against each actual JAR. Only the new run can refer to NanoGuide. */
@Mod("localqa")
public final class Carry {
    private final List<String> flags=List.of(System.getProperty("rf2.lab","").split(","));
    private int t,n;
    private volatile boolean done;
    public Carry(){
        String nonce=System.getProperty("rf2.qa.session","");
        if(!nonce.matches("[0-9a-f]{32}") || !java.nio.file.Files.isRegularFile(java.nio.file.Path.of(".rf2-"+nonce)))
            throw new IllegalStateException("Use a disposable Forge world");
        MinecraftForge.EVENT_BUS.addListener(this::server);
        MinecraftForge.EVENT_BUS.addListener(this::client);
    }
    private static void install(String part,ItemStack item,boolean value)throws Exception{
        var method=Class.forName("rf2.reticles."+part).getDeclaredMethod("install",ItemStack.class,boolean.class);
        method.setAccessible(true);method.invoke(null,item,value);
    }
    private static boolean guided(ItemStack item)throws Exception{
        return (Boolean)Class.forName("rf2.reticles.NanoGuide").getMethod("fitted",ItemStack.class).invoke(null,item);
    }
    private static void check(ItemStack gun,int i,boolean guide)throws Exception{
        var type=IGun.getIGunOrNull(gun);
        if(!NanoFuse.launcher(gun) || NanoFuse.fitted(gun)!=(i%2==1) || guided(gun)!=guide ||
                type.getCurrentAmmoCount(gun)!=i+1 || type.getFireMode(gun)!=(i<2?FireMode.SEMI:FireMode.AUTO)
                || !("Nova "+i).equals(gun.m_41786_().getString()))
            throw new AssertionError("mismatched saved gun "+i+" "+gun);
    }
    /** Place a real TaCZ B workbench before the upgrade, then load the same
     * two blocks without re-placing them. The west half crosses a chunk border. */
    private void upgrade(ServerLevel l,net.minecraft.server.level.ServerPlayer p)throws Exception{
        var inv=p.m_150109_();
        var id=new ResourceLocation("rf2:armory");
        var key=new ResourceLocation("rf2_reticles:refit_core");
        var a=new BlockPos(0,0,3);
        var b=a.m_121945_(Direction.WEST);
        boolean before=flags.contains("table6");
        p.m_143403_(GameType.SURVIVAL);
        p.m_8999_(l,.5,0,.7,0,10);
        if(before){
            if(ForgeRegistries.ITEMS.containsKey(key))throw new AssertionError("wrong legacy build");
            inv.m_6211_();
            var gun=GunItemBuilder.create().setId(new ResourceLocation("rf2","nano_gl")).setAmmoCount(4)
                    .setAmmoInBarrel(false).setFireMode(FireMode.AUTO).build();
            gun.m_41714_(Component.m_237113_("Nova 3"));
            install("NanoFuse",gun,true);install("NanoGuide",gun,true);
            inv.m_6836_(12,gun);
            var block=(GunSmithTableBlockB)ForgeRegistries.BLOCKS.getValue(new ResourceLocation("tacz:workbench_b"));
            var state=block.m_49966_().m_61124_(GunSmithTableBlockB.FACING,Direction.WEST);
            var stack=BlockItemBuilder.create(block).setId(id).build();
            l.m_46597_(a,state);block.m_6402_(l,a,state,p,stack);
            l.m_7260_(a,state,state,2);
        }
        check(inv.m_8020_(12),3,true);
        if(!(l.m_7702_(a) instanceof GunSmithTableBlockEntity be) || !id.equals(be.getId())
                || !(l.m_8055_(b).m_60734_() instanceof GunSmithTableBlockB table)
                || !table.getRootPos(b,l.m_8055_(b)).equals(a))throw new AssertionError("missing saved RF2 table or partner");
        var state=((IForgeBlockEntity)be).getPersistentData();
        boolean finished=flags.contains("restore7");
        if(state.m_128471_(key.toString())!=finished)throw new AssertionError("wrong bench upgrade on load");
        if(before){
            System.out.println("RFTEST alpha.6 saved cross-chunk RF2 bench and dual Nano GL");
        }else{
            NetworkHooks.openScreen(p,be,buf->buf.m_130085_(id));
            if(!(p.f_36096_ instanceof GunSmithTableMenu m))throw new AssertionError("wrong workbench");
            var granted=Class.forName("rf2.reticles.RefitCore").getMethod("granted",GunSmithTableMenu.class);
            if(!granted.invoke(null,m).equals(finished))throw new AssertionError("menu failed to follow saved state");
            p.m_6915_();
            if(finished){
                if(!inv.m_8020_(0).m_41619_())throw new AssertionError("unexpected payment refund");
                System.out.println("RFTEST migrated bench reopened with refits and no extra charge");
            }else{
                System.out.println("RFTEST alpha.6 bench still present, initially locked, prior gun intact");
                inv.f_35977_=0;
                inv.m_6836_(0,new ItemStack(ForgeRegistries.ITEMS.getValue(key)));
                var hit=new BlockHitResult(Vec3.m_82512_(b),Direction.UP,b,false);
                var click=new PlayerInteractEvent.RightClickBlock(p,InteractionHand.MAIN_HAND,b,hit);
                MinecraftForge.EVENT_BUS.post(click);
                if(!click.isCanceled() || !state.m_128471_(key.toString()) || !inv.m_8020_(0).m_41619_())
                    throw new AssertionError("failed to upgrade inherited table");
                System.out.println("RFTEST activated inherited bench from neighboring chunk with one core");
            }
        }
        check(inv.m_8020_(12),3,true);
    }
    void server(TickEvent.LevelTickEvent e){
        if(done || e.phase!=TickEvent.Phase.END || !(e.level instanceof ServerLevel l) || l.m_6907_().isEmpty()
                || l!=l.m_7654_().m_129783_() || ++t!=45)return;
        try{
            var p=l.m_6907_().get(0);var inv=p.m_150109_();
            if(flags.contains("table6") || flags.contains("retrofit7") || flags.contains("restore7")){
                upgrade(l,p);
            }else if(flags.contains("carry3")){
                inv.m_6211_();
                for(int i=0;i<4;i++){
                    var item=GunItemBuilder.create().setId(new ResourceLocation("rf2","nano_gl")).setAmmoCount(i+1)
                            .setAmmoInBarrel(false).setFireMode(i<2?FireMode.SEMI:FireMode.AUTO).build();
                    item.m_41714_(Component.m_237113_("Nova "+i));
                    if(i%2==1)install("NanoFuse",item,true);
                    inv.m_6836_(9+i,item);
                }
                System.out.println("RFTEST alpha.3 saved four launchers, two with fuses");
            }else{
                boolean reload=flags.contains("reopen4");
                for(int i=0;i<4;i++){
                    var item=inv.m_8020_(9+i);
                    check(item,i,reload && i>=2);
                    if(!reload && i>=2)install("NanoGuide",item,true);
                    check(item,i,i>=2);
                }
                System.out.println("RFTEST "+(reload?"all four combinations persisted":"old launchers intact, two modules added"));
            }
            inv.m_6596_();p.f_36095_.m_182423_();
            System.out.println("RFTEST PASS");
        }catch(Throwable e1){System.out.println("RFTEST FAIL "+e1);e1.printStackTrace();}
        done=true;
    }
    void client(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.m_91087_();var s=mc.f_91080_;
        if(s!=null && s.m_96636_().getString().contains("实验性"))
            for(var el:s.m_6702_())if(el instanceof net.minecraft.client.gui.components.Button b && b.m_6035_().getString().equals("继续")){b.m_5691_();break;}
        if(++n>2500 || done)mc.m_91395_();
    }
}
