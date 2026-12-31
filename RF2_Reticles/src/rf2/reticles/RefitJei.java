package rf2.reticles;

import com.tacz.guns.api.item.builder.BlockItemBuilder;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/** Optional lookup only. No automatic transfer into a normal TaCZ menu. */
@JeiPlugin
public final class RefitJei implements IModPlugin {
    private record Bill(ResourceLocation id,List<ItemStack> inputs,ItemStack result){}
    private static final RecipeType<Bill> TYPE=RecipeType.create(FieldKit.MOD,"refit",Bill.class);
    @Override public ResourceLocation getPluginUid(){return new ResourceLocation(FieldKit.MOD,"jei");}
    @Override public void registerCategories(IRecipeCategoryRegistration registration){
        registration.addRecipeCategories(new Category(registration.getJeiHelpers().getGuiHelper()));
    }
    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration){
        var bench=ForgeRegistries.BLOCKS.getValue(new ResourceLocation("tacz","workbench_b"));
        if(bench!=null)registration.addRecipeCatalyst(BlockItemBuilder.create(bench).setId(Refit.TABLE).build(),TYPE);
        registration.addRecipeCatalyst(new ItemStack(FieldKit.CORE.get()),TYPE);
    }
    @Override public void registerRecipes(IRecipeRegistration registration){
        var level=Minecraft.m_91087_().f_91073_;
        if(level==null)return;
        var bills=new ArrayList<Bill>();
        for(var op:List.of(Refit.Op.MAKE,Refit.Op.MAKE_GUIDE)){
            var price=new java.util.LinkedHashMap<net.minecraft.world.item.Item,Integer>();
            if(!Refit.recipe(level,op,price))continue;
            var cost=new ArrayList<ItemStack>();
            price.forEach((item,n)->cost.add(new ItemStack(item,n)));
            bills.add(new Bill(op.guide()?Refit.MODULE_RECIPE:Refit.RECIPE,cost,new ItemStack(op.output())));
        }
        registration.addRecipes(TYPE,bills);
    }
    private static final class Category implements IRecipeCategory<Bill> {
        private final IDrawable icon,background,slot;
        Category(IGuiHelper gui){
            icon=gui.createDrawableItemStack(new ItemStack(FieldKit.CORE.get()));
            background=gui.createBlankDrawable(136,46);
            slot=gui.getSlotDrawable();
        }
        @Override public IDrawable getBackground(){return background;}
        @Override public IDrawable getIcon(){return icon;}
        @Override public RecipeType<Bill> getRecipeType(){return TYPE;}
        @Override public Component getTitle(){return Component.m_237115_("screen.rf2_reticles.bench");}
        @Override public ResourceLocation getRegistryName(Bill bill){return bill.id;}
        @Override public void setRecipe(IRecipeLayoutBuilder builder,Bill bill,IFocusGroup focus){
            int n=bill.inputs.size();
            for(int i=0;i<n;i++){
                int cols=Math.min(3,n-i/3*3);
                int x=27-(cols-1)*10+(i%3)*20,y=n<=3?15:5+i/3*20;
                builder.addSlot(RecipeIngredientRole.INPUT,x,y).setBackground(slot,-1,-1).addItemStack(bill.inputs.get(i));
            }
            builder.addSlot(RecipeIngredientRole.OUTPUT,110,15).setBackground(slot,-1,-1).addItemStack(bill.result);
        }
        @Override public void draw(Bill bill,IRecipeSlotsView slots,GuiGraphics g,double x,double y){
            g.m_280509_(104,9,132,37,0xff42464a);
            g.m_280509_(105,10,131,36,0xff00c9c4);
            g.m_280509_(106,11,130,35,0xff42464a);
            for(int u=72;u<=81;u+=9){
                for(int i=0;i<=6;i++){
                    g.m_280509_(u+i,16+i,u+4+i,18+i,0xff364249);
                    g.m_280509_(u+i,28-i,u+4+i,30-i,0xff364249);
                }
            }
        }
    }
}
