package localqa;
import static localqa.Probe.*;
import static localqa.Range.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import java.nio.file.*;
import rf2.reticles.*;

/** Render callback with no vertices. Read the live transforms before TaCZ restores the pose. */
final class RotorTrial {
    static final boolean enabled=flags.contains("rotor");
    static final Path dir=Path.of("rotor");
    static final double pitch=Math.PI/3;
    static volatile boolean go,ready,finished;
    static volatile int requested;
    static ItemStack gun;
    static int count=6,shots;
    static boolean supplied,refilled,creative;
    static volatile boolean extras;
    static void server(ServerLevel level,ServerPlayer actor)throws Exception{
        if(tick>1020)throw new AssertionError("rotor timeout "+step+" "+shots);
        if(tick==25){
            GuideTrial.room(level,actor);
            p.m_8999_(w,-1.5,0,.5,0,0);
            gun=p.m_21205_();
            IGun.getIGunOrNull(gun).setFireMode(gun,FireMode.SEMI);
            p.f_36095_.m_182423_();
        }
        if(tick<48)return;
        go=true;
        if(extras && !creative){
            ok(shots==9 && requested==shots && refilled && count==0 && Bench.get(9).m_41619_(),"nine triggers nine debits");
            ok(NanoGuide.fitted(gun)&&NanoFuse.fitted(gun),"both modules retained on rotor test");
            var next=gun.m_41777_();
            IGun.getIGunOrNull(next).setCurrentAmmoCount(next,6);
            p.m_150109_().m_6836_(1,next);
            p.m_143403_(net.minecraft.world.level.GameType.CREATIVE);
            p.f_36095_.m_182423_();creative=true;
        }
        int now=DrumTrial.rounds(gun);
        if(now!=count){
            if(now==count-1){
                shots++;log("DEBIT "+shots+" "+count+" "+now+" tick="+tick);
            }else{
                ok(shots==6 && supplied && !refilled && count==0 && now==3,"three-round refill after six shots");
                refilled=true;
            }
            count=now;
        }
        if(ready && !supplied){
            ok(count==0 && shots==6,"six live shots drained drum");
            p.m_150109_().m_6836_(9,AmmoItemBuilder.create().setId(new ResourceLocation("tacz:40mm")).setCount(3).build());
            IGun.getIGunOrNull(gun).setFireMode(gun,FireMode.AUTO);
            call(rf("NanoGuide"),"install",gun,true);
            call(rf("NanoFuse"),"install",gun,true);
            p.f_36095_.m_182423_();supplied=true;
        }
        if(finished){
            ok(creative && now==0 && requested==11 && shots==9,"original launcher still empty after switch");
            log("CREATIVE remaining="+DrumTrial.rounds(Bench.get(1)));
            BenchFilm.flush();done=true;log("PASS");
        }
    }
    static BedrockGunModel model;
    static BedrockPart rotor,carousel,outer,hub;
    static boolean old;
    static final class Observer extends BedrockPart {
        Observer(){super("qa_rotor_meter");}
        @Override public void render(PoseStack pose,ItemDisplayContext ctx,VertexConsumer out,int light,int overlay,
                                     float r,float g,float b,float alpha,MultiBufferSource buffers){
            String view=ctx.name();
            if(!view.contains("PERSON"))return;
            // Shader shadows and the YSM corner avatar render an additional
            // third-person item in a first-person frame. Only sample the camera.
            if(Minecraft.m_91087_().f_91066_.m_92176_().m_90612_()!=view.startsWith("FIRST"))return;
            mask=0;
            for(int j=0;j<6;j++)if(model.getNode("rf2_chamber_"+j).visible)mask|=1<<j;
            wheel=old?0:rotor.zRot;live=old?0:carousel.zRot;
            casing=outer.zRot;third=view.startsWith("THIRD");observed++;
        }
    }
    static int ticked,step,frames,observed,mask,recorded=-1,lastRead;
    static float wheel,live,casing;
    static boolean third;
    static long zero,reload;
    static long ms(){return (System.nanoTime()-zero)/1_000_000;}
    static void client(Minecraft mc)throws Exception{
        if(!go || done || finished || mc.f_91074_==null || mc.f_91080_!=null)return;
        var me=mc.f_91074_;mc.m_91300_().m_94919_();mc.f_91065_.m_93076_().m_93795_(false);
        var held=me.m_21205_();if(!NanoFuse.launcher(held))return;
        if(model==null){
            model=TimelessAPI.getGunDisplay(held).orElseThrow().getGunModel();
            rotor=model.getNode("rf2_rotor");carousel=model.getNode("rf2_carousel");old=rotor==null && carousel==null;
            outer=model.getNode("magazine");hub=model.getNode("rf2_payload");
            (old?hub:carousel).addChild(new Observer());
            Files.createDirectories(dir);log("ROTOR TEST legacy="+old);
        }
        int ammo=DrumTrial.rounds(held);
        var op=IClientPlayerGunOperator.fromLocalPlayer(me);
        if(zero==0){if(++ticked>=22 && ammo==6){zero=System.nanoTime();ticked=0;}return;}
        ticked++;
        if(step==6){
            if(ticked<22)return;
            if(!ready){ready=true;ticked=0;return;}
            if(reload==0){
                if(ticked<7 || !NanoGuide.fitted(held) || me.m_150109_().m_8020_(9).m_41613_()!=3)return;
                reload=ms();op.reload();log("RELOAD rotor "+reload);return;
            }
            if(ms()-reload<2980 || ammo!=3 || IGunOperator.fromLivingEntity(me).getSynReloadState().getStateType().isReloading())return;
            step++;ticked=0;
        }
        if(step==10){
            if(ticked==26)ok(op.shoot()!=ShootResult.SUCCESS,"dry trigger refused");
            if(ticked>36){
                ok(observed>45 && frames>160,"recorded real first and third person views");
                extras=true;step++;ticked=0;
            }
            return;
        }
        if(step==11){
            if(!me.m_7500_() || !NanoFuse.launcher(me.m_150109_().m_8020_(1)))return;
            me.m_150109_().f_35977_=1;step++;ticked=0;return;
        }
        if(step==12 || step==13){
            if(ticked<28 || (step==12&&ammo!=6) || op.shoot()!=ShootResult.SUCCESS)return;
            requested++;log("TRIGGER "+requested+" ms="+ms()+" loaded="+ammo);
            step++;ticked=0;return;
        }
        if(step==14){
            if(ticked==24)me.m_150109_().f_35977_=0;
            if(ticked>=41 && ammo==0)finished=true;
            return;
        }
        if(step==8 && ticked==18)mc.f_91066_.m_92157_(CameraType.THIRD_PERSON_FRONT);
        if(step==9 && ticked==18)mc.f_91066_.m_92157_(CameraType.FIRST_PERSON);
        int expected=step<6?6-step:10-step;
        if(ticked<(step==0?14:step==7?7:27) || ammo!=expected)return;
        var result=op.shoot();
        if(result!=ShootResult.SUCCESS){
            if(ticked%20==0)log("rotor trigger blocked "+step+" "+result);
            return;
        }
        requested++;log("TRIGGER "+requested+" ms="+ms()+" loaded="+ammo);
        step++;ticked=0;
    }
    // The ammo HUD sits on the rear cap in 16:9. Omit the overlay only
    // in this instrumented film, leaving items, the hand and world rendered.
    static void film(net.minecraftforge.client.event.RenderGuiEvent.Pre e){
        if(zero!=0 && !done && !finished && step<=6)e.setCanceled(true);
    }
    static void render(TickEvent.RenderTickEvent e){
        if(e.phase!=TickEvent.Phase.END || done || finished || zero==0)return;
        try{
            var mc=Minecraft.m_91087_();
            if(mc.f_91074_==null || mc.f_91080_!=null)return;
            if(!old && (rotor.zRot!=0 || carousel.zRot!=0))throw new AssertionError("spin leaked between renders");
            long time=ms();
            int k=(int)(time*30/1000);
            if(k<=recorded || time>31000)return;
            int n=DrumTrial.rounds(mc.f_91074_.m_21205_());
            boolean seen=observed!=lastRead;
            log("SPIN "+k+" "+time+" "+requested+" "+n+" "+mask+" "+wheel+" "+live+" "+casing+" "+(third?"third":"first")+" "+seen);
            if(seen&&!old && Math.abs(wheel-live)>.00001)throw new AssertionError("plate out of register");
            // Keep reading every visible tick. Full framebuffer readback on a heavily
            // shaded frame stalls some drivers long enough to miss a whole index.
            // The shader comparison uses the third shot only, unlike the full film.
            if(!flags.contains("shader") || requested==3 && n==3 && -wheel>2.12 && -wheel<3.13)
                BenchFilm.capture(mc,dir.resolve("frame-"+k+".png"));
            frames++;lastRead=observed;recorded=k;
        }catch(Throwable t){log("FAIL "+t);t.printStackTrace();done=true;}
    }
}
