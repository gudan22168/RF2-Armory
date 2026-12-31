package rf2.reticles;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Two distinct optional mods. Use their live match objects, never infer a match from a skin or a tag. */
final class Arena {
    record Seat(String session,String team,boolean frozen,boolean shielded) {
        boolean safe(){return frozen || shielded;}
        String key(){return session+"/"+team;}
    }
    private static final Logger LOG=LoggerFactory.getLogger("RF2/Arena");
    private static final Arena API=bind();
    private static boolean warned;
    private static void warn(Throwable ex){
        if(!warned)LOG.warn("Cannot resolve active CS match. Disabling tactical actions until the API is available.",ex);
        warned=true;
    }
    private static Arena bind(){
        var mods=ModList.get();
        boolean original=mods.isLoaded("taczcsbot"),protocol=mods.isLoaded("tacz_armory");
        if(!original && !protocol)return null;
        if(original && protocol){LOG.warn("Both CS implementations loaded. Choose one. Integration disabled.");return null;}
        try{
            Arena adapter=new Arena(protocol);
            LOG.info("Connected to {}",protocol?"TACZ CS: Armory Protocol":"TACZ CS Bot");
            return adapter;
        }catch(ReflectiveOperationException | LinkageError ex){warn(ex);return null;}
    }
    static boolean bot(Entity e){return API!=null && API.botType.isInstance(e);}
    static boolean actor(Entity e){return e instanceof Player || bot(e);}
    static Seat seat(Entity e){return CombatConfig.ARENAS.get()?participantSeat(e):null;}
    static Seat participantSeat(Entity e){
        if(API==null || !actor(e) || !(e.m_9236_() instanceof ServerLevel level))return null;
        try{return API.resolve(level,(LivingEntity)e);}
        catch(ReflectiveOperationException | RuntimeException | LinkageError ex){
            warn(ex);
            return new Seat("unavailable","unknown",true,true);
        }
    }
    static boolean ended(ServerLevel level,Seat seat){
        if(API==null || seat==null)return true;
        try{
            Object data=API.data(level);
            if(seat.session.startsWith("infection/")){
                String phase=((Enum<?>)API.zPhase.get(API.zRules.get(API.zombie.get(data)))).name();
                return phase.equals("BETWEEN") || phase.equals("OFF");
            }
            if(seat.session.startsWith("demolition/")){
                String phase=((Enum<?>)API.demPhase.get(API.demolition.get(data))).name();
                return phase.equals("SETTLING") || phase.equals("FINISHED") || phase.equals("OFF");
            }
            return seat.session.equals("unavailable");
        }catch(ReflectiveOperationException | RuntimeException | LinkageError ex){warn(ex);return true;}
    }
    static boolean protectedMap(ServerLevel level){
        if(API==null)return warned;
        try{return (boolean)API.protects.invoke(null,level);}
        catch(ReflectiveOperationException | RuntimeException | LinkageError ex){warn(ex);return true;}
    }

    private final Class<?> botType;
    private final Method get,protects,sessionToken,sessionLevel,paused,manuallyPaused,team,identity,
            arenaLevel,epoch,standings,participant,grace,pending,guardian,demEnabled,demMember,demActive,
            ffaMember,ffaLive,ffaLocked,ffaGrace,zEnabled,zMember,zActive,infected;
    private final Field match,enabled,entryId,entryActive,respawns,demolition,round,demPhase,ffa,ffaEnabled,
            zombie,zSession,zRules,zPhase,zRound,zGrace,population,practice;
    private final Field br,brEnabled;
    private final Method brMember,brParticipant,brLive,brDowned,brTeam,brLocked;
    private long rosterTime=Long.MIN_VALUE;
    private Object rosterMatch;
    private int rosterEpoch;
    private boolean rosterTeams;
    private MinecraftServer currentServer;
    private Object currentData;
    private int dataTick;
    private final Map<UUID,Object> roster=new HashMap<>();

    private Arena(boolean protocol) throws ReflectiveOperationException {
        String root=protocol?"com.taczarmory.":"com.taczcsbot.";
        Class<?> data=Class.forName(root+"server.BotWorldData");
        botType=Class.forName(root+"entity.BotEntity");
        guardian=botType.getMethod("isGuardian");
        get=data.getMethod("get",ServerLevel.class);
        protects=Class.forName(root+"server.MatchBlockProtection").getMethod("protects",ServerLevel.class);
        sessionToken=data.getMethod("sessionToken");
        sessionLevel=data.getMethod("sessionLevel",MinecraftServer.class);
        paused=data.getMethod("paused");
        manuallyPaused=data.getMethod("manuallyPaused");
        match=data.getField("match");
        var m=match.getType();
        enabled=m.getField("enabled");
        team=m.getMethod("team",Entity.class);
        identity=m.getMethod("identity",LivingEntity.class);
        arenaLevel=m.getMethod("arenaLevel",MinecraftServer.class);
        epoch=m.getMethod("statsEpoch");
        standings=m.getMethod("standings");
        participant=protocol?m.getMethod("participant",LivingEntity.class):null;
        Class<?> entry=Class.forName(m.getName()+"$Entry");
        entryId=entry.getField("id");
        entryActive=entry.getField("active");
        grace=Class.forName(root+"server.TeamSpawnProtection").getMethod("protectedNow",LivingEntity.class);
        respawns=data.getField("teamRespawns");
        pending=respawns.getType().getMethod("pending",UUID.class);
        population=data.getField("population");
        practice=protocol?null:population.getType().getField("freeRunning");
        demolition=data.getField("demolition");
        var d=demolition.getType();
        demEnabled=d.getMethod("enabled");
        demMember=d.getMethod("member",LivingEntity.class);
        demActive=d.getMethod("active",LivingEntity.class);
        round=d.getField("round");
        demPhase=d.getField("phase");
        ffa=data.getField("ffa");
        var f=ffa.getType();
        ffaEnabled=f.getField("enabled");
        ffaMember=f.getMethod("participant",Entity.class);
        ffaLive=f.getMethod("live",LivingEntity.class);
        ffaLocked=f.getMethod("locked",data);
        ffaGrace=protocol?grace:f.getMethod("protectedNow",LivingEntity.class);
        zombie=data.getField("zombie");
        var z=zombie.getType();
        zEnabled=z.getMethod("enabled");
        zMember=z.getMethod("member",Entity.class);
        zActive=z.getMethod("active",Entity.class);
        infected=z.getMethod("zombie",Entity.class);
        zSession=z.getField("session");
        zRules=z.getField("rules");
        zPhase=zRules.getType().getField("phase");
        zRound=zRules.getType().getField("round");
        zGrace=zMember.getReturnType().getField("protectionTicks");
        if(protocol){
            br=data.getField("br");
            var battle=br.getType();
            brEnabled=battle.getField("enabled");
            brMember=battle.getMethod("member",Entity.class);
            brTeam=brMember.getReturnType().getMethod("team");
            brParticipant=battle.getMethod("participant",Entity.class);
            brLive=battle.getMethod("live",Entity.class);
            brDowned=battle.getMethod("downed",Entity.class);
            brLocked=battle.getMethod("locked");
        }else{
            br=brEnabled=null;
            brMember=brTeam=brParticipant=brLive=brDowned=brLocked=null;
        }
    }
    // standings() sorts the entire scoreboard. Read it at most once per game tick.
    // Entries stay live, and the team itself is always read directly at impact.
    private boolean enrolled(Object m,UUID id,long time,int revision,boolean teams) throws ReflectiveOperationException {
        if(rosterTime!=time || rosterMatch!=m || rosterEpoch!=revision || rosterTeams!=teams){
            roster.clear();
            for(Object e:(List<?>)standings.invoke(m))roster.put((UUID)entryId.get(e),e);
            rosterTime=time;rosterMatch=m;rosterEpoch=revision;rosterTeams=teams;
        }
        Object row=roster.get(id);
        return row!=null && entryActive.getBoolean(row);
    }
    static void clear(){
        if(API!=null){
            API.roster.clear();API.rosterMatch=null;API.currentServer=null;API.currentData=null;
        }
    }
    // Both adapters store a single mutable match object in the overworld. Only the container
    // lookup is cached. Team, infection, immunity and pause state remain live on every hit.
    private Object data(ServerLevel level) throws ReflectiveOperationException {
        var server=level.m_7654_();
        int tick=server.m_129921_();
        if(currentServer!=server || dataTick!=tick || currentData==null){
            currentData=get.invoke(null,level);
            currentServer=server;dataTick=tick;
        }
        return currentData;
    }
    private Seat resolve(ServerLevel level,LivingEntity e) throws ReflectiveOperationException {
        if(bot(e) && (boolean)guardian.invoke(e))return null;
        Object data=data(level);
        Object z=zombie.get(data),f=ffa.get(data),d=demolition.get(data),m=match.get(data);
        if(br!=null && brEnabled.getBoolean(br.get(data))){
            Object battle=br.get(data);
            if(!(boolean)brParticipant.invoke(battle,e))return null;
            Object member=brMember.invoke(battle,e);
            if(member==null)return null;
            return new Seat("br/"+sessionToken.invoke(data),String.valueOf(brTeam.invoke(member)),
                    (boolean)brLocked.invoke(battle) || (boolean)manuallyPaused.invoke(data)
                    || !(boolean)brLive.invoke(battle,e)
                    || (boolean)brDowned.invoke(battle,e),false);
        }
        if((boolean)zEnabled.invoke(z)){
            Object member=zMember.invoke(z,e);
            if(member==null)return null;
            Object rules=zRules.get(z);
            return new Seat("infection/"+zSession.get(z)+"/"+zRound.getInt(rules),
                    (boolean)infected.invoke(z,e)?"infected":"human",
                    !((Enum<?>)zPhase.get(rules)).name().equals("LIVE") || !(boolean)zActive.invoke(z,e)
                    || (boolean)manuallyPaused.invoke(data),zGrace.getInt(member)>0);
        }
        if(ffaEnabled.getBoolean(f)){
            if(!(boolean)ffaMember.invoke(f,e))return null;
            return new Seat("ffa/"+sessionToken.invoke(data),identity.invoke(null,e).toString(),
                    !(boolean)ffaLive.invoke(f,e) || (boolean)ffaLocked.invoke(f,data),(boolean)ffaGrace.invoke(f,e));
        }
        boolean bomb=(boolean)demEnabled.invoke(d),tdm=enabled.getBoolean(m);
        if(!bomb && !tdm && (practice==null || !practice.getBoolean(population.get(data))))return null;
        String side=((Enum<?>)team.invoke(null,e)).name();
        if(side.equals("NEUTRAL"))return null;
        if(bomb){
            if(!(boolean)demMember.invoke(d,e))return null;
            return new Seat("demolition/"+sessionToken.invoke(data)+"/"+round.getInt(d),side,
                    !(boolean)demActive.invoke(d,e) || (boolean)manuallyPaused.invoke(data),false);
        }
        if((tdm?arenaLevel.invoke(m,level.m_7654_()):sessionLevel.invoke(data,level.m_7654_()))!=level)return null;
        UUID id=(UUID)identity.invoke(null,e);
        int revision=(int)epoch.invoke(m);
        boolean waiting=(boolean)pending.invoke(respawns.get(data),id);
        if(!waiting && !(participant!=null?(boolean)participant.invoke(m,e)
                :enrolled(m,id,level.m_46467_(),revision,tdm)))return null;
        return new Seat((tdm?"teams/":"practice/")+sessionToken.invoke(data)+"/"+revision,side,
                waiting || (boolean)paused.invoke(data),(boolean)grace.invoke(null,e));
    }
}
