package rf2.reticles;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.resource.index.CommonGunIndex;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** Called only by CS loadout enumerators. The real TaCZ index retains both secondary profiles. */
public final class BotCatalog {
    private BotCatalog(){}
    public static Set<Map.Entry<ResourceLocation,CommonGunIndex>> choices(){
        var visible=new LinkedHashSet<Map.Entry<ResourceLocation,CommonGunIndex>>();
        for(var row:TimelessAPI.getAllCommonGunIndex()){
            String id=row.getKey().toString();
            if(id.equals(GunCatalog.canonical(id)))visible.add(row);
        }
        return Collections.unmodifiableSet(visible);
    }
}
