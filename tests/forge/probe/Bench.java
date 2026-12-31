package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import com.tacz.guns.block.GunSmithTableBlockB;
import com.tacz.guns.api.item.builder.BlockItemBuilder;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.ForgeRegistries;
import com.tacz.guns.inventory.GunSmithTableMenu;
import com.tacz.guns.block.entity.GunSmithTableBlockEntity;
import com.tacz.guns.api.item.gun.FireMode;
import rf2.reticles.*;

final class Bench {
    static final BlockPos ORIGIN=new BlockPos(0,0,3);
    static int counter;
    static Item type(String key){return ForgeRegistries.ITEMS.getValue(new ResourceLocation(key));}
    static ItemStack get(int slot){return p.m_150109_().m_8020_(slot);}
    static void put(int slot,String key,int n){p.m_150109_().m_6836_(slot,n==0?ItemStack.f_41583_:new ItemStack(type(key),n));}
    static void clear(){p.m_150109_().m_6211_();p.m_150109_().f_35977_=0;}
    static void full(){for(int i=0;i<36;i++)if(get(i).m_41619_())put(i,"stone",64);}
    static int number(Item item){
        int n=0;
        for(int i=0;i<=40;i++)if(get(i).m_150930_(item))n+=get(i).m_41613_();
        return n;
    }
    static int parts(){return number(FieldKit.FUSE.get());}
    static Object request(String name,int slot,int qty)throws Exception{
        Class<?> cls=rf("Refit$Request"),op=rf("Refit$Op");
        var c=cls.getDeclaredConstructors()[0];c.setAccessible(true);
        var action=Arrays.stream(op.getEnumConstants()).filter(o->name.equals(o.toString())).findFirst().orElseThrow();
        return c.newInstance(p.f_36096_.f_38840_,++counter,action,slot,qty,0L);
    }
    static Object handle(Object request,String expected)throws Exception{
        var r=call(Refit.class,"handle",p,request);
        if(!expected.equals(""+call(r,"status")))throw new AssertionError(request+" expected "+expected+", got "+r);
        return r;
    }
    static Object offer(String name,int slot,int qty)throws Exception{
        var req=request(name,slot,qty);
        return call(req,"confirm",call(handle(req,"READY"),"ticket"));
    }
    static Object buy(String name,int slot,int qty)throws Exception{
        var quote=offer(name,slot,qty);
        var out=handle(quote,"DONE");handle(quote,"STALE");return out;
    }
    static GunSmithTableBlockEntity raw(ServerLevel l,BlockPos at,Direction facing){
        var block=(GunSmithTableBlockB)ForgeRegistries.BLOCKS.getValue(new ResourceLocation("tacz:workbench_b"));
        var state=block.m_49966_().m_61124_(GunSmithTableBlockB.FACING,facing);
        l.m_46597_(at,state);
        var stack=BlockItemBuilder.create(block).setId(new ResourceLocation("rf2:armory")).build();
        block.m_6402_(l,at,state,p,stack);
        l.m_7260_(at,state,state,2);
        if(!(l.m_7702_(at) instanceof GunSmithTableBlockEntity be))throw new AssertionError("Table state "+l.m_8055_(at));
        ok(be.getId().equals(new ResourceLocation("rf2:armory")) && !RefitCore.installed(be),"fresh RF2 table");
        return be;
    }
    static PlayerInteractEvent.RightClickBlock click(ServerPlayer actor,BlockPos pos){
        var event=new PlayerInteractEvent.RightClickBlock(actor,InteractionHand.MAIN_HAND,pos,
                new BlockHitResult(Vec3.m_82512_(pos),Direction.UP,pos,false));
        MinecraftForge.EVENT_BUS.post(event);return event;
    }
    static void place(ServerLevel l,BlockPos at){
        var be=raw(l,at,Direction.EAST);
        var before=p.m_21205_();
        p.m_150109_().m_6836_(p.m_150109_().f_35977_,new ItemStack(FieldKit.CORE.get()));
        try{
            var event=click(p,at);
            ok(event.isCanceled() && RefitCore.installed(be),"upgraded with a real refit core");
        }finally{p.m_150109_().m_6836_(p.m_150109_().f_35977_,before);}
    }
    static void open(ServerLevel l,BlockPos at,ServerPlayer player){
        var be=(GunSmithTableBlockEntity)l.m_7702_(at);
        NetworkHooks.openScreen(player,be,b->b.m_130085_(be.getId()));
        ok(player.f_36096_ instanceof GunSmithTableMenu,"RF2 table opened "+player.f_36096_.f_38840_);
    }
    static void supply(int n){
        put(2,"copper_ingot",n);put(3,"quartz",n);put(4,"redstone",n);
    }
    static void pack(int n){
        clear();put(0,"rf2_reticles:satchel",n);put(1,"stone_pressure_plate",n);put(2,"redstone",n);
    }
    static void run(ServerLevel l,ServerPlayer player)throws Exception{
        if(tick==24){setup(l,player);place(l,ORIGIN);}
        if(tick!=35)return;
        clear();
        var b=FuseTrial.gun(false,FireMode.SEMI).m_41777_();
        var a=FuseTrial.gun(false,FireMode.AUTO);
        a.m_41714_(Component.m_237113_("Alpha"));
        p.m_150109_().m_6836_(1,b);
        var original=a.m_41777_();var other=b.m_41777_();
        supply(1);
        open(l,ORIGIN,p);
        var menu=(GunSmithTableMenu)p.f_36096_;
        log("RECIPES "+l.m_7465_().m_44073_().filter(id->id.toString().contains("short_fuse")).toList());
        buy("MAKE",-1,1);
        ok(parts()==1 && number(type("quartz"))==0 && number(type("copper_ingot"))==0 && number(type("redstone"))==0,"one fuse and an exact bill");
        var preview=offer("FIT",0,1);
        get(0).m_41714_(Component.m_237113_("Renamed"));handle(preview,"STALE");
        ok(parts()==1 && !NanoFuse.fitted(get(0)),"rename invalidates preview");
        p.m_150109_().m_6836_(0,original.m_41777_());
        buy("FIT",0,1);
        ok(parts()==0 && NanoFuse.fitted(get(0)) && ItemStack.m_41728_(other,get(1)),"Alpha only");
        handle(request("FIT",0,1),"STALE");handle(request("FIT",1,1),"MATERIALS");
        full();handle(request("REMOVE",0,1),"FULL");
        ok(NanoFuse.fitted(get(0)) && parts()==0,"no drop on full");
        put(12,"stone",0);buy("REMOVE",0,1);
        ok(parts()==1 && ItemStack.m_41728_(original,get(0)),"restore NBT name, ammo, mode and count");
        buy("FIT",1,1);
        ok(parts()==0 && NanoFuse.fitted(get(1)) && !NanoFuse.fitted(get(0)),"one fuse transferred to Bravo");
        buy("REMOVE",1,1);
        ok(parts()==1 && ItemStack.m_41728_(other,get(1)),"Bravo restored");
        handle(request("MAKE",-1,2),"INVALID");handle(request("FIT",39,1),"INVALID");
        handle(request("CONVERT",-1,0),"INVALID");handle(request("CONVERT",-1,17),"INVALID");
        for(int q:new int[]{1,2,16}){
            int before=q==16?16:4;pack(before);
            var result=buy("CONVERT",-1,q);
            ok(number(FieldKit.SENSOR.get())==q && number(FieldKit.CHARGE.get())==before-q
                    && number(type("redstone"))==before-q && number(type("stone_pressure_plate"))==before-q
                    && Boolean.valueOf(q==before).equals(call(result,"last")),"converted "+q+" of "+before);
        }
        pack(4);full();handle(request("CONVERT",-1,2),"FULL");
        ok(number(FieldKit.CHARGE.get())==4 && number(FieldKit.SENSOR.get())==0,"no room rollback");
        put(3,"rf2_reticles:satchel_contact",14);buy("CONVERT",-1,2);
        ok(number(FieldKit.SENSOR.get())==16 && number(FieldKit.CHARGE.get())==2,"merge exactly into a full inventory");
        buy("CONVERT",-1,2);
        ok(number(FieldKit.SENSOR.get())==18 && number(FieldKit.CHARGE.get())==0,"consume first to free a slot");
        pack(4);var q=offer("CONVERT",-1,4);put(2,"redstone",3);handle(q,"STALE");
        handle(request("CONVERT",-1,4),"MATERIALS");
        ok(number(FieldKit.CHARGE.get())==4 && number(type("redstone"))==3,"missing one refuses whole batch");
        clear();supply(1);menu.doCraft(new ResourceLocation("rf2:ammo/short_fuse"),p);
        int spawned=l.m_45976_(net.minecraft.world.entity.item.ItemEntity.class,p.m_20191_().m_82400_(2)).stream()
                .map(e->e.m_32055_()).filter(st->st.m_150930_(FieldKit.FUSE.get())).mapToInt(ItemStack::m_41613_).sum();
        ok(parts()+spawned==0 && number(type("redstone"))==1,"no native TaCZ fuse route");
        // The maximum includes space reclaimed by consumption, but never an empty offhand.
        pack(16);put(0,"rf2_reticles:satchel",16);put(1,"stone_pressure_plate",9);put(2,"redstone",8);
        put(3,"rf2_reticles:satchel_contact",13);full();
        var roomy=handle(request("CONVERT",-1,5),"FULL");
        ok((int)call(roomy,"limit")==8,"largest affordable batch frees a main slot even when a smaller one cannot fit");
        put(2,"redstone",12);put(1,"stone_pressure_plate",12);
        // Limiting timed stack in offhand, no empty main slot on consumption.
        put(0,"stone",64);put(40,"rf2_reticles:satchel",7);
        var limited=handle(request("CONVERT",-1,7),"FULL");
        ok((int)call(limited,"limit")==3,"space capped by partial stack when only offhand empties");
        put(3,"rf2_reticles:satchel_contact",16);
        ok((int)call(handle(request("CONVERT",-1,1),"FULL"),"limit")==0,"max disabled with zero room");
        pack(4);var paid=offer("CONVERT",-1,2);
        p.m_143403_(net.minecraft.world.level.GameType.CREATIVE);
        handle(paid,"STALE");
        var free=offer("CONVERT",-1,2);
        p.m_143403_(net.minecraft.world.level.GameType.SURVIVAL);
        handle(free,"STALE");
        ok(number(FieldKit.CHARGE.get())==4 && number(FieldKit.SENSOR.get())==0,"creative and survival quotes never cross");
        p.m_143403_(net.minecraft.world.level.GameType.CREATIVE);
        clear();handle(request("FIT",0,1),"STALE");handle(request("CONVERT",-1,17),"INVALID");
        handle(request("CONVERT",-1,0),"INVALID");
        var base=FuseTrial.gun(false,FireMode.AUTO).m_41777_();
        buy("FIT",0,1);ok(NanoFuse.fitted(get(0)) && parts()==0,"creative does not require a loose fuse");
        full();handle(request("REMOVE",0,1),"FULL");handle(request("MAKE",-1,1),"FULL");
        put(7,"stone",0);buy("REMOVE",0,1);
        ok(ItemStack.m_41728_(base,get(0)) && parts()==1,"creative removal restores launcher and returns real fuse");
        pack(4);full();handle(request("CONVERT",-1,4),"FULL");
        put(6,"stone",0);var infinite=buy("CONVERT",-1,16);
        ok(number(FieldKit.SENSOR.get())==16 && number(FieldKit.CHARGE.get())==4
                && number(type("redstone"))==4 && number(type("stone_pressure_plate"))==4 && !(boolean)call(infinite,"last"),
                "creative unlimited ingredients, output stored, no false handover");
        p.m_143403_(net.minecraft.world.level.GameType.SURVIVAL);
        pack(4);var old=offer("CONVERT",-1,4);var current=offer("CONVERT",-1,1);handle(old,"STALE");
        handle(current,"DONE");
        ok(number(FieldKit.SENSOR.get())==1,"old request cannot take over");
        var gone=offer("CONVERT",-1,1);
        l.m_7471_(ORIGIN,false);
        handle(gone,"INVALID");
        ok(number(FieldKit.CHARGE.get())==3,"removed table rejected");
        done=true;log("PASS");
    }
}
