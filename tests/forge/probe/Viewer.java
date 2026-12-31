package localqa;
import static localqa.Probe.*;

import com.tacz.guns.client.gui.GunSmithTableScreen;
import com.tacz.guns.entity.EntityKineticBullet;
import java.nio.file.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.network.simple.SimpleChannel;
import rf2.reticles.*;

final class Viewer {
    private static final Path root=Path.of("..");
    private static final boolean a=!flags.contains("bravo");
    private static final String name=a?"A":"B";
    private static int last=-1,age,step,waitReason,submitted;
    private static Object layer,lockedTable;
    private static int switchedSerial;
    private static boolean posted,tracked,drop,identityChecked;
    private static long arrived;
    private static EntityKineticBullet bullet;
    private static void mark(String report)throws Exception{
        if(!posted){log("REPORT "+name+" step="+last+" "+report);Files.writeString(root.resolve(name+last),report);posted=true;}
    }
    private static SimpleChannel net()throws Exception{return (SimpleChannel)field(DualPistols.class,"NET");}
    private static void refit(Minecraft mc)throws Exception{
        var s=mc.f_91080_;
        if(age%80==0)log("STATE client "+name+" step "+step+" gui="+s+" fitted="+NanoFuse.fitted(mc.f_91074_.m_21205_())+
                (s instanceof RefitScreen?" pending="+field(s,"pending")+" reply="+field(s,"reply"):""));
        if(s instanceof GunSmithTableScreen table && step==0){
            if(!a && last==1){
                if(lockedTable==null){
                    if(age<24)return;
                    ok(!RefitCore.granted(table.m_6262_()),"B locked before upgrade");
                    int x=(int)call(RefitScreen.class,"ex",s)+22,y=(int)call(RefitScreen.class,"ey",s)+7;
                    ok(!MinecraftForge.EVENT_BUS.post(new ScreenEvent.MouseButtonPressed.Pre(s,x,y,0)),"B cannot click locked area");
                    lockedTable=table;Files.writeString(root.resolve("B-locked"),"ok");return;
                }
                if(!RefitCore.granted(table.m_6262_()))return;
                if(!(mc.f_91073_.m_7702_(Bench.ORIGIN) instanceof com.tacz.guns.block.entity.GunSmithTableBlockEntity be)
                        || !RefitCore.installed(be))return;
                ok(table==lockedTable,"B received bench model and tab without reopening");
            }
            if(!RefitCore.granted(table.m_6262_()))return;
            int x=(int)call(RefitScreen.class,"ex",s)+22,y=(int)call(RefitScreen.class,"ey",s)+7;
            if(MinecraftForge.EVENT_BUS.post(new ScreenEvent.MouseButtonPressed.Pre(s,x,y,0))){step=1;return;}
        }
        if(!(s instanceof RefitScreen))return;
        if(last==2 && step==0){
            ok(layer==s && "REMOVE".equals(""+field(s,"op")),"remove directly from the same table");
            step=1;
        }
        var r=field(s,"reply");
        if(r==null || (boolean)field(s,"pending"))return;
        String status=""+call(r,"status");
        if(last==1 && flags.contains("transfers")){
            if(step==1 && switchedSerial==0){
                // Rapidly select a same-name spare and switch back before its quote
                // arrives. B also takes the delayed network route in the lag run.
                ok((int)field(s,"slot")==0,"main hand initially selected");
                RackTrial.press(s,187,147);
                var other=field(s,"request");
                ok((int)call(other,"slot")==21 && field(s,"reply")==null,"selected duplicate in bag");
                RackTrial.press(s,160,164);
                var req=field(s,"request");
                switchedSerial=(int)call(req,"serial");
                ok(switchedSerial>(int)call(other,"serial") && (int)call(req,"slot")==0 &&
                        field(s,"reply")==null && !Ward.button(s,"CONFIRM"),"switch invalidates both old offers");
                step=9;return;
            }
            if(step==9){
                ok((int)call(r,"serial")==switchedSerial && (int)field(s,"slot")==0 && "READY".equals(status),
                        "rapid rack round trip bound to main hand");
                step=1;
            }
            if(a && step==1 && !NanoGuide.fitted(mc.f_91074_.m_21205_())){
                if(Ward.button(s,"GUIDE")){step=11;layer=s;}return;
            }
            if(a && step==11){
                ok(s==layer && "FIT_GUIDE".equals(""+field(s,"op")) && status.equals("READY"),"guide install quote");
                var req=field(s,"request");var key=call(r,"ticket");
                if(!Ward.button(s,"CONFIRM"))return;
                net().sendToServer(call(req,"confirm",key));step=12;return;
            }
            if(a && step==12){
                if(!NanoGuide.fitted(mc.f_91074_.m_21205_()) || field(rf("NanoSight"),"flight")==null)return;
                var spec=(NanoGuide.Flight)field(rf("NanoSight"),"flight");
                if(!Ward.button(s,"FUSE"))return;
                ok(s==layer && Math.abs(spec.speed()-2.5)<1e-5 && spec.ticks()==38,
                        "A received server sight profile after duplicate install "+spec);
                step=1;return;
            }
            if(!a && step==2)ok(field(rf("NanoSight"),"flight")==null,"no private profile on B before handoff");
        }
        if(step==1 && status.equals("READY")){
            if(last==1 || last==7)Ward.save(mc,"table"+last);
            var req=field(s,"request");var key=call(r,"ticket");
            if(!Ward.button(s,"CONFIRM"))return;
            submitted=(int)call(req,"serial");layer=s;
            net().sendToServer(call(req,"confirm",key));
            step=2;
            if(last==2 && a){mark("disconnect after double remove request");done=true;log("PASS");}
        }else if(step==2 && status.equals("READY")){
            if(NanoFuse.fitted(mc.f_91074_.m_21205_())!=(last==1))return;
            ok(s==layer && (int)call(r,"serial")!=submitted && (boolean)field(s,"showApplied")
                    && (last==1?"REMOVE":"FIT").equals(""+field(s,"op")),"live launcher after confirmation "+last);
            mark("C2S confirm, duplicate and real inventory sync");
            if(last!=1){
                mc.f_91080_.m_7379_();
                if(mc.f_91080_!=null)mc.f_91080_.m_7379_();
            }
        }else if(!status.equals("READY"))throw new AssertionError("UI "+status+" "+last);
    }
    private static int owned(Minecraft mc,FieldKit.Kind kind)throws Exception{
        return (int)call(FieldClient.class,"amount",mc.f_91074_,kind);
    }
    private static void submit(net.minecraft.client.gui.screens.Screen s,Object bill)throws Exception{
        var req=field(s,"request");
        var duplicate=call(req,"confirm",call(bill,"ticket"));
        if(!Ward.button(s,"CONFIRM"))return;
        submitted=(int)call(req,"serial");layer=s;
        net().sendToServer(duplicate);
        step=6;
        if(a){
            ok((boolean)field(s,"pending"),"A closes with reply still in flight");
            s.m_7379_();
        }
    }
    private static void convert(Minecraft mc)throws Exception{
        var s=mc.f_91080_;
        if(last==26 && step==0 && s instanceof GunSmithTableScreen){
            if(owned(mc,FieldKit.Kind.PACK)!=(a?2:4))return;
            Handover.mount("satchel");
            int x=(int)call(RefitScreen.class,"ex",s)+20,y=(int)call(RefitScreen.class,"ey",s)+6;
            if(MinecraftForge.EVENT_BUS.post(new ScreenEvent.MouseButtonPressed.Pre(s,x,y,0)))step=1;
            return;
        }
        if(last==27 && a && step==6 && s instanceof GunSmithTableScreen){
            if(owned(mc,FieldKit.Kind.CONTACT)!=2 || age<14)return;
            ok(owned(mc,FieldKit.Kind.PACK)==0 && LoadoutTrial.choice().equals("satchel"),"A delayed reply kept manual timed at zero");
            s.m_7379_();
            mark("left page without changing loadout");return;
        }
        if(!(s instanceof RefitScreen) || (boolean)field(s,"pending"))return;
        var r=field(s,"reply");
        if(r==null)return;
        String status=""+call(r,"status");
        if(last==26 && step==1){
            if(Ward.button(s,"PACKS"))step=2;
            return;
        }
        if(last==28 && step==0){
            ok(layer==s && status.equals("READY") && (int)field(s,"quantity")==2,
                    "next pair ready without leaving or refreshing");
            step=3;
        }
        if(step==2){
            if(last==26){
                if(!Ward.button(s,"AMOUNT"))return;
                s.m_5534_('1',0);s.m_5534_('2',0);
                ok(field(s,"reply")==null && ((java.util.List<?>)field(s,"ingredients")).size()==3,
                        "materials retained while quote in flight");
                s.m_7933_(org.lwjgl.glfw.GLFW.GLFW_KEY_A,0,org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL);
                s.m_5534_('2',0);
                ok((int)field(s,"quantity")==2,"newest keystroke supersedes 12 at shared table");
                step=3;
            }
            return;
        }
        if(!status.equals("READY") && !(last==28 && step==6 && status.equals("MATERIALS")))
            throw new AssertionError("batch "+last+" "+status);
        if(last==26 && step==3 && status.equals("READY")){
            ok((int)field(s,"quantity")==2,"independent two-pack bill");
            mark("ready to convert two at shared table");return;
        }
        if((last==27 && step==0 || last==28 && step==3) && status.equals("READY")){
            ok((int)field(s,"quantity")==2,"quantity retained across peer reply");
            submit(s,r);return;
        }
        if(!a && step==6){
            boolean all=last==28;
            ok(s==layer && (int)call(r,"serial")!=submitted && status.equals(all?"MATERIALS":"READY")
                    && (int)field(s,"quantity")== (all?1:2) && ((java.util.List<?>)field(s,"ingredients")).size()==3,
                    "shared table repriced in place "+last);
            if(owned(mc,FieldKit.Kind.CONTACT)!=(all?4:2))return;
            ok(owned(mc,FieldKit.Kind.PACK)==(all?0:2) && (boolean)field(s,"mountOffered")==all,
                    "B receipt counts and offer after replay "+last);
            if(!all){mark("two left, no switch");return;}
            if(!Ward.button(s,"MOUNT"))return;
            ok(LoadoutTrial.choice().equals("satchel_contact"),"B explicit switch only");
            s.m_7379_();
            if(mc.f_91080_!=null)mc.f_91080_.m_7379_();
            mark("four converted, stored contact");
        }
    }
    // A is a real, reconnected client. B only observes a remote Player and
    // receives normal TaCZ sync packets including the optional connection delay.
    private static net.minecraft.world.entity.player.Player subject;
    private static int visiblePlayers,remoteFrames,measured,remoteMask=-1,stowed,lifted;
    private static String sequence="";
    private static boolean finishedAtB;
    static void remotePlayer(net.minecraftforge.client.event.RenderPlayerEvent.Post e){
        if(subject==null || e.getEntity()!=subject || last<32 || last>33 || done)return;
        visiblePlayers++;
        HandsTrial.measure(e);
        measured=HandsTrial.touched;
    }
    static void remoteFrame(net.minecraftforge.event.TickEvent.RenderTickEvent e){
        if(e.phase!=net.minecraftforge.event.TickEvent.Phase.END || last!=33 || a || subject==null ||
                measured==HandsTrial.prior || posted || done || finishedAtB)return;
        try{
            int mask=HandsTrial.mask;
            if(mask!=remoteMask){remoteMask=mask;sequence+=mask;}
            float contact=HandsTrial.record("remote",remoteFrames++);
            if(!HandsTrial.sleeves)throw new AssertionError("remote sleeve mismatch");
            boolean atPalm=contact<.35f;
            if(atPalm && mask==1 && sequence.equals("1") && ++stowed==4)
                Ward.save(Minecraft.m_91087_(),"observer-stow");
            if(atPalm && mask==2 && ++lifted==4)
                Ward.save(Minecraft.m_91087_(),"observer-lift");
            var state=com.tacz.guns.api.entity.IGunOperator.fromLivingEntity(subject).getSynReloadState();
            if(sequence.length()>=4 && !state.getStateType().isReloading() && DrumTrial.rounds(subject.m_21205_())==3){
                ok(sequence.equals("1021") && stowed>=4 && lifted>=4,
                    "remote drum handoff "+sequence+" contacts="+stowed+"/"+lifted);
                finishedAtB=true;
            }
        }catch(Throwable ex){log("FAIL "+ex);ex.printStackTrace();done=true;}
    }
    private static void remoteReload(Minecraft mc)throws Exception{
        if(age>175)throw new AssertionError("remote observer "+name+" target="+(subject!=null)+" visible="+visiblePlayers+
                " measured="+measured+" sequence="+sequence+" contacts="+stowed+"/"+lifted);
        var local=mc.f_91074_;
        if(last==32){
            if(a){
                if(age>=33 && NanoFuse.launcher(local.m_21205_()) && DrumTrial.rounds(local.m_21205_())==0
                        && local.m_150109_().m_8020_(9).m_41613_()==3)mark("empty launcher ready");
            }else{
                if(subject==null){
                    for(var other:mc.f_91073_.m_45976_(net.minecraft.world.entity.player.Player.class,new AABB(-6,-2,-8,9,6,9))){
                        if(other==local || !NanoFuse.launcher(other.m_21205_()) || DrumTrial.rounds(other.m_21205_())!=0)continue;
                        subject=other;
                        mc.f_91066_.m_231837_().m_231514_(39);
                        HandsTrial.bind(other.m_21205_());
                        break;
                    }
                }
                // The idle empty launcher can use TaCZ's baked VBO, bypassing
                // individual nodes. Wait for the visible player, then measure
                // the live assembly as soon as the actual reload begins.
                if(age==24){
                    Ward.save(mc,"observer-ready");
                    log("observer ready target="+(subject!=null)+" visible="+visiblePlayers+" dynamic="+measured);
                }
                if(subject!=null && visiblePlayers>4 && age>=28)mark("other player's empty gun visible");
            }
            return;
        }
        if(a){
            if(age==9){
                com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator.fromLocalPlayer(local).reload();
                log("remote reload sent from A");
            }
            if(age>=79 && DrumTrial.rounds(local.m_21205_())==3 && local.m_150109_().m_8020_(9).m_41619_())
                mark("reload settled with three rounds");
        }else if(finishedAtB)mark("left hand observed at both stages");
    }
    static void step(Minecraft mc)throws Exception{
        if(Loopback.startup(mc))return;
        // This test mod only runs in the runner's nonce-bound throwaway profile.
        // Armory Protocol can ask which copy of that disposable lobby progress to use.
        if(flags.contains("ap") && mc.f_91080_!=null && mc.f_91080_.getClass().getName().startsWith("com.taczarmory.client.PortableProfileClient")){
            for(var el:mc.f_91080_.m_6702_())if(el instanceof net.minecraft.client.gui.components.Button button &&
                    button.m_6035_().getString().equals("继续本地档案")){
                log("QA local profile retained on reconnect");button.m_5691_();return;
            }
        }
        if(mc.f_91080_!=null && mc.f_91080_.getClass().getName().contains("DisconnectedScreen")){
            if(++waitReason<12)return;
            Ward.save(mc,"disconnected");
            Files.writeString(root.resolve("abort"),name+" disconnected");
        }
        if(Files.isRegularFile(root.resolve("abort"))){done=true;log("FAIL disconnected");return;}
        var file=root.resolve("phase");
        int phase=Files.isRegularFile(file)?Integer.parseInt(Files.readString(file)):0;
        if(phase!=last){last=phase;age=0;step=0;posted=false;log("VIEW "+name+" "+last);}
        if(phase==999){log("FAIL server error");done=true;return;}
        if(done || mc.f_91074_==null || mc.f_91073_==null || posted)return;
        if(++age>1900)throw new AssertionError("timeout phase "+phase);
        var player=mc.f_91074_;var l=mc.f_91073_;
        if(!identityChecked){
            ok(player.m_20148_().equals(mc.m_91094_().m_240411_()),"local test profile matches server player");
            identityChecked=true;
        }
        if(phase==32 || phase==33){remoteReload(mc);return;}
        if(phase==0 && !a && age>=30 && flags.contains("delay80"))TestDelay.start(mc.m_91403_().m_104910_());
        if(phase==0 || phase==4 && a || phase==5){
            if(mc.f_91080_==null && age>(phase==0||phase==4?60:8))mark("ready");return;
        }
        if(phase==1 || phase==2 || phase==7 && !a){refit(mc);return;}
        if(phase==26 || phase==27 || phase==28 && !a){convert(mc);return;}
        if(phase>=34 && phase<=36){
            if(age==1){bullet=null;tracked=false;drop=false;}
            if(bullet==null)for(var b:l.m_45976_(EntityKineticBullet.class,new AABB(-20,-6,-10,20,14,46))){
                if(APFuse.NANO.equals(b.getGunId())){bullet=b;arrived=age;break;}
            }
            if(bullet==null)return;
            var state=((APBounce.Carrier)bullet).rf2$bounceState();
            if(state!=null){
                tracked=true;
                if(((net.minecraft.world.phys.Vec3)field(state,"velocity")).f_82479_>0)drop=true;
            }
            if(bullet.m_213877_()){
                ok(tracked==(phase!=36) && drop==(phase==34),"client bank="+tracked+" reflected="+drop);
                mark("impact retired "+(age-arrived));
            }
            return;
        }
        if(phase==6 || phase==30 || phase==31){
            if(age==1)bullet=null;
            if(bullet==null){
                for(var b:l.m_45976_(EntityKineticBullet.class,new AABB(-20,-6,-10,20,14,46))){
                    if(APFuse.NANO.equals(b.getGunId()) && ((APBounce.Carrier)b).rf2$bouncing()){
                        bullet=b;var state=((APBounce.Carrier)b).rf2$bounceState();
                        int ttl=(int)field(state,"ticks");arrived=age;
                        ok(ttl>0 && ttl<=20 && (phase>=30 || a || ttl<20),"bounce ttl "+ttl+" id="+b.m_19879_()+" at="+age);
                        break;
                    }
                }
            }else if(bullet.m_213877_()){
                if(phase==30 || phase==31){
                    var held=mc.f_91074_.m_21205_();
                    var spec=(NanoGuide.Flight)field(rf("NanoSight"),"flight");
                    ok(NanoGuide.fitted(held)!=a && (a || spec!=null && Math.abs(spec.speed()-2.5)<1e-5 && spec.ticks()==38)
                            && (boolean)call(rf("NanoSight"),"enabled",held)!=a,"local guide after transfer "+name+" "+spec);
                    log("RETURN player "+name+" held="+held.m_41786_().getString()+" part="+NanoFuse.fitted(held));
                    ok(NanoFuse.launcher(held) && NanoFuse.fitted(held)!=a && (a?"B":"A").equals(held.m_41786_().getString()),
                            "transferred launcher matches player "+name);
                }
                mark("retired after client ticks "+(age-arrived));
            }
            return;
        }
        if(phase>=10 && phase<=23){
            var k=FieldKit.Kind.values()[(phase-10)%7];
            boolean held=phase<17;
            if(a && step==0){
                var slot=player.m_150109_().m_8020_(held?0:2);
                if(!slot.m_150930_(k.item()) || slot.m_41613_()!=2 || (!held&&!FieldKit.compatible(player)))return;
                if(age<4)return;
                net().sendToServer(new FieldKit.Cast(k,held));step=1;
            }
            for(var e:l.m_45976_(Entity.class,new AABB(-20,-10,-12,23,20,46))){
                if((e instanceof Grenade g && g.kind()==k) ||
                        (e instanceof Satchel s && k.pack() && s.contact()==(k==FieldKit.Kind.CONTACT)) ||
                        (e instanceof SpiderBomb b && k.spider() && b.versus()==(k==FieldKit.Kind.DUEL))){
                    mark("saw "+k.id+" held="+held+" id="+e.m_19879_());break;
                }
            }
        }
        if(phase==24 || phase==25)for(var s:l.m_45976_(Satchel.class,new AABB(-16,-12,-5,18,20,30))){
            if(!s.contact())continue;
            if(phase==24 && s.side()>=0){if(age==5)Ward.save(mc,"stuck");if(age>5)mark("anchored at "+s.m_20182_());}
            if(phase==25){
                if(s.side()<0)drop=true;
                if(drop && s.side()==1 && s.m_20186_()<-1.5){
                    Ward.save(mc,"reattached");mark("contact dropped to "+s.m_20182_());
                }
            }
        }
        if(phase==98){if(!a)TestDelay.finish();mark("complete");log("PASS");done=true;}
    }
}
