package rf2.reticles;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tacz.guns.api.item.IBlock;
import com.tacz.guns.block.GunSmithTableBlockB;
import com.tacz.guns.block.entity.GunSmithTableBlockEntity;
import com.tacz.guns.inventory.GunSmithTableMenu;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.extensions.IForgeBlockEntity;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** The core belongs to the root of one RF2 workbench. TaCZ saves and synchronizes
 * its ForgeData through the existing block entity save and update tags. */
@Mod.EventBusSubscriber(modid=FieldKit.MOD)
public final class RefitCore {
    private static final String KEY="rf2_reticles:refit_core";
    private RefitCore(){}
    public static boolean installed(GunSmithTableBlockEntity table){
        return Refit.TABLE.equals(table.getId())
                && table.m_58900_().m_60734_() instanceof GunSmithTableBlockB bench && bench.isRoot(table.m_58900_())
                && ((IForgeBlockEntity)table).getPersistentData().m_128471_(KEY);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void install(PlayerInteractEvent.RightClickBlock event){
        if(event.getUseBlock()==Event.Result.DENY || event.getUseItem()==Event.Result.DENY)return;
        var player=event.getEntity();
        var stack=event.getItemStack();
        // TaCZ consumes a normal empty-main-hand use before Minecraft tries the offhand.
        if(stack.m_41619_() && event.getHand()==InteractionHand.MAIN_HAND)stack=player.m_21206_();
        if(!stack.m_150930_(FieldKit.CORE.get()) || !player.m_6084_() || player.m_5833_())return;
        var level=event.getLevel();
        var hit=event.getPos();
        var state=level.m_8055_(hit);
        if(!(state.m_60734_() instanceof GunSmithTableBlockB bench))return;
        var root=bench.getRootPos(hit,state);
        if(level.m_7726_().m_7131_(root.m_123341_()>>4,root.m_123343_()>>4)==null
                || !(level.m_7702_(root) instanceof GunSmithTableBlockEntity table)
                || table.m_58901_() || !Refit.TABLE.equals(table.getId())
                || !table.m_58900_().m_60713_(bench) || !bench.isRoot(table.m_58900_())
                || table.m_58900_().m_61143_(GunSmithTableBlockB.FACING)!=state.m_61143_(GunSmithTableBlockB.FACING)
                || installed(table))return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if(!(level instanceof ServerLevel server))return;
        if(!TerrainPolicy.mayModify(server,player,root)
                || (!hit.equals(root) && !TerrainPolicy.mayModify(server,player,hit))){
            event.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        ((IForgeBlockEntity)table).getPersistentData().m_128379_(KEY,true);
        table.m_6596_();
        if(!player.m_7500_())stack.m_41774_(1);
        var block=table.m_58900_();
        server.m_7260_(root,block,block,2);
        var sound=ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation("minecraft","block.smithing_table.use"));
        if(sound!=null)server.m_5594_(null,root,sound,SoundSource.BLOCKS,.48f,1.15f);
    }

    /** A standard menu data slot, never a player flag or client ray cast. */
    public interface Access { Permit rf2$permit(); }
    public static final class Permit extends DataSlot {
        private GunSmithTableBlockEntity origin;
        private int received;
        void bind(GunSmithTableBlockEntity table){origin=table;}
        @Override public int m_6501_(){
            return origin==null?received:!origin.m_58901_() && installed(origin)?1:0;
        }
        @Override public void m_6422_(int value){received=value;}
    }
    public static boolean granted(GunSmithTableMenu menu){
        return Refit.TABLE.equals(menu.getBlockId()) && menu instanceof Access a
                && a.rf2$permit()!=null && a.rf2$permit().m_6501_()==1;
    }

    static void register(IEventBus bus){
        var codecs=DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS,FieldKit.MOD);
        codecs.register("refit_core",()->Recover.CODEC);
        codecs.register(bus);
    }
    /** TaCZ drops a single table from the FOOT part only. Follow the actual
     * surviving drop, including cancellations, creative mode and no-drop rules. */
    private static final class Recover extends LootModifier {
        static final Codec<Recover> CODEC=RecordCodecBuilder.create(i->codecStart(i).apply(i,Recover::new));
        Recover(LootItemCondition[] conditions){super(conditions);}
        @Override public Codec<? extends IGlobalLootModifier> codec(){return CODEC;}
        @Override protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> drops,LootContext context){
            if(!drops.isEmpty() && context.m_78953_(LootContextParams.f_81462_) instanceof GunSmithTableBlockEntity table
                    && installed(table) && drops.stream().anyMatch(stack->stack.m_41720_() instanceof IBlock item
                    && Refit.TABLE.equals(item.getBlockId(stack))))drops.add(new ItemStack(FieldKit.CORE.get()));
            return drops;
        }
    }
}
