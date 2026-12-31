package rf2.reticles;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.extensions.IForgeEntity;

/** A fuse flag on the physical launcher, independent of its sight or finish.
 * Read the stack passed to the actual TaCZ projectile constructor, including
 * for bots and delayed spawns. An absent part leaves old launchers untouched. */
public final class NanoFuse {
    private static final String PART="rf2:short_fuse";
    private static final String TIMER="rf2:bank_ticks";
    private NanoFuse(){}
    public static boolean launcher(ItemStack stack){
        return !stack.m_41619_() && stack.m_41720_() instanceof IGun gun && APFuse.NANO.equals(gun.getGunId(stack));
    }
    public static boolean fitted(ItemStack stack){
        var tag=stack.m_41783_();
        return tag!=null && tag.m_128471_(PART) && launcher(stack);
    }
    static void install(ItemStack stack,boolean enabled){
        if(!launcher(stack))throw new IllegalArgumentException("Expected Nano GL");
        if(enabled)stack.m_41784_().m_128379_(PART,true);
        else stack.m_41749_(PART);
    }
    static int stock(){return ArmoryRules.ticks("nano_gl","bounce_ticks");}
    static int shortened(int normal){return Math.max(1,Math.round(normal*10f/19f));}
    public static void launch(EntityKineticBullet shot,ItemStack gun){
        if(!(shot.m_9236_() instanceof ServerLevel) || !APFuse.NANO.equals(shot.getGunId())
                || !launcher(gun) || ((IGun)gun.m_41720_()).getFireMode(gun)!=FireMode.AUTO)return;
        int normal=stock();
        ((IForgeEntity)shot).getPersistentData().m_128405_(TIMER,fitted(gun)?shortened(normal):normal);
    }
    static int ticks(EntityKineticBullet shot){
        return ((IForgeEntity)shot).getPersistentData().m_128451_(TIMER);
    }
}
