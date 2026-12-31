package rf2.reticles.mixin;

import java.util.List;
import java.util.Set;
import net.minecraftforge.fml.loading.LoadingModList;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Keep the optional 1.2.26 integration out of both JARs on disk.
 * Only the client unload button callback changed its compiler-generated name in TaCZ.
 * Give that callback a forwarding name before the original CS mixin resolves its injectors. */
public final class IntegrationPlugin implements IMixinConfigPlugin {
    private static final String OLD="lambda$addAttachmentTypeButtons$14";
    private static final String NEW="lambda$addAttachmentTypeButtons$17";
    private static final String SLOT="(Lcom/tacz/guns/client/gui/components/refit/GunAttachmentSlot;"
            +"Lnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/client/player/LocalPlayer;"
            +"Lnet/minecraft/client/gui/components/Button;)V";
    @Override public void onLoad(String mixinPackage){}
    @Override public String getRefMapperConfig(){return null;}
    @Override public boolean shouldApplyMixin(String target,String mixin){
        if(mixin.endsWith(".CsCombat") || mixin.endsWith(".CsCatalog")
                || mixin.endsWith(".CsTeam") || mixin.endsWith(".CsInfection")){
            String id=target.startsWith("com.taczarmory.")?"tacz_armory":"taczcsbot";
            return LoadingModList.get().getModFileById(id)!=null;
        }
        if(mixin.endsWith(".Perforation") || mixin.endsWith(".BlastSurface"))
            return LoadingModList.get().getModFileById("visceral_block_holes")!=null;
        if(!mixin.endsWith(".RefitBridge"))return true;
        var mods=LoadingModList.get().getMods();
        return mods.stream().anyMatch(m->"taczcsbot".equals(m.getModId()) && "1.2.26".equals(m.getVersion().toString()))
            && mods.stream().anyMatch(m->"tacz".equals(m.getModId()) && "1.2.0-hotfix".equals(m.getVersion().toString()));
    }
    @Override public void acceptTargets(Set<String> own,Set<String> others){}
    @Override public List<String> getMixins(){return null;}
    @Override public void preApply(String target,ClassNode node,String mixin,IMixinInfo info){
        if(mixin.endsWith(".CsCatalog")){
            for(var method:node.methods)for(var insn:method.instructions){
                if(insn instanceof MethodInsnNode call && call.getOpcode()==Opcodes.INVOKESTATIC
                        && call.owner.equals("com/tacz/guns/api/TimelessAPI") && call.name.equals("getAllCommonGunIndex")
                        && call.desc.equals("()Ljava/util/Set;")){
                    call.owner="rf2/reticles/BotCatalog";
                    call.name="choices";
                }
            }
            return;
        }
        if(!mixin.endsWith(".RefitBridge") || node.methods.stream().anyMatch(m->OLD.equals(m.name))
            || node.methods.stream().noneMatch(m->NEW.equals(m.name) && SLOT.equals(m.desc)
                && (m.access&Opcodes.ACC_STATIC)!=0))return;
        boolean routed=false;
        for(var method:node.methods)for(var instruction:method.instructions){
            if(!(instruction instanceof InvokeDynamicInsnNode call))continue;
            for(int i=0;i<call.bsmArgs.length;i++){
                if(call.bsmArgs[i] instanceof Handle h && h.getTag()==Opcodes.H_INVOKESTATIC
                    && node.name.equals(h.getOwner()) && NEW.equals(h.getName()) && SLOT.equals(h.getDesc())){
                    call.bsmArgs[i]=new Handle(h.getTag(),node.name,OLD,SLOT,false);
                    routed=true;
                }
            }
        }
        if(!routed)return;
        MethodNode alias=new MethodNode(Opcodes.ACC_PRIVATE|Opcodes.ACC_STATIC|Opcodes.ACC_SYNTHETIC,OLD,SLOT,null,null);
        alias.visitCode();
        for(int i=0;i<4;i++)alias.visitVarInsn(Opcodes.ALOAD,i);
        alias.visitMethodInsn(Opcodes.INVOKESTATIC,node.name,NEW,SLOT,false);
        alias.visitInsn(Opcodes.RETURN);
        alias.visitMaxs(4,4);
        alias.visitEnd();
        node.methods.add(alias);
    }
    @Override public void postApply(String target,ClassNode node,String mixin,IMixinInfo info){}
}
