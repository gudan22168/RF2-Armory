package localqa;

import static localqa.Probe.*;
import com.tacz.guns.api.item.IGun;
import java.util.*;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import rf2.reticles.*;

@JeiPlugin
public final class JeiProbe implements IModPlugin {
    private static volatile IJeiRuntime active;
    @Override public ResourceLocation getPluginUid(){return new ResourceLocation("localqa","armory");}
    @Override public void onRuntimeAvailable(IJeiRuntime r){active=r;}
    @Override public void onRuntimeUnavailable(){active=null;}
    static void showModule(){
        var focus=active.getJeiHelpers().getFocusFactory().createFocus(RecipeIngredientRole.OUTPUT,VanillaTypes.ITEM_STACK,new ItemStack(FieldKit.GUIDE.get()));
        active.getRecipesGui().show(focus);
    }
    static void verify(){
        var runtime=active;
        ok(runtime!=null,"JEI runtime loaded");
        var ids=new ArrayList<String>();
        int fuse=0,sensor=0,guide=0,core=0;
        for(ItemStack stack:runtime.getIngredientManager().getAllItemStacks()){
            if(stack.m_41720_() instanceof IGun gun && "rf2".equals(gun.getGunId(stack).m_135827_()))ids.add(gun.getGunId(stack).toString());
            if(stack.m_150930_(FieldKit.CORE.get()))core++;
            if(stack.m_150930_(FieldKit.FUSE.get()))fuse++;
            if(stack.m_150930_(FieldKit.GUIDE.get()))guide++;
            if(stack.m_150930_(FieldKit.SENSOR.get()))sensor++;
        }
        log("JEI weapons "+ids+" fuse="+fuse+" contact="+sensor+" guide="+guide+" core="+core);
        ok(ids.size()==14 && new HashSet<>(ids).size()==14 && !ids.contains("rf2:shotgun_fire")
                && !ids.contains("rf2:nicw_gl") && fuse==1 && sensor==1 && guide==1 && core==1,"JEI one listing per weapon and part");
        for(var item:List.of(FieldKit.FUSE.get(),FieldKit.GUIDE.get(),FieldKit.CORE.get())){
        var focus=runtime.getJeiHelpers().getFocusFactory().createFocus(RecipeIngredientRole.OUTPUT,VanillaTypes.ITEM_STACK,new ItemStack(item));
        var mgr=runtime.getRecipeManager();
        long matches=mgr.createRecipeCategoryLookup().limitFocus(List.of(focus)).get().mapToLong(cat->{
            long size=mgr.createRecipeLookup(cat.getRecipeType()).limitFocus(List.of(focus)).get().count();
            var uid=cat.getRecipeType().getUid().toString();
            log("JEI lookup "+uid+" results="+size);
            if(size>0)ok(uid.equals(item==FieldKit.CORE.get()?"minecraft:crafting":"rf2_reticles:refit"),"correct recipe category for "+item);
            return size;
        }).sum();
        ok(matches==1,"JEI one crafting recipe for "+(item==FieldKit.FUSE.get()?"short fuse":item==FieldKit.GUIDE.get()?"trajectory module":"refit core"));
        }
    }
}
