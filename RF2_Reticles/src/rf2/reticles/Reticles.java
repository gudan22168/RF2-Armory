package rf2.reticles;

import com.tacz.guns.api.resource.ResourceManager;
import net.minecraftforge.fml.common.Mod;

@Mod("rf2_reticles")
public final class Reticles {
    public Reticles(net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext context) {
        CombatConfig.register(context);
        DualPistols.register();
        IffSync.register();
        RailShot.register();
        APBounce.register();
        FieldKit.register(context);
        Refit.register();
        ResourceManager.registerExportResource(Reticles.class, "/packs/rf2_armory");
    }
}
