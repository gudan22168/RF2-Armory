package rf2.reticles.mixin;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.tacz.guns.crafting.GunSmithTableSerializer;
import com.tacz.guns.resource.manager.CommonDataManager;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import rf2.reticles.ArmoryRules;

// Supply the same patched tree to the TaCZ parser and its network cache.
// Do not replace the manager, its serializers, or any other pack's JSON.
@Mixin(value=CommonDataManager.class,remap=false)
abstract class ArmoryData {
    @ModifyVariable(method="apply",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private Map<ResourceLocation,JsonElement> rf2$guns(Map<ResourceLocation,JsonElement> raw){
        return ArmoryRules.guns(this,raw);
    }
}

@Mixin(value=GunSmithTableSerializer.class,remap=false)
abstract class ArmoryRecipes {
    @ModifyVariable(method="fromJson",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private JsonObject rf2$recipe(JsonObject input,ResourceLocation id,JsonObject original){
        return ArmoryRules.recipe(id,input);
    }
}
