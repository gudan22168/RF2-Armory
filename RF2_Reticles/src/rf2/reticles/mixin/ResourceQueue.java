package rf2.reticles.mixin;

import com.tacz.guns.api.resource.ResourceManager;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Mod constructors run concurrently. TaCZ 1.2.0-hotfix appends to an ordinary ArrayList. */
@Mixin(value=ResourceManager.class,remap=false)
abstract class ResourceQueue {
    @Redirect(method="registerExportResource",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static <E> boolean rf2$append(List<E> queue,E entry){
        synchronized(queue){return queue.add(entry);}
    }
}
