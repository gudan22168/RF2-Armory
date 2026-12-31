package localqa;

import static localqa.Bench.*;
import static localqa.Probe.*;
import static localqa.Range.*;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.client.gui.GunSmithTableScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;
import rf2.reticles.*;

/** Exercise actual keys, clicks, packets, renderer and mode changes at an RF2 table. */
final class BatchTrial {
    static volatile int visit=1,ready;
    static int step,age;
    static Screen workbench;
    static Object before;
    static int clicks;
    static float rotation;
    static void commit(Screen s)throws Exception{
        workbench=s;before=field(s,"request");rotation=(float)field(s,"turn");
        click(s,"CONFIRM");clicks++;
    }
    static void settled(Screen s,int expectedRows,String expectedOp)throws Exception{
        var next=field(s,"request");var reply=field(s,"reply");
        ok(s==workbench && !"DONE".equals(""+call(reply,"status")) &&
                expectedOp.equals(""+field(s,"op")) && (float)field(s,"turn")==rotation &&
                (int)call(next,"serial")!=(int)call(before,"serial") &&
                (int)call(next,"serial")== (int)call(reply,"serial") && (long)call(next,"ticket")==0L,
                "unchanged screen and angle, fresh preview "+clicks+" "+expectedOp);
        ok(((java.util.List<?>)field(s,"ingredients")).size()==expectedRows && "".equals(field(s,"notice")) ==
                "READY".equals(""+call(reply,"status")),"live ingredient rows "+expectedRows);
        if(expectedOp.equals("CONVERT")){
            for(String key:java.util.List.of("LESS","AMOUNT","MORE","MAX","CONFIRM")){
                boolean found=false;
                for(Object b:(java.util.List<?>)field(s,"buttons"))if(key.equals(""+call(b,"id")))found=true;
                if(!found)throw new AssertionError("post-submit controls missing "+key);
            }
            ok(true,"batch input and confirm remain in place "+clicks);
        }
    }
    static final boolean dense=flags.contains("dense");
    private static void custom(ServerLevel level,ServerPlayer player){
        if(ready==0){
            pack(13);put(1,"stone_pressure_plate",63);put(2,"redstone",63);
            put(3,"diamond",12);put(4,"lapis_lazuli",24);put(5,"quartz",36);
            for(int i=10;i<22;i++)put(i,"iron_ingot",64);
        }else if(ready==1){
            ok(number(FieldKit.CHARGE.get())==1 && number(FieldKit.SENSOR.get())==12 &&
                number(type("iron_ingot"))==0 && number(type("stone_pressure_plate"))==51
                && number(type("quartz"))==0 && number(type("lapis_lazuli"))==0
                && number(type("diamond"))==0 && number(type("redstone"))==51,
                "six additional materials charged once including 768 iron");
            clear();p.m_143403_(GameType.CREATIVE);
        }else{
            ok(number(FieldKit.SENSOR.get())==16 && number(type("iron_ingot"))==0,
                    "six unlimited materials grant only requested result");
            done=true;log("PASS");return;
        }
        put(8,"cobblestone",visit);p.f_36095_.m_182423_();
        if(ready==0)open(level,ORIGIN,player);
        ready=visit;
    }
    static void server(ServerLevel level,ServerPlayer actor)throws Exception{
        if(tick==24){Ward.setupScene(level,actor);place(level,ORIGIN);}
        if(tick<65)return;
        if(tick>1150)throw new AssertionError("batch timeout "+visit+" "+step);
        if(visit==ready)return;
        if(dense){custom(level,actor);return;}
        switch(ready){
            case 1 -> ok(number(FieldKit.CHARGE.get())==1 && number(FieldKit.SENSOR.get())==13
                && number(type("redstone"))==51 && number(type("stone_pressure_plate"))==51,"13 timed and 1 contact, 12 converted once");
            case 2 -> ok(number(FieldKit.CHARGE.get())==0 && number(FieldKit.SENSOR.get())==16
                && number(type("redstone"))==0 && number(type("stone_pressure_plate"))==0,"empty creative inventory produced 16");
            case 3 -> ok(parts()==1 && NanoFuse.fitted(get(0)),"creative fit and make without costs");
            case 4 -> ok(number(FieldKit.SENSOR.get())==16 && number(FieldKit.CHARGE.get())==8,"creative merge limited to room");
            case 5 -> ok(number(FieldKit.SENSOR.get())==0,"no free item from survival shortage");
            case 6 -> {ok(number(FieldKit.SENSOR.get())==0,"no conversion on mode change");done=true;log("PASS");return;}
        }
        if(visit!=6)clear();
        switch(visit){
            case 1 -> {
                pack(13);put(1,"stone_pressure_plate",63);put(2,"redstone",63);put(3,"rf2_reticles:satchel_contact",1);
            }
            case 2 -> p.m_143403_(GameType.CREATIVE);
            case 3 -> FuseTrial.gun(false,FireMode.AUTO);
            case 4 -> {
                pack(8);put(3,"rf2_reticles:satchel_contact",13);full();
            }
            case 5 -> {p.m_143403_(GameType.SURVIVAL);pack(2);}
            case 6 -> p.m_143403_(GameType.CREATIVE);
        }
        if(visit<6)put(8,"cobblestone",visit);
        p.f_36095_.m_182423_();
        if(ready==0)open(level,ORIGIN,actor);
        ready=visit;
    }
    private static void next(){step++;age=0;}
    private static void close(Screen s){
        s.m_7933_(GLFW.GLFW_KEY_ESCAPE,0,0);
        step=age=0;visit++;
    }
    private static void click(Screen s,String key)throws Exception{
        if(!Ward.button(s,key))throw new AssertionError("no "+key+" visit "+visit+" step "+step);
    }
    private static void enter(Screen s,String value)throws Exception{
        click(s,"AMOUNT");
        s.m_7933_(GLFW.GLFW_KEY_A,0,GLFW.GLFW_MOD_CONTROL);
        for(char c:value.toCharArray())s.m_5534_(c,0);
    }
    private static void bill(Screen s,String state,int quantity,int limit)throws Exception{
        var reply=field(s,"reply");
        if(!state.equals(""+call(reply,"status")) || quantity!=(int)field(s,"quantity") || limit!=(int)call(reply,"limit"))
            throw new AssertionError(visit+"."+step+" "+reply+" qty="+field(s,"quantity"));
        ok(true,"batch "+visit+"."+step+" "+state+" count="+quantity+" maximum="+limit);
    }
    static void client(Minecraft mc)throws Exception{
        if(done || mc.f_91074_==null || ready!=visit)return;
        var local=mc.f_91074_;
        if(local.m_150109_().m_8020_(8).m_41613_()!=Math.min(visit,5))return;
        if(local.m_7500_()!=(visit>1 && visit!=5))return;
        Screen s=mc.f_91080_;
        for(String key:java.util.List.of("f_91507_","f_91508_")){
            var a=mc.f_91067_.getClass().getDeclaredField(key);a.setAccessible(true);a.setDouble(mc.f_91067_,8);
        }
        if(step==0 && visit<6){
            if(!(s instanceof GunSmithTableScreen) || ++age<7)return;
            int x=(int)call(RefitScreen.class,"ex",s)+20,y=(int)call(RefitScreen.class,"ey",s)+9;
            ok(MinecraftForge.EVENT_BUS.post(new ScreenEvent.MouseButtonPressed.Pre(s,x,y,0)),"open batch "+visit);
            next();return;
        }
        if(!(s instanceof RefitScreen) || (boolean)field(s,"pending"))return;
        if(field(s,"reply")==null && !(visit==2 && step==1))return;
        if(++age<6)return;
        if(dense){
            if(visit==2 && step==1){click(s,"PACKS");next();return;}
            int phase=step-(visit==2?1:0),amount=visit==1?12:16;
            if(phase==1){bill(s,"READY",1,amount);click(s,"MAX");}
            if(phase==2){
                bill(s,"READY",amount,amount);
                var costs=(java.util.List<?>)call(field(s,"reply"),"costs");
                ok(costs.size()==7 && costs.toString().contains("iron_ingot, need="+(amount*64)+","),
                        "two columns seven entries and total "+(amount*64));
                Ward.save(mc,visit==1?"dense-stock":"dense-infinite");commit(s);
            }
            if(phase==3){
                bill(s,visit==1?"MATERIALS":"READY",visit==1?1:16,visit==1?0:16);
                settled(s,7,"CONVERT");Ward.save(mc,visit==1?"dense-after":"dense-free-after");close(s);return;
            }
            next();return;
        }
        if(visit==1){
            switch(step){
                case 1 -> {
                    bill(s,"READY",1,13);
                    var prior=field(s,"reply");enter(s,"12");
                    call(RefitScreen.class,"receive",prior);
                    ok(field(s,"reply")==null && ((java.util.List<?>)field(s,"ingredients")).size()==3
                            && !Ward.button(s,"CONFIRM"),"old quote ignored, retained rows cannot submit");
                }
                case 2 -> {
                    bill(s,"READY",12,13);
                    ok((boolean)call(field(s,"amount"),"editing"),"typing kept focus through quote");
                    Ward.save(mc,"typing");
                    s.m_7933_(GLFW.GLFW_KEY_BACKSPACE,0,0);
                    s.m_7933_(GLFW.GLFW_KEY_BACKSPACE,0,0);
                    s.m_5534_('x',0);s.m_5534_('-',0);
                    ok(!(boolean)call(field(s,"amount"),"valid"),"blank and non-digits cannot commit");
                }
                case 3 -> {ok(!Ward.button(s,"CONFIRM"),"no submit while blank");enter(s,"17");}
                case 4 -> {ok(!Ward.button(s,"CONFIRM"),"no submit above 16");enter(s,"0");}
                case 5 -> {ok(!Ward.button(s,"CONFIRM"),"no submit for zero");enter(s,"16");}
                case 6 -> {bill(s,"MATERIALS",16,13);Ward.save(mc,"shortfall");click(s,"MAX");}
                case 7 -> {bill(s,"READY",13,13);click(s,"LESS");}
                case 8 -> {bill(s,"READY",12,13);click(s,"MORE");}
                case 9 -> {
                    bill(s,"READY",13,13);enter(s,"12");
                    s.m_7933_(GLFW.GLFW_KEY_ENTER,0,0);
                    ok(!(boolean)field(s,"pending"),"input Enter finishes editing only");
                }
                case 10 -> {
                    bill(s,"READY",12,13);Ward.save(mc,"twelve");commit(s);
                    ok(!Ward.button(s,"CONFIRM"),"one confirmation per quote");
                }
                case 11 -> {
                    bill(s,"READY",1,1);settled(s,3,"CONVERT");
                    var rows=(java.util.List<?>)field(s,"ingredients");
                    ok((int)call(rows.get(0),"have")==1 && (int)call(rows.get(1),"have")==51 &&
                            (int)call(rows.get(2),"have")==51 && (int)call(field(s,"amount"),"number")==1,
                            "remaining 1 / 51 / 51 displayed with quantity clamped to one");
                    Ward.save(mc,"twelve-done");close(s);return;
                }
            }
        }else if(visit==2){
            switch(step){
                case 1 -> click(s,"PACKS");
                case 2 -> {bill(s,"READY",1,16);click(s,"MAX");}
                case 3 -> {bill(s,"READY",16,16);Ward.save(mc,"infinite");commit(s);}
                case 4 -> {
                    bill(s,"READY",16,16);settled(s,3,"CONVERT");Ward.save(mc,"creative-repeat");
                    ok(!(boolean)field(s,"mountOffered"),"no false last timed handover in creative");
                    close(s);return;
                }
            }
        }else if(visit==3){
            switch(step){
                case 1 -> {bill(s,"READY",1,1);Ward.save(mc,"free-fit");commit(s);}
                case 2 -> {bill(s,"READY",1,1);settled(s,0,"REMOVE");click(s,"PART");}
                case 3 -> {bill(s,"READY",1,1);Ward.save(mc,"free-make");commit(s);}
                case 4 -> {bill(s,"READY",1,1);settled(s,3,"MAKE");close(s);return;}
            }
        }else if(visit==4){
            switch(step){
                case 1 -> {bill(s,"READY",1,3);click(s,"MAX");}
                case 2 -> {bill(s,"READY",3,3);Ward.save(mc,"room");commit(s);}
                case 3 -> {bill(s,"FULL",3,0);settled(s,3,"CONVERT");Ward.save(mc,"room-full");close(s);return;}
            }
        }else if(visit==5){
            if(step==1)enter(s,"12");
            else{
                bill(s,"MATERIALS",12,2);ok(!Ward.button(s,"CONFIRM"),"stock limits survive mode switch");
                age=step=0;visit++;return;
            }
        }else if(visit==6){
            if(!(boolean)field(s,"creative"))return;
            bill(s,"READY",12,16);Ward.save(mc,"mode-change");close(s);return;
        }
        next();
    }
}
