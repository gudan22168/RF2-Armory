package rf2.reticles;

import com.tacz.guns.api.resource.ResourceManager;
import net.minecraftforge.fml.common.Mod;

@Mod("rf2_reticles")
public final class Reticles {
    public Reticles(net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext context) {
        DualPistols.register();
        RailShot.register();
        APBounce.register();
        FieldKit.register(context);
        ResourceManager.registerExportResource(Reticles.class, "/packs/rf2_armory");
    }
}
