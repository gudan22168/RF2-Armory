package localqa;

import static localqa.Probe.*;
import static localqa.Range.*;
import static localqa.Bench.*;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.client.gui.GunSmithTableScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import rf2.reticles.*;

/** Five physically separate copies with identical names and NBT, via the real table. */
final class RackTrial {
    static final int[] slots={0,2,8,21,40};
    static volatile int step=-1;
    static ItemStack stock;
    static boolean opened;
    static int age;
    static Screen layer;
    static void server(ServerLevel level,ServerPlayer actor)throws Exception{
        if(tick==25){
            Ward.setupScene(level,actor);clear();place(level,ORIGIN);
            stock=equip(p,"nano_gl",FireMode.AUTO).m_41777_();
            for(int i:slots)p.m_150109_().m_6836_(i,stock.m_41777_());
            put(28,"rf2_reticles:short_fuse",2);
            put(29,"rf2_reticles:trajectory_module",1);
            p.f_36095_.m_182423_();
        }
        if(tick>55 && p.m_150109_().f_35977_==2 && !opened){
            opened=true;open(level,ORIGIN,p);
        }
        if(step==8){
            for(int i:slots){
                var expected=stock.m_41777_();
                if(i==21)call(rf("NanoFuse"),"install",expected,true);
                if(i==40)call(rf("NanoGuide"),"install",expected,true);
                ok(ItemStack.m_41728_(expected,get(i)),"rack server slot="+i+" fuse="+(i==21)+" guide="+(i==40));
            }
            ok(parts()==1 && number(FieldKit.GUIDE.get())==0 && p.m_150109_().f_35977_==2,"only selected copies and materials changed");
            done=true;log("PASS");
        }
        if(tick>620)throw new AssertionError("slot map stage "+step);
    }
    static void press(Screen s,int x,int y)throws Exception{
        int u=(int)call(s,"xAt",x),v=(int)call(s,"yAt",y);
        s.m_6375_(u,v,0);s.m_6348_(u,v,0);
    }
    static void client(Minecraft mc)throws Exception{
        if(done || mc.f_91074_==null || step==8)return;
        var me=mc.f_91074_;
        mc.m_91300_().m_94919_();mc.f_91065_.m_93076_().m_93795_(false);
        var s=mc.f_91080_;
        if(s==null){
            if(step<0 && NanoFuse.launcher(me.m_150109_().m_8020_(2)))me.m_150109_().f_35977_=2;
            return;
        }
        for(String key:new String[]{"f_91507_","f_91508_"}){
            var f=mc.f_91067_.getClass().getDeclaredField(key);f.setAccessible(true);
            double pixel=8;
            if(s instanceof RefitScreen && (step==1 || step==3)){
                int x=step==1?187:148,y=step==1?147:164;
                var win=mc.m_91268_();
                pixel=key.equals("f_91507_")?((int)call(s,"xAt",x)+.5)*win.m_85441_()/win.m_85445_()
                        :((int)call(s,"yAt",y)+.5)*win.m_85442_()/win.m_85446_();
            }
            f.setDouble(mc.f_91067_,pixel);
        }
        if(step==-1 && s instanceof GunSmithTableScreen){
            if(++age<12)return;
            int x=(int)call(RefitScreen.class,"ex",s)+25,y=(int)call(RefitScreen.class,"ey",s)+9;
            ok(MinecraftForge.EVENT_BUS.post(new ScreenEvent.MouseButtonPressed.Pre(s,x,y,0)),"slot map entered");
            step=0;age=0;return;
        }
        if(!(s instanceof RefitScreen))return;
        if(layer==null)layer=s;
        if(s!=layer)throw new AssertionError("unexpected new screen");
        var reply=field(s,"reply");
        if(reply==null || (boolean)field(s,"pending") || ++age<10)return;
        int i=(int)field(s,"slot");
        int[] expected={2,8,21,21,40,40,40,0};
        ok(i==expected[step] && i==(int)call(field(s,"request"),"slot"),"rack target "+step+" inventory="+i);
        var choices=call(s,"guns",me);
        int over=(int)call(s,"rackAt",(double)(int)field(s,"mouseX"),(double)(int)field(s,"mouseY"),choices);
        if(step==1 || step==3){
            ok(over==(step==1?21:40),"hover reaches unselected gun "+step);
            ok("".equals(field(s,"tip")),"no location tooltip "+step);
        }
        if(step==0){
            for(int n=0;n<=40;n++)if(n<36 || n==40){
                int x=n==40?148:160+9*(n%9),y=n==40||n<9?164:139+8*(n/9-1);
                int got=(int)call(s,"rackAt",(double)(int)call(s,"xAt",x),(double)(int)call(s,"yAt",y),choices);
                if(got!=(((java.util.List<?>)choices).contains(n)?n:-1))throw new AssertionError("map "+n+" got "+got);
            }
            ok(true,"all 37 inventory hit boxes");
        }
        switch(step){
            case 0 -> {
                Ward.save(mc,"rack-main");
                press(s,156+9*4+4,164);
                ok((int)field(s,"slot")==2,"empty hotbar cell ignored");
                press(s,156+9*8+4,164);
            }
            case 1 -> {Ward.save(mc,"rack-hotbar");press(s,156+9*3+4,147);}
            case 2 -> {Ward.save(mc,"rack-bag");ok(Ward.button(s,"CONFIRM"),"fit row 2 col 4");}
            case 3 -> {
                ok(NanoFuse.fitted(me.m_150109_().m_8020_(21)),"bag received fuse");
                Ward.save(mc,"rack-fitted");press(s,148,164);
            }
            case 4 -> ok(Ward.button(s,"GUIDE"),"offhand choose guide");
            case 5 -> {Ward.save(mc,"rack-offhand");ok(Ward.button(s,"CONFIRM"),"fit offhand only");}
            case 6 -> {
                ok(NanoGuide.fitted(me.m_150109_().m_8020_(40)),"offhand received module");
                ok(Ward.button(s,"NEXT"),"next after offhand");
            }
            case 7 -> {Ward.save(mc,"rack-first");ok(Ward.button(s,"BACK"),"no extra page");}
        }
        age=0;step++;
    }
}
