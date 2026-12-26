package rf2.reticles;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ReloadState;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.resource.modifier.AttachmentPropertyManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** The bot owns a single native TaCZ gun. Use exactly the two stored magazine keys used
 * by the corresponding player script. Do not swap the ItemStack, reset cooldowns or refill on switches. */
final class BotLoadout {
    private record Pair(String main,String alt,String primaryRounds,String secondaryRounds){}
    private static final Pair NICW=new Pair("nicw","nicw_gl","RF2Rifle","RF2Grenades");
    private static final Pair SHOTGUN=new Pair("shotgun","shotgun_fire","RF2Buck","RF2FireShells");
    private BotLoadout(){}
    static boolean busy(LivingEntity actor){
        var op=IGunOperator.fromLivingEntity(actor);
        var reload=op.getSynReloadState();
        return op.getSynIsBolting() || op.getSynDrawCoolDown()>0 ||
                reload!=null && (reload.getCountDown()>0 || reload.getStateType()!=ReloadState.StateType.NOT_RELOADING);
    }
    static int capacity(String id){
        return TimelessAPI.getCommonGunIndex(new ResourceLocation("rf2",id))
                .map(i->i.getGunData().getAmmoAmount()).orElse(0);
    }
    static double radius(String id){
        return TimelessAPI.getCommonGunIndex(new ResourceLocation("rf2",id))
                .map(i->i.getGunData().getBulletData().getExplosionData())
                .map(x->(double)x.getRadius()).orElse(0d);
    }
    static boolean select(LivingEntity actor,ItemStack stack,IGun gun,String id,double distance,
                          boolean cluster,boolean splashSafe,boolean covered,boolean kit){
        if(busy(actor))return false;
        if(id.equals(NICW.main) || id.equals(NICW.alt)){
            boolean grenade=distance>=10 && distance<=36 && splashSafe && (cluster || covered);
            return magazine(actor,stack,gun,id,NICW,grenade,kit);
        }
        if(id.equals(SHOTGUN.main) || id.equals(SHOTGUN.alt)){
            return magazine(actor,stack,gun,id,SHOTGUN,distance>=5 && distance<=16 && splashSafe && cluster,kit);
        }
        FireMode desired=switch(id){
            case "silenced_smg" -> distance<17?FireMode.AUTO:FireMode.SEMI;
            case "assault_rifle" -> distance<16?FireMode.AUTO:FireMode.BURST;
            case "precision_rifle" -> distance<11?FireMode.AUTO:FireMode.SEMI;
            // AUTO is a fuse selector on these two weapons. The trigger gate is separate.
            case "mkap97" -> cluster && !covered && distance<20?FireMode.SEMI:FireMode.AUTO;
            case "nano_gl" -> covered && distance>=11?FireMode.AUTO:FireMode.SEMI;
            default -> null;
        };
        if(desired==null || gun.getFireMode(stack)==desired)return false;
        gun.setFireMode(stack,desired);
        AttachmentPropertyManager.postChangeEvent(actor,stack);
        return true;
    }
    private static boolean magazine(LivingEntity actor,ItemStack stack,IGun gun,String id,Pair pair,
                                    boolean requested,boolean kit){
        var tag=stack.m_41784_();
        boolean alt=pair.alt.equals(id);
        int current=gun.getCurrentAmmoCount(stack);
        if(!alt && kit && !tag.m_128441_(pair.secondaryRounds) && gun.useDummyAmmo(stack)){
            // One initial secondary load for a native bot kit, paid from its reserve.
            // Never fabricate ammunition for picked-up, player or battle-royale inventory guns.
            int count=Math.min(capacity(pair.alt),Math.max(0,gun.getDummyAmmoAmount(stack)));
            if(count>0)gun.setDummyAmmoAmount(stack,gun.getDummyAmmoAmount(stack)-count);
            tag.m_128405_(pair.secondaryRounds,count);
        }
        if(requested && (alt?current:tag.m_128451_(pair.secondaryRounds))<=0)requested=false;
        FireMode mode=requested?FireMode.SEMI:FireMode.AUTO;
        if(requested==alt){
            if(gun.getFireMode(stack)==mode)return false;
            gun.setFireMode(stack,mode);
        }else{
            String next=requested?pair.alt:pair.main;
            int cap=capacity(next);
            if(cap<=0)return false;
            String saved=alt?pair.secondaryRounds:pair.primaryRounds;
            String load=requested?pair.secondaryRounds:pair.primaryRounds;
            tag.m_128405_(saved,Math.max(0,current));
            gun.setGunId(stack,new ResourceLocation("rf2",next));
            gun.setFireMode(stack,mode);
            gun.setCurrentAmmoCount(stack,Math.max(0,Math.min(cap,tag.m_128451_(load))));
            tag.m_128405_(load,0);
            // The TaCZ script guard compares the held ID with the operator's drawn ID. This
            // is an in-place magazine change: update that binding without drawing another
            // item or resetting any cooldown or spent ammo.
            var holder=IGunOperator.fromLivingEntity(actor).getDataHolder();
            holder.setCurrentGunItem(actor::m_21205_);
        }
        AttachmentPropertyManager.postChangeEvent(actor,stack);
        return true;
    }
}
