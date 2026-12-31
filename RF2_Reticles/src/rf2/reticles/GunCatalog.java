package rf2.reticles;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IBlock;
import com.tacz.guns.api.item.GunTabType;
import com.tacz.guns.api.item.gun.AbstractGunItem;
import com.tacz.guns.item.AmmoItem;
import com.tacz.guns.item.GunSmithTableItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.eventbus.api.IEventBus;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Map;

/** Presentation aliases only. Never touch the id or stored counts on a player's stack. */
@Mod.EventBusSubscriber(modid="rf2_reticles",bus=Mod.EventBusSubscriber.Bus.MOD)
public final class GunCatalog {
    private static final DeferredRegister<CreativeModeTab> TABS=DeferredRegister.create(Registries.f_279569_,FieldKit.MOD);
    public static final RegistryObject<CreativeModeTab> ARMORY=TABS.register("armory",()->
            CreativeModeTab.m_257815_(CreativeModeTab.Row.TOP,0)
                .m_257941_(Component.m_237115_("itemGroup.rf2_reticles.armory"))
                .m_257737_(() -> GunItemBuilder.create().setId(new ResourceLocation("rf2","railgun"))
                    .setFireMode(FireMode.SEMI).build()).m_257652_());
    static void register(IEventBus bus){TABS.register(bus);}
    private static final Map<String, String> MODES = Map.of(
            "rf2:nicw_gl","rf2:nicw", "rf2:shotgun_fire","rf2:shotgun");
    public static String canonical(String id) {
        return id == null ? null : MODES.getOrDefault(id,id);
    }
    private static String base(ItemStack stack) {
        if (!(stack.m_41720_() instanceof IGun gun)) return null;
        var id = gun.getGunId(stack);
        return id != null && "rf2".equals(id.m_135827_()) ? MODES.get(id.toString()) : null;
    }

    public static ItemStack preview(ItemStack original) {
        String id=base(original);
        return id==null ? original : GunItemBuilder.create().setId(new ResourceLocation(id)).setFireMode(FireMode.AUTO).build();
    }

    private static ResourceLocation id(ItemStack stack){
        var item=stack.m_41720_();
        return item instanceof IGun gun?gun.getGunId(stack):item instanceof IAmmo ammo?ammo.getAmmoId(stack):
                item instanceof IBlock block?block.getBlockId(stack):null;
    }
    private static boolean ours(ResourceLocation id){return id!=null && "rf2".equals(id.m_135827_());}
    // Keep TaCZ's own defaults (mode, attachments, loaded ammunition and block NBT).
    // Rebuild from currently loaded pack entries when the creative contents refresh.
    private static void add(BuildCreativeModeTabContentsEvent e,Iterable<ItemStack> stacks,java.util.Set<ResourceLocation> seen){
        for(var stack:stacks){
            var key=id(stack);
            if(ours(key) && !MODES.containsKey(key.toString()) && seen.add(key))e.m_246342_(stack);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void filter(BuildCreativeModeTabContentsEvent event) {
        if(ARMORY.isPresent() && event.getTab()==ARMORY.get()){
            var seen=new java.util.LinkedHashSet<ResourceLocation>();
            add(event,GunSmithTableItem.fillItemCategory(),seen);
            for(var group:new GunTabType[]{GunTabType.PISTOL,GunTabType.SMG,GunTabType.SHOTGUN,GunTabType.RIFLE,
                    GunTabType.DMR,GunTabType.SNIPER,GunTabType.MG,GunTabType.RPG})
                add(event,AbstractGunItem.fillItemCategory(group),seen);
            add(event,AmmoItem.fillItemCategory(),seen);
            event.accept(FieldKit.CORE);
            event.accept(FieldKit.FUSE);
            event.accept(FieldKit.GUIDE);
            for(var kind:new FieldKit.Kind[]{FieldKit.Kind.FRAG,FieldKit.Kind.FIRE,FieldKit.Kind.SHOCK,
                    FieldKit.Kind.PACK,FieldKit.Kind.CONTACT,FieldKit.Kind.SPIDER,FieldKit.Kind.DUEL})event.accept(kind::item);
            return;
        }
        var hide=new ArrayList<ItemStack>(2);
        boolean nativeTab="tacz".equals(event.getTabKey().m_135782_().m_135827_());
        // TabVisibility is promoted by an access transformer at runtime only.
        net.minecraftforge.common.util.MutableHashedLinkedMap<ItemStack,?> entries=event.getEntries();
        for (var entry:entries)
            if (nativeTab ? ours(id(entry.getKey())) : base(entry.getKey())!=null) hide.add(entry.getKey());
        for (var stack:hide) entries.remove(stack);
    }
}
