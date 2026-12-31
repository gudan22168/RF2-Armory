package localqa;

import static localqa.Range.*;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.entity.EntityKineticBullet;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import rf2.reticles.*;

/** Process barriers transfer step numbers only. All items and entities go through Forge. */
@Mod("localqa")
public final class Probe {
    static final List<String> flags=Arrays.asList(System.getProperty("rf2.lab","").split(","));
    static final Path root=Path.of("..");
    static final AABB AREA=new AABB(-24,-8,-20,24,16,48);
    static int tick,phase,when;
    static boolean sharedUpgrade;
    static boolean done;
    static void ok(boolean result,String message){if(!result)throw new AssertionError(message);log(message);}
    static void log(String s){System.out.println("RFTEST "+s);}
    static Class<?> rf(String name)throws Exception{return Class.forName("rf2.reticles."+name);}
    static Object call(Object obj,String name,Object... args)throws Exception{
        Class<?> c=obj instanceof Class<?> cl?cl:obj.getClass();
        for(Method method:c.getDeclaredMethods())if(method.getName().equals(name)&&method.getParameterCount()==args.length){
            method.setAccessible(true);
            try{return method.invoke(obj instanceof Class<?>?null:obj,args);}catch(IllegalArgumentException ex){}
        }
        throw new NoSuchMethodException(c+" "+name);
    }
    static Object field(Object obj,String name)throws Exception{
        Class<?> c=obj instanceof Class<?> cl?cl:obj.getClass();var f=c.getDeclaredField(name);f.setAccessible(true);return f.get(obj instanceof Class<?>?null:obj);
    }
    static Object invoke(Object obj,String name,Object...args)throws Exception{
        for(var method:obj.getClass().getMethods())if(method.getName().equals(name)&&method.getParameterCount()==args.length)
            try{return method.invoke(obj,args);}catch(IllegalArgumentException ex){}
        throw new IllegalArgumentException(name);
    }
    static void set(int n)throws Exception{
        phase=n;when=tick;
        Files.writeString(root.resolve("phase.tmp"),""+phase);
        // Windows can hold a viewer's read lock across the atomic rename. Keep
        // the last complete phase visible and retry only this transient sharing violation.
        for(int attempt=0;;attempt++)try{
            Files.move(root.resolve("phase.tmp"),root.resolve("phase"),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
            break;
        }catch(AccessDeniedException locked){
            if(attempt>=15)throw locked;
            Thread.sleep(2);
        }
        log("STEP "+phase+" tick "+tick);
    }
    static boolean ack(String player){return Files.isRegularFile(root.resolve(player+phase));}
    static boolean both(){return ack("A") && ack("B");}
    static ServerPlayer q;
    static Satchel pad;
    static EntityKineticBullet live;
    static Entity target;
    static float hp;
    static int first;
    public Probe(){
        var nonce=System.getProperty("rf2.qa.session","");
        if(!nonce.matches("[0-9a-f]{32}") || !Files.isRegularFile(Path.of(".rf2-"+nonce)))
            throw new IllegalStateException("Use dedicated.py only");
        MinecraftForge.EVENT_BUS.addListener(this::server);
        MinecraftForge.EVENT_BUS.addListener(ContactTrial::detonate);
        MinecraftForge.EVENT_BUS.addListener(FuseTrial::blast);
        if(transfers)MinecraftForge.EVENT_BUS.addListener(Probe::damage);
    }
    void server(TickEvent.LevelTickEvent e){
        if(done || e.phase!=TickEvent.Phase.END || !(e.level instanceof ServerLevel l) || l!=l.m_7654_().m_129783_())return;
        try{
            if(Files.isRegularFile(root.resolve("abort")))throw new AssertionError("client disconnected");
            if(++tick-when>(phase==0?3800:phase==4?3400:520))throw new AssertionError("waiting in phase "+phase);
            run(l);
        }catch(Throwable err){
            log("FAIL "+err);err.printStackTrace();done=true;
            try{set(999);}catch(Exception ignored){}
        }
    }
    private static final ItemStack[] twins=new ItemStack[2];
    private static void untouched(ServerPlayer p,ServerPlayer q,String when){
        ok(ItemStack.m_41728_(twins[0],p.m_150109_().m_8020_(21))
            && ItemStack.m_41728_(twins[1],q.m_150109_().m_8020_(21)),
            "same-name spares still original "+when);
    }
    static void stage(ServerPlayer a,String name){
        a.m_143403_(GameType.SURVIVAL);
        a.m_150109_().m_6211_();a.m_150109_().f_35977_=0;
        var gun=equip(a,"nano_gl",FireMode.AUTO);
        gun.m_41714_(net.minecraft.network.chat.Component.m_237113_(name));
        a.m_150109_().m_6836_(1,new ItemStack(FieldKit.FUSE.get()));
        if(transfers){
            if("A".equals(name))a.m_150109_().m_6836_(2,new ItemStack(FieldKit.GUIDE.get()));
            twins["A".equals(name)?0:1]=gun.m_41777_();
            a.m_150109_().m_6836_(21,gun.m_41777_());
        }
        a.f_36095_.m_38946_();
    }
    static int parts(ServerPlayer a){
        int n=0;
        for(int i=0;i<=40;i++){
            var s=a.m_150109_().m_8020_(i);
            if(s.m_150930_(FieldKit.FUSE.get()))n+=s.m_41613_();
            if(NanoFuse.fitted(s))n++;
        }
        return n;
    }
    private static final boolean transfers=flags.contains("transfers");
    private static Satchel reassigned;
    private static Arrow crossing;
    private static Object party;
    private static int nearHits,farHits,allyHits,playerHits;
    private static net.minecraft.world.entity.LivingEntity closeTarget,farTarget;
    private static void damage(net.minecraftforge.event.entity.living.LivingDamageEvent e){
        if(phase>=34 && phase<=36 && e.getEntity()==q && e.getAmount()>0)playerHits++;
        if((phase!=30 && phase!=31) || e.getAmount()<=0)return;
        if(e.getEntity()==closeTarget)nearHits++;
        if(e.getEntity()==farTarget)farHits++;
        if(e.getEntity()==p)allyHits++;
    }

    // Keep the original off-axis target and add an independent farther control.
    // The fixed return paths exercise a faster roll and a slower one near A.
    private static void returnShot(ServerLevel level,int age)throws Exception{
        boolean close=phase==31;
        if(age==16){
            ok(Combat.relation(q,p)==Combat.Relation.FRIEND && NanoFuse.fitted(q.m_21205_())
                    && q.m_21205_().m_41786_().getString().equals("A"),"B firing the transferred fitted launcher");
            nearHits=farHits=allyHits=first=0;
            closeTarget=husk(2.0,6.8);farTarget=husk(1.65,11.6);
            hp=p.m_21223_();
            live=ammo(q,new Vec3(.5,1.14,close?6.4:7.1),new Vec3(0,0,close?-.215:-.65));
        }
        if(age>=16 && first==0 && FuseTrial.bouncing(live)){
            first=(int)level.m_46467_();
            ok(age<=21 && live.m_20186_()>.45 && live.m_20189_()>5.35 && live.m_20189_()<6.4,
                    "projectile bounced on protected player above the ground "+live.m_20182_());
        }
        if(age>=16 && age<=51){
            if(Math.abs(p.m_20185_()-.5)>.035 || Math.abs(p.m_20189_()-5.5)>.035 || Math.abs(p.m_20186_())>.035
                    || p.m_21223_()!=hp)throw new AssertionError("ally moved or hurt "+p.m_20182_()+" hp="+p.m_21223_());
        }
        if(age==51){
            var pos=live.m_20182_();
            float lossNear=500-closeTarget.m_21223_(),lossFar=500-farTarget.m_21223_();
            log("RETURN phase="+phase+" delay="+(FuseTrial.blasts.getOrDefault(live,-1)-first)+" ack A/B="+ack("A")+"/"+ack("B")+
                    " hits near/far/ally="+nearHits+"/"+farHits+"/"+allyHits+" blast="+pos+
                    " damage="+lossNear+"/"+lossFar+" distanceToA="+pos.m_82554_(p.m_20182_()));
            ok(first>0 && live.m_213877_() && FuseTrial.blasts.getOrDefault(live,-1)-first==20
                    && FuseTrial.blasts.size()==(close?3:2) && both(),"B short return shot seen and retired on both clients");
            ok(nearHits==(close?1:0) && farHits==(close?0:1) && allyHits==0 && (close?lossNear>0 && lossFar==0:lossFar>0 && lossNear==0),
                    "hostile controls and unharmed ally "+nearHits+"/"+farHits+"/"+allyHits);
            closeTarget.m_146870_();farTarget.m_146870_();
            if(!close){set(31);return;}
            ok(pos.m_82554_(p.m_20182_())<3.25,"protected A inside blast radius without displacement");
            p.m_8999_(level,.5,0,.5,0,16);
            q.m_8999_(level,2.5,0,.5,0,0);
        }
        if(age==66){
            Bench.place(level,Bench.ORIGIN);Bench.open(level,Bench.ORIGIN,q);set(7);
        }
    }

    // Same vectors as the solo witness. Keep real players still until hit, then
    // let the native explosion apply knockback. Both clients must retire the shell.
    private static void playerImpact(ServerLevel l,int d)throws Exception{
        boolean shield=phase==34, direct=phase==36;
        if(d==1){
            p.m_8999_(l,5.7,0,direct?4.23:1.5,90,0);
            q.m_8999_(l,-3.1,0,4.23,-90,0);
            q.m_20256_(Vec3.f_82478_);
            q.m_21051_(net.minecraft.world.entity.ai.attributes.Attributes.f_22276_).m_22100_(100);
            q.m_21153_(100);q.f_19802_=0;
            var gun=equip(p,"nano_gl",FireMode.AUTO);
            call(NanoFuse.class,"install",gun,true);
            playerHits=first=0;
        }
        if(d==19){
            ok(Combat.relation(p,q)==(direct?Combat.Relation.OTHER:Combat.Relation.FRIEND),"live launch relation "+phase);
            live=direct?ammo(p,new Vec3(5.7,1.35,4.23),new Vec3(-1.28,.16,0)):
                    ammo(p,new Vec3(5.7,1.35,1.5),new Vec3(-1.05,.235,1.05));
        }
        if(d<19)return;
        if(FuseTrial.bouncing(live) && first==0){
            first=d;
            if(phase==35){
                if(party==null)l.m_6188_().m_6519_(q.m_6302_(),red);
                else invoke(party,"leave",q.m_20148_());
                ok(Combat.relation(p,q)==Combat.Relation.OTHER,"target left team after wall");
            }
        }
        if(d==30){
            if(shield)ok(!live.m_213877_() && live.m_20184_().f_82479_>0,"shield reversed banked shot");
            else ok(live.m_213877_() && q.m_21223_()<100 && playerHits==1,"enemy hit on contact "+phase);
        }
        if(d<57 || !both())return;
        int elapsed=FuseTrial.blasts.getOrDefault(live,-1)-(int)l.m_46467_()+d-19;
        ok(live.m_213877_() && first==(direct?0:25) && elapsed==(shield?26:direct?7:11)
            && playerHits==(shield?0:1) && (!shield || q.m_21223_()==100),
            "PLAYER impact="+phase+" flight="+elapsed+" hits="+playerHits+" retired A/B=true/true");
        set(direct?98:phase+1);
    }

    /** Ordinary arrows use the shooter's team on impact, even when the device
     * owner is offline. The original no-transfer scenario remains available. */
    private static void airborne(ServerLevel l,int d,ServerPlayer alpha)throws Exception{
        if(d==20){
            ok(alpha==null && !(boolean)call(reassigned,"triggers",q),"allied at arrow release");
            crossing=new Arrow(l,q);
            crossing.m_6034_(2.5,3.65,9.5);
            crossing.m_20256_(new Vec3(0,-1.36,0));
            ok(l.m_7967_(crossing),"live arrow released");
        }
        if(d==21){
            ok(!crossing.m_213877_() && crossing.m_20186_()>1 && crossing.m_20186_()<3,"arrow in flight during transfer");
            if(party==null)l.m_6188_().m_6519_(q.m_6302_(),red);
            else invoke(party,"leave",q.m_20148_());
        }
        if(d==25){
            ok(alpha==null && reassigned.m_213877_() && !ContactTrial.boom(reassigned),
                    "offline owner, changed side arrow destroyed exactly one panel");
            if(party==null)l.m_6188_().m_6546_(q.m_6302_(),red);
            set(4);
        }
    }
    private static void supply(ServerPlayer player,int n){
        var inv=player.m_150109_();
        inv.m_6836_(19,new ItemStack(FieldKit.CHARGE.get(),n));
        inv.m_6836_(20,new ItemStack(Bench.type("redstone"),n));
        inv.m_6836_(21,new ItemStack(Bench.type("stone_pressure_plate"),n));
        player.f_36095_.m_182423_();
    }
    private static void checkBatch(ServerPlayer player,int stock,int contact){
        int charges=0,panels=0,redstone=0,plates=0;
        var bag=player.m_150109_();
        for(int i=0;i<=40;i++){
            var item=bag.m_8020_(i);
            if(item.m_150930_(FieldKit.CHARGE.get()))charges+=item.m_41613_();
            if(item.m_150930_(FieldKit.SENSOR.get()))panels+=item.m_41613_();
            if(item.m_150930_(Bench.type("redstone")))redstone+=item.m_41613_();
            if(item.m_150930_(Bench.type("stone_pressure_plate")))plates+=item.m_41613_();
        }
        ok(charges==stock && redstone==stock && plates==stock && panels==contact,
                "invoice "+(player==p?"A":"B")+" timed="+charges+" contact="+panels+" redstone="+redstone+" plates="+plates);
    }
    static void run(ServerLevel l)throws Exception{
        var alpha=l.m_6907_().stream().filter(a->"RF2QA".equals(a.m_6302_())).findFirst().orElse(null);
        int d=tick-when;
        switch(phase){
            case 0->{
                if(l.m_6907_().size()<2 || !both())return;
                setup(l,alpha);red.m_83355_(true);
                q=l.m_6907_().stream().filter(a->a!=p).findFirst().orElseThrow();
                if(flags.contains("delay80"))TestDelay.start((net.minecraft.network.Connection)field(q.f_8906_,"f_9742_"));
                q.m_8999_(l,2.5,0,.5,0,0);
                if(flags.contains("ftb")){
                    var api=call(Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI"),"api");
                    party=invoke(invoke(api,"getManager"),"createParty",p,"Refit");
                    invoke(party,"invite",p,List.of(q.m_36316_()));invoke(party,"join",q);
                }else l.m_6188_().m_6546_(q.m_6302_(),red);
                ok(Combat.relation(p,q)==Combat.Relation.FRIEND,"friends via "+(flags.contains("ftb")?"FTB":"scoreboard"));
                stage(p,"A");stage(q,"B");
                Bench.raw(l,Bench.ORIGIN,net.minecraft.core.Direction.WEST);
                pad=ContactTrial.ground();
                if(transfers)reassigned=ContactTrial.place(p,true,new BlockPos(2,-1,9),net.minecraft.core.Direction.UP);
                set(1);
            }
            case 1->{
                if(d==15){
                    Bench.open(l,Bench.ORIGIN,q);
                    ok(!RefitCore.granted((com.tacz.guns.inventory.GunSmithTableMenu)q.f_36096_),"B first opened a locked bench");
                }
                if(!sharedUpgrade && Files.exists(root.resolve("B-locked"))){
                    var original=q.f_36096_;
                    var held=p.m_21205_();
                    p.m_150109_().m_6836_(0,new ItemStack(FieldKit.CORE.get(),2));
                    try{
                        var event=Bench.click(p,Bench.ORIGIN.m_121945_(net.minecraft.core.Direction.WEST));
                        ok(event.isCanceled() && p.m_21205_().m_41613_()==1 && original==q.f_36096_
                                && RefitCore.granted((com.tacz.guns.inventory.GunSmithTableMenu)original),
                                "A paid one core while B kept the same open menu");
                    }finally{p.m_150109_().m_6836_(0,held);}
                    Bench.open(l,Bench.ORIGIN,p);
                    sharedUpgrade=true;
                }
                if(!both()){
                    if(d%80==0)log("WAIT fit A="+NanoFuse.fitted(p.m_21205_())+" B="+NanoFuse.fitted(q.m_21205_())+" menu="+p.f_36096_+" "+q.f_36096_);
                    return;
                }
                if(transfers)ok(NanoGuide.fitted(p.m_21205_()) && !NanoGuide.fitted(q.m_21205_())
                    && p.m_150109_().m_8020_(2).m_41619_(),"server recorded module on A only, one consumed");
                if(transfers)untouched(p,q,"after duplicate requests");
                ok(NanoFuse.fitted(p.m_21205_()) && NanoFuse.fitted(q.m_21205_()) && parts(p)==1 && parts(q)==1,"shared table both fitted once");
                set(2);
            }
            case 2->{
                if(!both() || alpha!=null)return;
                ok(!NanoFuse.fitted(q.m_21205_()) && parts(q)==1,"B return once despite replay");
                q.m_8999_(l,.5,0,5.5,180,0);hp=q.m_21223_();
                set(3);
            }
            case 3->{
                if(d==6){
                    ok(alpha==null && !pad.m_213877_() && !(boolean)call(pad,"triggers",q),"offline ally stood on panel");
                    ok(!pad.m_6469_(q.m_269291_().m_269075_(q),1),"offline ally melee blocked");
                    q.m_8999_(l,1.75,0,5.5,180,0);
                    var arrow=new Arrow(l,q);arrow.m_6034_(.5,1.5,5.5);arrow.m_20256_(new Vec3(0,-2.1,0));l.m_7967_(arrow);
                }
                if(d==12){
                    ok(!pad.m_213877_(),"offline ally arrow blocked");
                    // Keep B's own launcher. Only the panel hit check needs the temporary sidearm.
                    var original=q.m_21205_();
                    if(transfers)ok(NanoFuse.launcher(original) && !NanoFuse.fitted(original)
                            && "B".equals(original.m_41786_().getString()),"B has the original launcher before sidearm test");
                    equip(q,"pistol",FireMode.SEMI);
                    var round=ammo(q,new Vec3(.5,1.5,5.5),new Vec3(0,-2,0));round.m_8119_();
                    ok(!pad.m_213877_() && round.m_213877_(),"offline ally shot collides without damage");
                    if(transfers){
                        q.m_8061_(net.minecraft.world.entity.EquipmentSlot.MAINHAND,original);
                        q.f_36095_.m_182423_();
                    }
                    target=husk(.5,5.5);
                }
                if(d==19){
                    ok(ContactTrial.boom(pad) && q.m_21223_()==hp && Math.abs(q.m_20185_()-1.75)<.05,"offline blast hurt neither ally health nor position");
                    target.m_146870_();if(!transfers)set(4);
                }
                if(transfers)airborne(l,d,alpha);
            }
            case 4->{
                if(alpha==null || !ack("A"))return;
                p=alpha;
                if(transfers){
                    if(party!=null){
                        invoke(party,"invite",p,List.of(q.m_36316_()));
                        invoke(party,"join",q);
                    }
                    ok(Combat.relation(p,q)==Combat.Relation.FRIEND,"alliance restored after login");
                }
                if(transfers)untouched(p,q,"after reconnect");
                if(transfers)ok(NanoGuide.fitted(p.m_21205_()) && !NanoGuide.fitted(q.m_21205_()),"module saved across reconnect");
                ok(parts(p)==1 && "A".equals(p.m_21205_().m_41786_().getString()),"A disconnect/rejoin exactly one part, fitted="+NanoFuse.fitted(p.m_21205_()));
                log("REJOIN spectator="+p.m_5833_()+" current="+p.m_20182_());
                if(p.m_5833_())p.m_143403_(GameType.SURVIVAL);
                if(!NanoFuse.fitted(p.m_21205_())){
                    var table=(com.tacz.guns.block.entity.GunSmithTableBlockEntity)l.m_7702_(Bench.ORIGIN);
                    log("RELOGIN original position "+p.m_20182_()+" canPlay "+p.m_6084_()+" spectator "+p.m_5833_()+
                            " table "+(table!=null?table.getId():null)+" position "+(table!=null?table.m_58899_():null));
                    p.m_143403_(GameType.SURVIVAL);p.m_8999_(w,.5,0,.5,0,16);
                    Bench.open(l,Bench.ORIGIN,p);
                    Object session=((Map<?,?>)field(Refit.class,"sessions")).get(p);
                    log("REOPEN valid="+(session!=null && (boolean)call(session,"valid",p,p.f_36096_.f_38840_))+
                            " carried "+p.f_36096_.m_142621_()+" level "+(p.m_9236_()==w)+" table removed "+table.m_58901_());
                    Bench.buy("FIT",0,1);p.m_6915_();
                }
                p.m_8999_(w,.5,0,.5,0,16);
                q.m_8999_(w,224.5,0,.5,0,0);
                set(5);
            }
            case 5->{
                if(d<35 || !both())return;
                l.m_7471_(Bench.ORIGIN,false);
                set(6);
            }
            case 6->{
                if(d==8){
                    live=ammo(p,new Vec3(.5,1.05,2.2),new Vec3(0,-.96,1.17));
                    var a=p.m_21205_();
                    p.m_8061_(net.minecraft.world.entity.EquipmentSlot.MAINHAND,q.m_21205_());
                    q.m_8061_(net.minecraft.world.entity.EquipmentSlot.MAINHAND,a);
                    if(transfers){
                        ok(NanoGuide.fitted(q.m_21205_()) && !NanoGuide.fitted(p.m_21205_()),"module followed the physical swap");
                        ok(NanoFuse.launcher(p.m_21205_()) && "B".equals(p.m_21205_().m_41786_().getString())
                                && "A".equals(q.m_21205_().m_41786_().getString()),"two named launchers exchanged on server");
                        p.f_36095_.m_182423_();q.f_36095_.m_182423_();
                    }
                    ok(NanoFuse.fitted(q.m_21205_()) && !NanoFuse.fitted(p.m_21205_()),"in-flight swap + fitted gun to B");
                }
                if(d==13)q.m_8999_(w,2.5,0,.5,0,0);
                if(live!=null && first==0 && FuseTrial.bouncing(live))first=(int)l.m_46467_();
                if(d==45){
                    ok(live.m_213877_() && first>0 && FuseTrial.blasts.getOrDefault(live,-1)-first==20,"single post-swap 20-tick burst");
                    ok(both(),"two clients tracked and retired bounce, including late B");
                    if(transfers){
                        first=0;
                        p.m_8999_(l,.5,0,5.5,0,0);q.m_8999_(l,.5,0,17.5,180,0);
                        set(30);return;
                    }
                    Bench.place(l,Bench.ORIGIN);Bench.open(l,Bench.ORIGIN,q);
                    set(7);
                }
            }
            case 30,31->returnShot(l,d);
            case 7->{
                if(!ack("B"))return;
                ok(!NanoFuse.fitted(q.m_21205_()) && parts(q)==2 && parts(p)==0,"both parts now belong to remover B");
                l.m_7471_(Bench.ORIGIN,false);
                p.m_8999_(l,.5,0,.5,0,23);q.m_8999_(l,3.5,0,.5,0,15);
                set(8);
            }
            case 8->{
                if(d<18)return;
                if(!transfers){nextCast(10);return;}
                Bench.place(l,Bench.ORIGIN);
                supply(p,2);supply(q,4);set(26);
            }
            case 26->{
                if(d==16){Bench.open(l,Bench.ORIGIN,p);Bench.open(l,Bench.ORIGIN,q);}
                if(!both())return;
                checkBatch(p,2,0);checkBatch(q,4,0);
                set(27);
            }
            case 27->{
                if(!both())return;
                checkBatch(p,0,2);checkBatch(q,2,2);
                set(28);
            }
            case 28->{
                if(!ack("B"))return;
                checkBatch(p,0,2);checkBatch(q,0,4);
                ok(parts(p)==0 && parts(q)==2,"batch replay did not change parts");
                set(29);
            }
            case 29->{
                if(d==15)l.m_7471_(Bench.ORIGIN,false);
                if(d==33)nextCast(10);
            }
            case 10,11,12,13,14,15,16,17,18,19,20,21,22,23->{
                var kind=FieldKit.Kind.values()[(phase-10)%7];
                if(!both())return;
                ok(Bench.number(kind.item())==1,"cast "+kind.id+(phase>16?" mounted":" hand")+" spent one");
                if(kind.pack()){
                    pad=l.m_45976_(Satchel.class,AREA).stream().filter(s->!s.m_213877_()).findFirst().orElseThrow();
                    if(pad.side()<0)return;
                    ok(pad.contact()==(kind==FieldKit.Kind.CONTACT),"server variant settled side "+pad.side());
                }
                if(phase==23){set(24);return;}
                clearThrows();set(phase+30);
            }
            case 40,41,42,43,44,45,46,47,48,49,50,51,52->{
                if(d>=18 && !p.m_36335_().m_41519_(FieldKit.CHARGE.get()))nextCast(phase-29);
            }
            case 24->{
                if(!both())return;
                var block=(BlockPos)field(pad,"support");
                ContactTrial.air(block);ContactTrial.air(block.m_7495_());ContactTrial.air(block.m_7495_().m_7495_());
                set(25);
            }
            case 25->{
                if(!both() || pad.side()<0)return;
                ok(pad.contact() && pad.side()==1 && !pad.m_213877_(),"both views dropped + reattached");
                clearThrows();
                if(!transfers){set(98);return;}
                Bench.clear();
                p.m_8999_(l,.5,0,.5,0,0);
                if(flags.contains("ftb")){
                    // Second view from behind the supporting shoulder. In the
                    // latency case B keeps another Nano GL in the foreground.
                    q.m_150109_().m_6211_();
                    q.f_36095_.m_182423_();
                    q.m_8999_(l,2.87,0,-.66,56,14);
                }else q.m_8999_(l,2.87,0,1.93,110,9);
                var empty=equip(p,"nano_gl",FireMode.SEMI);
                com.tacz.guns.api.item.IGun.getIGunOrNull(empty).setCurrentAmmoCount(empty,0);
                p.m_150109_().m_6836_(9,com.tacz.guns.api.item.builder.AmmoItemBuilder.create()
                        .setId(new net.minecraft.resources.ResourceLocation("tacz:40mm")).setCount(3).build());
                p.f_36095_.m_182423_();
                set(32);
            }
            case 32->{if(both())set(33);}
            case 33->{
                if(!both())return;
                var held=p.m_21205_();
                ok(com.tacz.guns.api.item.IGun.getIGunOrNull(held).getCurrentAmmoCount(held)==3 &&
                        p.m_150109_().m_8020_(9).m_41619_(),"remote reload three applied once");
                for(int x=-5;x<=5;x++)for(int y=0;y<4;y++)ContactTrial.stone(new BlockPos(x,y,7));
                set(34);
            }
            case 34,35,36->playerImpact(l,d);
            case 98->{
                if(!both())return;
                ok(ContactTrial.exploded.size()==1 && FuseTrial.blasts.size()==(transfers?6:1),"no duplicates or chain detonations");
                TestDelay.finish();
                log("PASS");done=true;
            }
            default->throw new AssertionError("phase "+phase);
        }
    }
    static void clearThrows(){
        for(var e:w.m_45976_(Entity.class,AREA))if(e instanceof Satchel || e instanceof SpiderBomb || e instanceof Grenade)e.m_146870_();
    }
    static void nextCast(int next)throws Exception{
        var k=FieldKit.Kind.values()[(next-10)%7];
        Bench.clear();
        boolean quick=next>=17;
        if(quick)equip(p,"pistol",FireMode.SEMI);
        p.m_150109_().m_6836_(quick?2:0,new ItemStack(k.item(),2));
        p.f_36095_.m_38946_();set(next);
    }
}
