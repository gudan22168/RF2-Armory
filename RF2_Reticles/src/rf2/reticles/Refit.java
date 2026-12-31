package rf2.reticles;

import com.tacz.guns.block.entity.GunSmithTableBlockEntity;
import com.tacz.guns.crafting.GunSmithTableRecipe;
import com.tacz.guns.inventory.GunSmithTableMenu;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

/** One open table, one quote per player. Only the logical server can change inventory. */
@Mod.EventBusSubscriber(modid=FieldKit.MOD)
public final class Refit {
    static final ResourceLocation TABLE=new ResourceLocation("rf2","armory");
    static final ResourceLocation RECIPE=new ResourceLocation("rf2","ammo/short_fuse");
    static final ResourceLocation MODULE_RECIPE=new ResourceLocation("rf2","ammo/trajectory_module");
    static final int BATCH=16;
    public static boolean armory(ResourceLocation id){return TABLE.equals(id);}
    public static boolean privateRecipe(ResourceLocation id){
        return RECIPE.equals(id) || MODULE_RECIPE.equals(id);
    }
    // Preserve the order of the original four wire values. A quote always binds
    // the exact component and action, even when both fit the same physical launcher.
    enum Op {
        MAKE, FIT, REMOVE, CONVERT, MAKE_GUIDE, FIT_GUIDE, REMOVE_GUIDE;
        boolean guide(){return this==MAKE_GUIDE || this==FIT_GUIDE || this==REMOVE_GUIDE;}
        boolean make(){return this==MAKE || this==MAKE_GUIDE;}
        boolean fit(){return this==FIT || this==FIT_GUIDE;}
        boolean remove(){return this==REMOVE || this==REMOVE_GUIDE;}
        boolean weapon(){return fit() || remove();}
        Item output(){return this==CONVERT?FieldKit.SENSOR.get():guide()?FieldKit.GUIDE.get():FieldKit.FUSE.get();}
        boolean fitted(ItemStack target){return guide()?NanoGuide.fitted(target):NanoFuse.fitted(target);}
        Op forLauncher(ItemStack target){
            return guide()?(fitted(target)?REMOVE_GUIDE:FIT_GUIDE):(fitted(target)?REMOVE:FIT);
        }
        void apply(ItemStack target){
            if(!weapon())throw new IllegalStateException("Not a launcher operation");
            if(guide())NanoGuide.install(target,fit());else NanoFuse.install(target,fit());
        }
    }
    enum Status { READY, DONE, STALE, INVALID, MATERIALS, FULL, RECIPE }
    record Request(int menu,int serial,Op op,int slot,int count,long ticket){
        Request confirm(long key){return new Request(menu,serial,op,slot,count,key);}
        void write(FriendlyByteBuf b){
            b.writeInt(menu);b.writeInt(serial);b.m_130068_(op);b.writeInt(slot);b.writeInt(count);b.writeLong(ticket);
        }
        static Request read(FriendlyByteBuf b){
            return new Request(b.readInt(),b.readInt(),b.m_130066_(Op.class),b.readInt(),b.readInt(),b.readLong());
        }
    }
    record Cost(ResourceLocation item,int need,int have){}
    record Reply(int menu,int serial,Status status,long ticket,int ticks,int limit,boolean last,List<Cost> costs){
        void write(FriendlyByteBuf b){
            b.writeInt(menu);b.writeInt(serial);b.m_130068_(status);b.writeLong(ticket);
            b.writeInt(ticks);b.writeInt(limit);b.writeBoolean(last);b.writeByte(costs.size());
            for(var c:costs){b.m_130085_(c.item);b.writeInt(c.need);b.writeInt(c.have);}
        }
        static Reply read(FriendlyByteBuf b){
            int menu=b.readInt(),serial=b.readInt();var status=b.m_130066_(Status.class);
            long ticket=b.readLong();int ticks=b.readInt(),limit=b.readInt();boolean last=b.readBoolean();
            int n=b.readUnsignedByte();
            if(n>7)throw new IllegalArgumentException("Invalid RF2 bill");
            List<Cost> costs=new ArrayList<>(n);
            for(int i=0;i<n;i++)costs.add(new Cost(b.m_130281_(),b.readInt(),b.readInt()));
            return new Reply(menu,serial,status,ticket,ticks,limit,last,List.copyOf(costs));
        }
    }
    private record Quote(Request confirmation,int selected,boolean creative,ItemStack[] before,Reply offer){}
    private static final class Session {
        final GunSmithTableBlockEntity table;
        final GunSmithTableMenu menu;
        Quote quote;
        Session(GunSmithTableBlockEntity origin,GunSmithTableMenu container){table=origin;menu=container;}
        boolean valid(ServerPlayer p,int id){
            if(menu!=p.f_36096_ || id!=menu.f_38840_ || !p.m_6084_() || p.m_5833_()
                    || !menu.m_142621_().m_41619_() || !RefitCore.installed(table)
                    || p.m_9236_()!=table.m_58904_() || table.m_58901_())return false;
            var pos=table.m_58899_();
            return p.m_20275_(pos.m_123341_()+.5,pos.m_123342_()+.5,pos.m_123343_()+.5)<=64
                    && p.m_9236_().m_7726_().m_7131_(pos.m_123341_()>>4,pos.m_123343_()>>4)!=null && p.m_9236_().m_7702_(pos)==table;
        }
    }
    private static final Map<ServerPlayer,Session> sessions=new IdentityHashMap<>();
    private static long sequence;
    private Refit(){}
    public static void open(Player player,GunSmithTableBlockEntity table,AbstractContainerMenu container){
        if(player instanceof ServerPlayer p && container instanceof GunSmithTableMenu menu
                && TABLE.equals(menu.getBlockId()) && TABLE.equals(table.getId())){
            // Keep a locked viewer bound too. Another player may install the core
            // while this exact menu is still open. valid() is checked for every request.
            ((RefitCore.Access)menu).rf2$permit().bind(table);
            sessions.put(p,new Session(table,menu));
        }
    }
    @SubscribeEvent public static void close(PlayerContainerEvent.Close e){
        if(e.getEntity() instanceof ServerPlayer p){
            var active=sessions.get(p);
            if(active!=null && active.menu==e.getContainer())sessions.remove(p);
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){sessions.remove(e.getEntity());}
    @SubscribeEvent public static void stopped(ServerStoppedEvent e){sessions.clear();}
    static void register(){
        NanoGuide.register();
        DualPistols.NET.registerMessage(7,Request.class,Request::write,Request::read,(m,c)->{
            var ctx=c.get();
            ctx.enqueueWork(()->{
                var p=ctx.getSender();
                if(p!=null)DualPistols.NET.send(PacketDistributor.PLAYER.with(()->p),handle(p,m));
            });
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        DualPistols.NET.registerMessage(8,Reply.class,Reply::write,Reply::read,(m,c)->{
            var ctx=c.get();ctx.enqueueWork(()->RefitScreen.receive(m));ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    static boolean validSlot(int i){return i>=0 && i<36 || i==40;}
    private static ItemStack[] snapshot(Inventory inventory){
        var copy=new ItemStack[41];
        for(int i=0;i<copy.length;i++)copy[i]=validSlot(i)?inventory.m_8020_(i).m_41777_():ItemStack.f_41583_;
        return copy;
    }
    private static boolean matches(Inventory inventory,Quote q){
        if(q.selected!=inventory.f_35977_)return false;
        for(int i=0;i<q.before.length;i++)if(validSlot(i) && !ItemStack.m_41728_(q.before[i],inventory.m_8020_(i)))return false;
        return true;
    }
    private static int count(ItemStack[] items,Item type){
        int n=0;
        for(var item:items)if(item.m_150930_(type))n+=item.m_41613_();
        return n;
    }
    private static void take(ItemStack[] items,Item type,int left){
        for(var stack:items){
            if(!stack.m_150930_(type))continue;
            int n=Math.min(left,stack.m_41613_());stack.m_41774_(n);left-=n;
            if(left==0)return;
        }
        throw new IllegalStateException("RF2 quote changed during simulation");
    }
    private static boolean insert(ItemStack[] items,ItemStack result){
        int left=result.m_41613_();
        for(var stack:items)if(ItemStack.m_150942_(result,stack)){
            int n=Math.min(left,Math.max(0,stack.m_41741_()-stack.m_41613_()));
            stack.m_41769_(n);left-=n;
            if(left==0)return true;
        }
        // Never auto-equip to an empty offhand, put items in armour slots or drop overflow.
        for(int i=0;i<36;i++)if(items[i].m_41619_()){
            result.m_41764_(left);items[i]=result;return true;
        }
        return false;
    }
    /** A batch fits in one stack. If the largest affordable batch cannot free a main
     * slot, no smaller batch can either. Offhand stacks may merge but never auto-fill. */
    private static int capacity(ItemStack[] items,Map<Item,Integer> price,int limit,boolean creative){
        if(limit==0)return 0;
        var output=new ItemStack(FieldKit.SENSOR.get());
        int space=0;
        for(int i=0;i<items.length;i++){
            var stack=items[i];
            if(i<36 && stack.m_41619_())return limit;
            if(ItemStack.m_150942_(output,stack))space+=Math.max(0,stack.m_41741_()-stack.m_41613_());
            if(space>=limit)return limit;
        }
        if(!creative){
            // Consumption walks main slots first. The first matching stack for
            // any ingredient is the easiest slot that ingredient could free.
            var seen=new java.util.HashSet<Item>();
            for(int i=0;i<36;i++){
                var type=items[i].m_41720_();
                if(price.containsKey(type) && seen.add(type) && items[i].m_41613_()<=price.get(type)*limit)return limit;
            }
        }
        return space;
    }
    /** The IDs remain stable for data packs and the tuning file. Native TaCZ
     * selection is intentionally forbidden for these two component bills. */
    static boolean recipe(net.minecraft.world.level.Level level,Op op,Map<Item,Integer> price){
        var recipe=op.guide()?MODULE_RECIPE:RECIPE;
        var manager=level.m_7465_();
        if(!(manager.m_44043_(recipe).orElse(null) instanceof GunSmithTableRecipe r)
                || r.getInputs().isEmpty() || r.getInputs().size()>6)return false;
        var output=r.m_8043_(level.m_9598_());
        if(!ItemStack.m_41728_(output,new ItemStack(op.output())))return false;
        for(var part:r.getInputs()){
            var variants=part.getIngredient().m_43908_();
            if(variants.length!=1 || variants[0].m_41619_() || variants[0].m_41782_()
                    || part.getCount()<1 || part.getCount()>64
                    || !part.getIngredient().test(new ItemStack(variants[0].m_41720_())))return false;
            price.merge(variants[0].m_41720_(),part.getCount(),Integer::sum);
        }
        return true;
    }
    private static Reply reject(Request r,Status status){
        return new Reply(r.menu,r.serial,status,0,NanoFuse.stock(),0,false,List.of());
    }
    static Reply handle(ServerPlayer p,Request r){
        Session s=sessions.get(p);
        if(s==null || !s.valid(p,r.menu))return reject(r,Status.INVALID);
        boolean commit=r.ticket!=0;
        Quote q=s.quote;
        var inventory=p.m_150109_();
        if(commit && (q==null || !q.confirmation.equals(r)))return reject(r,Status.STALE);
        s.quote=null;
        boolean creative=p.m_7500_();
        if(commit && (q.creative!=creative || !matches(inventory,q)))return reject(r,Status.STALE);
        boolean convert=r.op==Op.CONVERT,gun=r.op.weapon();
        if(r.count<1 || r.count>(convert?BATCH:1) || (gun?!validSlot(r.slot):r.slot!=-1))
            return reject(r,Status.INVALID);
        var items=snapshot(inventory);
        if(gun && (!NanoFuse.launcher(items[r.slot]) || items[r.slot].m_41613_()!=1
                || r.op.fitted(items[r.slot])!=r.op.remove()))return reject(r,Status.STALE);
        Map<Item,Integer> price=new LinkedHashMap<>();
        if(convert){
            price.put(FieldKit.CHARGE.get(),1);
            var extra=ArmoryRules.conversion();
            for(var key:extra.keySet())price.put(ForgeRegistries.ITEMS.getValue(new ResourceLocation(key)),extra.get(key).getAsInt());
        }else if(r.op.make()){
            if(!recipe(p.m_9236_(),r.op,price))return reject(r,Status.RECIPE);
        }else if(r.op.fit())price.put(r.op.output(),1);
        int limit=convert?BATCH:1;
        var costs=new ArrayList<Cost>();
        for(var part:price.entrySet()){
            int have=count(items,part.getKey());
            if(!creative)limit=Math.min(limit,have/part.getValue());
            costs.add(new Cost(ForgeRegistries.ITEMS.getKey(part.getKey()),part.getValue()*r.count,have));
        }
        int ticks=NanoFuse.stock();
        if(commit && (!q.offer.costs.equals(costs) || gun && q.offer.ticks!=ticks))return reject(r,Status.STALE);
        int affordable=limit;
        if(convert)limit=capacity(items,price,limit,creative);
        Status status=Status.READY;
        if(affordable<r.count)status=Status.MATERIALS;
        else if(limit<r.count)status=Status.FULL;
        else{
            if(!creative)for(var part:price.entrySet())take(items,part.getKey(),part.getValue()*r.count);
            if(gun)r.op.apply(items[r.slot]);
            if(!r.op.fit() && !insert(items,new ItemStack(r.op.output(),r.count)))
                status=Status.FULL;
        }
        boolean last=convert && !creative && status==Status.READY && count(items,FieldKit.CHARGE.get())==0;
        if(commit){
            if(status!=Status.READY)return reject(r,Status.STALE);
            // Synchronous main-thread copy-on-success. Do not replace unrelated stacks.
            for(int i=0;i<items.length;i++)if(validSlot(i) && !ItemStack.m_41728_(items[i],q.before[i]))
                inventory.m_6836_(i,items[i].m_41619_()?ItemStack.f_41583_:items[i]);
            inventory.m_6596_();
            // The smith menu has no player slots. A normal inventory delta sent
            // while it is open only updates hotbar slots on the client. Mirror
            // TaCZ doCraft and flush the full inventory before the reply.
            p.f_36095_.m_182423_();
            status=Status.DONE;
        }
        long key=status==Status.READY?++sequence:0;
        var reply=new Reply(r.menu,r.serial,status,key,ticks,limit,last,List.copyOf(costs));
        if(key!=0)s.quote=new Quote(r.confirm(key),inventory.f_35977_,creative,snapshot(inventory),reply);
        return reply;
    }
}
