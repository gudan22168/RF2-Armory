package rf2.reticles;

import com.tacz.guns.api.item.IGun;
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

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void filter(BuildCreativeModeTabContentsEvent event) {
        var hide=new ArrayList<ItemStack>(2);
        // TabVisibility is promoted by an access transformer at runtime only.
        net.minecraftforge.common.util.MutableHashedLinkedMap<ItemStack,?> entries=event.getEntries();
        for (var entry:entries)
            if (base(entry.getKey())!=null) hide.add(entry.getKey());
        for (var stack:hide) entries.remove(stack);
    }
}
