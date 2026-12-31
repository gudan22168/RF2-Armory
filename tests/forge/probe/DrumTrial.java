package localqa;
import static localqa.Probe.*;
import static localqa.Range.*;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.CameraType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import java.nio.file.*;
import java.util.*;
import rf2.reticles.*;

final class DrumTrial {
    static final boolean enabled=flags.contains("drums")||HandsTrial.enabled;
    static final String[] tag={"empty","tactical","third","interrupted","limited"};
    static final int[] initial={0,3,0,2,0};
    static final int[] reserve={12,12,12,12,2};
    static final int[] result={6,6,6,2,2};
    static volatile int active=-1,completed=-1;
    static ItemStack gun;
    static int i,start,phase,feed,first,previous=-1;
    static boolean begun,ending;
    static int rounds(ItemStack stack){return IGun.getIGunOrNull(stack).getCurrentAmmoCount(stack);}
    static void server(ServerLevel level,ServerPlayer actor)throws Exception{
        if(tick>1360)throw new AssertionError("reload timeout "+i+" "+phase);
        if(tick==25){
            GuideTrial.room(level,actor);gun=p.m_21205_();
            p.m_8999_(w,-1.5,0,.5,0,0);
        }
        if(tick<52)return;
        if(phase==0){
            if(i==tag.length){BenchFilm.flush();done=true;log("PASS");return;}
            IGun.getIGunOrNull(gun).setCurrentAmmoCount(gun,initial[i]);
            call(rf("NanoGuide"),"install",gun,i!=1);
            call(rf("NanoFuse"),"install",gun,i!=0);
            p.m_150109_().m_6836_(9,AmmoItemBuilder.create().setId(new ResourceLocation("tacz:40mm")).setCount(reserve[i]).build());
            p.f_36095_.m_182423_();
            first=feed=-1;previous=initial[i];begun=ending=false;phase=1;start=tick;
        }
        if(phase==1 && tick>=start+7){active=i;phase=2;}
        if(phase==2){
            var state=IGunOperator.fromLivingEntity(p).getSynReloadState();
            var type=state.getStateType();
            if(type.isReloading() && !begun){
                first=tick;begun=true;
                ok(type.isReloadingEmpty()==(initial[i]==0),"server start "+tag[i]+" "+type);
            }
            int current=rounds(gun);
            if(current!=previous){
                ok(tick-first>=28 && tick-first<=54,"feed timed after seating "+tag[i]);
                ok(current==result[i] && previous==initial[i] && feed<0 && begun && i!=3,"single refill "+tag[i]);
                previous=current;feed=tick;
                log("FEED "+tag[i]+" tick="+(tick-first)+" remaining="+state.getCountDown()+" reserve="+Bench.get(9).m_41613_());
            }
            if(begun && !type.isReloading() && !ending){ending=true;log("END "+tag[i]+" tick="+(tick-first));}
            if(completed==i && ending){
                boolean swap=i==3;
                ok(begun && (swap?feed<0 && current==initial[i]:feed>=0 && current==result[i]),"reload outcome "+tag[i]);
                ok(Bench.get(9).m_41613_()==reserve[i]+initial[i]-result[i],"reserve unchanged except feed "+tag[i]);
                ok(NanoGuide.fitted(gun)==(i!=1) && NanoFuse.fitted(gun)==(i!=0),"independent parts "+tag[i]);
                ok(p.m_21205_()==gun,"original launcher held "+tag[i]);
                active=-1;phase=3;start=tick;
            }
        }
        if(phase==3 && tick-start>8){phase=0;i++;}
    }
    static int currentCase=-1,ready,frames;
    static long zero;
    static boolean switched,back;
    static final Path folder=Path.of("drums");
    static void client(Minecraft mc)throws Exception{
        if(done||mc.f_91074_==null||mc.f_91080_!=null)return;
        int k=active;
        if(k<0||completed==k)return;
        var me=mc.f_91074_;
        mc.m_91300_().m_94919_();mc.f_91065_.m_93076_().m_93795_(false);
        if(currentCase!=k){
            currentCase=k;ready=0;zero=0;frames=0;switched=back=false;
            mc.f_91066_.m_92157_(k==2||HandsTrial.enabled?CameraType.THIRD_PERSON_FRONT:CameraType.FIRST_PERSON);
            return;
        }
        if(zero==0){
            var stack=me.m_21205_();
            if(!NanoFuse.launcher(stack)||rounds(stack)!=initial[k]||NanoGuide.fitted(stack)!=(k!=1) || NanoFuse.fitted(stack)!=(k!=0))return;
            if(HandsTrial.enabled)HandsTrial.start(mc);
            if(++ready<(k==0?28:16))return;
            Files.createDirectories(folder);
            Ward.save(mc,tag[k]+"-start");
            zero=System.nanoTime();
            IClientPlayerGunOperator.fromLocalPlayer(me).reload();
            log("DRUM "+tag[k]+" rounds="+initial[k]+" reserve="+reserve[k]);
            return;
        }
        long elapsed=(System.nanoTime()-zero)/1000000;
        if(k==3 && elapsed>=780 && !switched){me.m_150109_().f_35977_=1;switched=true;}
        if(k==3 && elapsed>=1510 && !back){me.m_150109_().f_35977_=0;back=true;}
        if(elapsed>=3100){
            Ward.save(mc,tag[k]+"-end");ok(frames>12,"frames "+tag[k]+" "+frames);completed=k;
        }
    }
    static void render(TickEvent.RenderTickEvent e){
        if(e.phase!=TickEvent.Phase.END || done || zero==0 || active<0 || active!=currentCase || completed==active)return;
        try{
            var mc=Minecraft.m_91087_();
            if(mc.f_91074_==null || mc.f_91080_!=null)return;
            long elapsed=(System.nanoTime()-zero)/1000000;
            int key=(int)(elapsed*30/1000);
            if(key<frames || elapsed>3100)return;
            var state=IGunOperator.fromLivingEntity(mc.f_91074_).getSynReloadState();
            log("FRAME "+tag[currentCase]+" "+key+" "+elapsed+" "+state.getStateType()+" "+state.getCountDown());
            if(HandsTrial.enabled)HandsTrial.record(tag[currentCase],key);
            BenchFilm.capture(mc,folder.resolve(tag[currentCase]+"-"+key+".png"));frames=key+1;
        }catch(Throwable t){done=true;log("FAIL "+t);t.printStackTrace();}
    }
}
