package rf2.reticles.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.block.entity.GunSmithTableBlockEntity;
import com.tacz.guns.client.model.bedrock.BedrockModel;
import com.tacz.guns.client.renderer.block.GunSmithTableRenderer;
import com.tacz.guns.client.resource.index.ClientBlockIndex;
import com.tacz.guns.resource.pojo.BlockIndexPOJO;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rf2.reticles.RefitCore;

/** The block and inventory share an index. Start in stock form after every load. */
@Mixin(value=ClientBlockIndex.class,remap=false)
abstract class WorkshopIndex {
    @Inject(method="getInstance",at=@At("RETURN"))
    private static void rf2$stock(BlockIndexPOJO entry,CallbackInfoReturnable<ClientBlockIndex> callback){
        var index=callback.getReturnValue();
        if(index==null || index.getModel()==null)return;
        var kit=index.getModel().getNode("rf2_refit");
        if(kit!=null)kit.visible=false;
    }
}

@Mixin(value=GunSmithTableRenderer.class,remap=false)
abstract class WorkshopRender {
    // Keep TaCZ's pose, lighting, shaders and single draw. No second bench, floating
    // decal, or overlap between the two screens. Restore shared state even on errors.
    @Redirect(method="lambda$render$0",at=@At(value="INVOKE",
            target="Lcom/tacz/guns/client/model/bedrock/BedrockModel;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/client/renderer/RenderType;II)V"))
    private static void rf2$draw(BedrockModel model,PoseStack pose,ItemDisplayContext context,RenderType type,
            int light,int overlay,GunSmithTableBlockEntity table,PoseStack source,int packed,int uv,ClientBlockIndex index){
        if(RefitCore.installed(table)){
            var kit=model.getNode("rf2_refit");
            var stock=model.getNode("rf2_terminal_illuminated");
            if(kit!=null && stock!=null){
                boolean oldKit=kit.visible,oldScreen=stock.visible;
                try{
                    kit.visible=true;
                    stock.visible=false;
                    model.render(pose,context,type,light,overlay);
                }finally{
                    kit.visible=oldKit;
                    stock.visible=oldScreen;
                }
                return;
            }
        }
        model.render(pose,context,type,light,overlay);
    }
}
