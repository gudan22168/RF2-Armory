package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import com.mojang.blaze3d.platform.InputConstants;
import com.tacz.guns.api.item.gun.FireMode;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.ForgeConfigSpec;
import org.lwjgl.glfw.GLFW;
import rf2.reticles.*;
import rf2.reticles.FieldKit.Kind;

final class LoadoutTrial {
    static volatile int stage,frame;
    static int wait,state;
    static boolean erased,cleared,direct,closedByMouse;
    static void server(ServerLevel l,ServerPlayer actor)throws Exception{
        if(tick==24){
            Ward.setupScene(l,actor);Bench.clear();
            equip(p,"pistol",FireMode.SEMI);
            for(Kind k:Kind.values())p.m_150109_().m_6836_(1+k.ordinal(),new ItemStack(k.item(),k.ordinal()+1));
            p.m_150109_().m_6836_(40,new ItemStack(FieldKit.CHARGE.get(),2));
            p.f_36095_.m_38946_();
        }
        if(tick<30)return;
        if(stage==6 && !erased){
            erased=true;Bench.put(4,"stone",0);Bench.put(40,"stone",0);
            p.f_36095_.m_38946_();log("inventory removed timed row");
        }
        if(stage==9 && !cleared){
            cleared=true;ok(Bench.number(FieldKit.SENSOR.get())==7 && Bench.number(FieldKit.FRAG_ITEM.get())==1,
                    "zero timed slot never spends another kind");
        }
        if(stage==13 && !direct){
            direct=true;
            ok(Bench.number(FieldKit.SENSOR.get())==6 && Bench.number(FieldKit.FRAG_ITEM.get())==1,
                    "mounted tap throws exactly one contact");
            p.m_150109_().m_6836_(0,new ItemStack(FieldKit.SENSOR.get(),2));p.f_36095_.m_38946_();
        }
        if(stage==15){ok(Bench.number(FieldKit.SENSOR.get())==8,"no throw from hold with a hand item");done=true;log("PASS");}
        if(tick>580)throw new AssertionError("loadout timeout "+stage);
        frame=tick;
    }
    static String choice()throws Exception{return ""+((ForgeConfigSpec.ConfigValue<?>)field(FieldKit.class,"EQUIPPED")).get();}
    static KeyMapping key()throws Exception{return (KeyMapping)field(FieldClient.class,"CAST");}
    static void press()throws Exception{
        var key=key();
        KeyMapping.m_90835_(((net.minecraftforge.client.extensions.IForgeKeyMapping)key).getKey());
        key.m_7249_(true);
    }
    static List<String> rows(Screen s)throws Exception{return ((List<?>)field(s,"rows")).stream().map(Object::toString).toList();}
    static void click(Screen s,String row)throws Exception{
        int k=rows(s).indexOf(row);
        if(k<0)throw new AssertionError("missing "+row);
        int step=(int)call(s,"step");
        int x=(int)call(s,"left")+49,y=(int)call(s,"top")+(int)field(s,"HEADER")+k*step+step/2;
        s.m_6375_(x,y,0);
    }
    static void key(Screen s,int k){s.m_7933_(k,0,0);s.m_7920_(k,0,0);}
    // Match what happens in a fresh AP profile, then test the two user-level rebinds separately.
    // All mappings here belong only to the disposable fixture. Nothing is changed by RF2.
    static KeyMapping shop;
    static void checkDefaultB(Minecraft mc)throws Exception{
        for(KeyMapping k:mc.f_91066_.f_92059_){
            if(k.m_90832_(GLFW.GLFW_KEY_B,0)){
                log("B shared by "+k.m_90860_()+" "+k.m_90865_());
                if(k.m_90860_().equals("key.tacz_armory.zombie_shop"))shop=k;
            }
        }
        ok(shop!=null && key().m_90832_(GLFW.GLFW_KEY_B,0),"AP and RF2 share B by default");
        press();stage=20;wait=0;
    }
    static void changeShopKey(Minecraft mc,Screen s)throws Exception{
        if(s==null && wait<28)return;
        ok(s!=null && s.getClass().getName().equals("com.taczarmory.client.LoadoutPresetsScreen"),
            "fresh AP B opened shop, RF2 selection unchanged");
        ok(choice().equals("satchel"),"AP alone did not select RF2");
        key().m_7249_(false);shop.m_7249_(false);
        s.m_7379_();
        ok(mc.f_91080_==null,"AP shop closed");
        int replacement=-1;
        for(int n:new int[]{GLFW.GLFW_KEY_RIGHT_BRACKET,GLFW.GLFW_KEY_BACKSLASH,GLFW.GLFW_KEY_SEMICOLON,GLFW.GLFW_KEY_APOSTROPHE}){
            boolean used=false;
            for(KeyMapping k:mc.f_91066_.f_92059_)if(k.m_90832_(n,0)){used=true;break;}
            if(!used){replacement=n;break;}
        }
        ok(replacement!=-1,"found free key for AP");
        shop.m_90848_(InputConstants.Type.KEYSYM.m_84895_(replacement));KeyMapping.m_90854_();
        log("AP moved to "+shop.m_90865_());
        ok(key().m_90832_(GLFW.GLFW_KEY_B,0) && !shop.m_90832_(GLFW.GLFW_KEY_B,0),"AP moved, RF2 keeps B");
        stage=wait=0;
    }
    static void advance(){stage++;wait=0;}
    static void client(Minecraft mc)throws Exception{
        if(done || frame<62 || mc.f_91074_==null)return;
        Screen s=mc.f_91080_;
        if(++wait<6)return;
        switch(stage){
            case 20 -> changeShopKey(mc,s);
            case 0 -> {
                if(s!=null)return;
                ok(choice().equals("satchel"),"saved timed option");
                if(flags.contains("ap") && shop==null){checkDefaultB(mc);return;}
                press();advance();
            }
            case 1 -> {
                if(s==null && wait<16)return;
                ok(s!=null && s.getClass()==rf("LoadoutScreen"),"hold B opens list");
                key().m_7249_(false);s.m_7920_(GLFW.GLFW_KEY_B,0,0);
                if(!closedByMouse){
                    int x=(int)call(s,"left")+(int)call(s,"width")-15;
                    int y=(int)call(s,"top")+13;
                    s.m_6375_(x,y,0);
                    ok(mc.f_91080_==null && choice().equals("satchel"),"close icon cancels without switching");
                    closedByMouse=true;stage=wait=0;return;
                }
                advance();
            }
            case 2 -> {
                if(!Languages.ready(mc,"list"))return;
                ok(s!=null && rows(s).size()==9 && choice().equals("satchel"),"key release stays open");
                ok((int)call(s,"count",Kind.PACK)==6,"offhand included");Ward.save(mc,"loadout");
                int before=(int)call(s,"top");
                click(s,"PACKS");
                ok(before==(int)call(s,"top"),"category stays anchored "+stage);
                advance();
            }
            case 3 -> {
                ok(!rows(s).contains("TIMER") && rows(s).contains("DUEL"),"pack independently folded");
                Ward.save(mc,"folded");
                key(s,GLFW.GLFW_KEY_DOWN);key(s,GLFW.GLFW_KEY_ENTER);advance();
            }
            case 4 -> {
                ok(rows(s).size()==5 && !rows(s).contains("DUEL"),"keyboard folds spiders");
                int before=(int)call(s,"top");
                click(s,"PACKS");
                ok(before==(int)call(s,"top"),"category stays anchored "+stage);
                advance();
            }
            case 5 -> {
                ok(rows(s).contains("CONTACT") && !rows(s).contains("DUEL"),"only pack reopened");
                s.m_6050_(0,0,-1);ok("TIMER".equals(String.valueOf(field(s,"focus"))),"wheel only changes focus");advance();
            }
            case 6 -> {
                if(rows(s).contains("TIMER"))return;
                key(s,GLFW.GLFW_KEY_ENTER);
                ok(mc.f_91080_==s && choice().equals("satchel"),"inventory reorder cannot confirm a different row");
                Ward.save(mc,"depleted");key(s,GLFW.GLFW_KEY_ESCAPE);advance();
            }
            case 7 -> {
                ok(s==null && choice().equals("satchel"),"Esc with no substitution");
                Ward.save(mc,"empty");press();key().m_7249_(false);advance();
            }
            case 8 -> {if(wait<15)return;ok(s==null,"empty tap did not open a selection");advance();}
            case 9 -> {
                key().m_90848_(InputConstants.Type.MOUSE.m_84895_(4));
                if(shop!=null)shop.m_90848_(InputConstants.Type.KEYSYM.m_84895_(GLFW.GLFW_KEY_B));
                KeyMapping.m_90854_();
                if(shop!=null)ok(shop.m_90832_(GLFW.GLFW_KEY_B,0) && !key().m_90832_(GLFW.GLFW_KEY_B,0),"AP keeps B, RF2 moved to side button");
                press();advance();
            }
            case 10 -> {
                if(s==null && wait<16)return;
                ok(s!=null && s.getClass()==rf("LoadoutScreen"),"rebound mouse hold");
                key().m_7249_(false);s.m_6348_(0,0,4);
                ok(mc.f_91080_==s && !rows(s).contains("DUEL"),"mouse up preserves independent fold state");
                click(s,"CONTACT");advance();
            }
            case 11 -> {
                ok(s==null && choice().equals("satchel_contact"),"explicit click equipped new kind");
                Ward.save(mc,"remap");press();key().m_7249_(false);advance();
            }
            case 12 -> {if(wait<25)return;advance();}
            case 13 -> {
                if(FieldKit.kind(mc.f_91074_.m_21205_())!=Kind.CONTACT || wait<14)return;
                press();advance();
            }
            case 14 -> {
                if(wait<16)return;
                ok(s==null && !((boolean)field(FieldClient.class,"show")),"hand item hides HUD and blocks selector");
                Ward.save(mc,"contact-held");key().m_7249_(false);advance();
            }
        }
    }
}
