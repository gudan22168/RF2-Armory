package rf2.reticles;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** Server-owned world settings, including the integrated server in single-player. */
public final class CombatConfig {
    private static final ForgeConfigSpec SPEC;
    static final ForgeConfigSpec.BooleanValue DIRECT, BLAST, EFFECTS, SPIDERS, FTB, ARENAS, TACTICS, MONSTERS_ONLY;
    static final ForgeConfigSpec.IntValue GRENADES, DRONES, RAIL_LOCK, RAIL_GAP;
    static final ForgeConfigSpec.DoubleValue RAIL_ERROR, IMPACT, BREACH;
    static final ForgeConfigSpec.IntValue RAIL_CUTS;
    static final ForgeConfigSpec.BooleanValue BREAK_BLOCKS, ALL_PACKS;
    static {
        var b=new ForgeConfigSpec.Builder();
        b.comment("RF2 only. Keep projectile contact, penetration and fuses. Vanilla/server PvP rules still apply.").push("friendlyProtection");
        DIRECT=b.comment("Block direct hits and their impulse.").define("gunHits",true);
        BLAST=b.comment("Block blast damage and its impulse, including charges and thrown grenades.").define("explosions",true);
        EFFECTS=b.comment("Block new ignition, shock, disorientation, stagger and debuffs.").define("effects",true);
        SPIDERS=b.comment("Protect allies from spider targeting and splash, and their devices from friendly fire.").define("spiders",true);
        b.pop().push("satchel");
        MONSTERS_ONLY=b.comment("Only hostile mobs trigger contact satchels. Players and match bots can still hit them.")
                .define("monstersOnly",false);
        b.pop().push("teams");
        FTB=b.comment("Use FTB Teams membership outside a shared match when installed.").define("ftbTeams",true);
        ARENAS=b.comment("Use live teams in TACZ CS Bot or Armory Protocol matches. Install just one.").define("matchTeams",true);
        b.pop().push("bots");
        TACTICS=b.comment("Tactical modes and finite ordnance for participating bots holding RF2 weapons.").define("tactics",true);
        GRENADES=b.defineInRange("grenadesPerLife",2,0,8);
        DRONES=b.defineInRange("spidersPerLife",1,0,4);
        RAIL_LOCK=b.comment("Visible target time before an AI rail shot, in ticks.").defineInRange("railAimTicks",18,5,120);
        RAIL_GAP=b.comment("Minimum ticks between AI rail shots.").defineInRange("railCooldownTicks",70,20,300);
        RAIL_ERROR=b.comment("Extra angular spread for bot railguns in degrees. No change to player shots.").defineInRange("railSpreadDegrees",1.65,0.25,10.0);
        b.pop().comment("Optional Forge BLOCK-HOLES port only. The projectile making the final hit selects the policy.").push("ballistics");
        BREAK_BLOCKS=b.comment("Allow the port to remove whole blocks and drop items on ordinary impacts.").define("allowWholeBlockBreak",false);
        ALL_PACKS=b.comment("Apply the policy to all TaCZ gun packs. No effect on their weapon damage or friendly fire.").define("allGunPacks",false);
        IMPACT=b.comment("RF2 kinetic rounds only. Extra drilling power and chip width. 0 = original port, 1 = RF2 profiles.")
                .defineInRange("impactBoost",1.0,0.0,2.0);
        BREACH=b.comment("RF2 launchers and satchel. Scale recoverable craters only. 0 = disabled.")
                .defineInRange("blastCutScale",1.0,0.0,1.5);
        RAIL_CUTS=b.comment("How many solid blocks can keep a narrow recoverable rail trace. 0 = none. Beam reach is unchanged.")
                .defineInRange("railTraceBlocks",2,0,4);
        b.pop();
        SPEC=b.build();
    }
    static void register(FMLJavaModLoadingContext context){
        context.registerConfig(ModConfig.Type.SERVER,SPEC,"rf2-combat.toml");
    }
    private CombatConfig(){}
}
