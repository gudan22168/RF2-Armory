package rf2.reticles;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.tacz.guns.resource.manager.GunDataManager;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Sparse, server-owned overrides. Load one validated snapshot for both
 * TaCZ's data cache and the smithing recipes. No edits to the exported pack. */
@Mod.EventBusSubscriber(modid=FieldKit.MOD)
public final class ArmoryRules {
    private static final Logger LOG=LoggerFactory.getLogger("RF2/Armory");
    private static final String NAME="rf2-armory.json";
    private static final int MAX_BYTES=131072;
    private static final String EMPTY="""
            {
              "version": 1,
              "guns": {},
              "recipes": {},
              "field": {}
            }
            """;
    private static final JsonObject SCHEMA=schema();
    private static final JsonObject PARAMETERS=SCHEMA.getAsJsonObject("parameters");
    private static final JsonObject GUNS=SCHEMA.getAsJsonObject("guns");
    private static final JsonObject RECIPES=SCHEMA.getAsJsonObject("recipes");
    private static final JsonObject FIELD=SCHEMA.getAsJsonObject("field");
    private static final Map<String,String> PARTNERS=Map.of("nicw","nicw_gl","nicw_gl","nicw",
            "shotgun","shotgun_fire","shotgun_fire","shotgun");
    private record Snapshot(JsonObject guns,JsonObject recipes,Map<String,Map<String,Double>> field){}
    private static final Snapshot BASE=parse(new JsonObject());
    private static volatile Snapshot current=BASE;
    private ArmoryRules(){}
    private static JsonObject schema(){
        try(var in=ArmoryRules.class.getResourceAsStream("/rf2-tuning.json")){
            if(in==null)throw new IOException("Missing RF2 tuning schema");
            return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
        }catch(IOException ex){throw new ExceptionInInitializerError(ex);}
    }

    @SubscribeEvent public static void clear(ServerStoppedEvent event){current=BASE;}
    @SubscribeEvent public static void resources(AddReloadListenerEvent event){
        Path path=FMLPaths.CONFIGDIR.get().resolve(NAME);
        try{
            if(!Files.exists(path)){
                Files.writeString(path,EMPTY,StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
            }
            require(Files.isRegularFile(path) && Files.size(path)<=MAX_BYTES,"file must be at most 128 KiB");
            JsonObject root=read(Files.readString(path,StandardCharsets.UTF_8));
            Snapshot next=parse(root);
            current=next;
            LOG.info("Loaded {} with {} weapon, {} recipe and {} gameplay groups",NAME,
                next.guns.size(),next.recipes.size(),object(root,"field").size());
        }catch(IOException | RuntimeException ex){
            // An invalid document must not apply half a loadout or destroy a hand edit.
            LOG.warn("Rejected {}. Keeping the last valid settings (defaults on first load). {}",path,ex.getMessage());
        }
    }
    private static void require(boolean valid,String context){
        if(!valid)throw new IllegalArgumentException(context);
    }
    // This small format contains objects and numbers only. Reject duplicate
    // fields, implicit conversions, non-finite numbers and unknown properties.
    private static JsonObject read(String body)throws IOException{
        try(var reader=new JsonReader(new StringReader(body))){
            reader.setLenient(false);
            JsonObject result=readObject(reader,0);
            require(reader.peek()==JsonToken.END_DOCUMENT,"extra content");
            return result;
        }
    }
    private static JsonObject readObject(JsonReader r,int depth)throws IOException{
        require(depth<=3 && r.peek()==JsonToken.BEGIN_OBJECT,"expected object at "+r.getPath());
        r.beginObject();
        var obj=new JsonObject();
        while(r.hasNext()){
            String key=r.nextName();
            require(key.matches("[a-z0-9_.:/-]{1,192}") && !obj.has(key),"invalid or duplicate key at "+r.getPath());
            if(r.peek()==JsonToken.BEGIN_OBJECT)obj.add(key,readObject(r,depth+1));
            else{
                require(r.peek()==JsonToken.NUMBER,"expected number at "+r.getPath());
                String n=r.nextString();
                require(n.length()<=32,"number too long at "+r.getPath());
                var value=new BigDecimal(n);
                require(Math.abs((long)value.scale())<64 && Double.isFinite(value.doubleValue()),"number out of range at "+r.getPath());
                obj.addProperty(key,value);
            }
        }
        r.endObject();
        return obj;
    }
    private static JsonObject object(JsonObject root,String key){
        if(!root.has(key))return new JsonObject();
        require(root.get(key).isJsonObject(),key+" requires an object");
        return root.getAsJsonObject(key);
    }
    private static double number(JsonElement e,String key,double min,double max,boolean integer){
        require(e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber(),"expected number for "+key);
        var n=e.getAsBigDecimal();
        require(n.compareTo(BigDecimal.valueOf(min))>=0 && n.compareTo(BigDecimal.valueOf(max))<=0
            && (!integer || n.stripTrailingZeros().scale()<=0),key+" expected "+(integer?"integer ":"")+min+".."+max);
        return n.doubleValue();
    }
    private static double checked(JsonElement e,String key,JsonObject spec){
        return number(e,key,spec.get("min").getAsDouble(),spec.get("max").getAsDouble(),spec.get("integer").getAsBoolean());
    }
    private static Snapshot parse(JsonObject root){
        for(String key:root.keySet())require(Set.of("version","guns","recipes","field").contains(key),"unknown section "+key);
        if(root.has("version"))number(root.get("version"),"version",1,1,true);
        var guns=object(root,"guns");
        for(String id:guns.keySet()){
            require(GUNS.has(id),"unknown gun "+id);
            var gun=object(guns,id);
            for(String key:gun.keySet()){
                String name="guns."+id+"."+key;
                require(GUNS.getAsJsonObject(id).has(key),"unsupported setting "+name);
                checked(gun.get(key),name,PARAMETERS.getAsJsonObject(key));
            }
        }
        var recipes=object(root,"recipes");
        for(String id:recipes.keySet()){
            require(RECIPES.has(id),"unknown recipe "+id);
            var recipe=object(recipes,id);
            for(String key:recipe.keySet())require(key.equals("count") || key.equals("materials"),"unknown recipe field "+id+"."+key);
            if(recipe.has("count")){
                int max=RECIPES.get(id).getAsInt();
                require(max>1,id+" has a fixed output of one");
                number(recipe.get("count"),id+".count",1,max,true);
            }
            if(recipe.has("materials")){
                var materials=object(recipe,"materials");
                require(materials.size()>=1 && materials.size()<=6,id+" requires 1..6 materials");
                for(String name:materials.keySet()){
                    require(name.indexOf(':')>0 && !name.equals("minecraft:air") &&
                        ForgeRegistries.ITEMS.containsKey(new ResourceLocation(name)),id+" unknown material "+name);
                    if(id.equals("refit/satchel_contact"))require(!name.equals("rf2_reticles:satchel")
                            && !name.equals("rf2_reticles:satchel_contact"),"the base charge and output are fixed");
                    number(materials.get(name),id+"."+name,1,64,true);
                }
            }
        }
        var custom=object(root,"field");
        var field=new HashMap<String,Map<String,Double>>();
        for(String id:custom.keySet())require(FIELD.has(id),"unknown gameplay group "+id);
        for(String id:FIELD.keySet()){
            var spec=FIELD.getAsJsonObject(id);
            var values=object(custom,id);
            var resolved=new HashMap<String,Double>();
            for(String key:values.keySet())require(spec.has(key),"unknown field."+id+"."+key);
            for(String key:spec.keySet()){
                var rule=spec.getAsJsonObject(key);
                resolved.put(key,values.has(key)?checked(values.get(key),"field."+id+"."+key,rule):rule.get("base").getAsDouble());
            }
            field.put(id,Map.copyOf(resolved));
        }
        return new Snapshot(guns,recipes,Map.copyOf(field));
    }
    // The irreplaceable original satchel is charged separately, even with custom materials.
    static JsonObject conversion(){
        var entry=object(current.recipes,"refit/satchel_contact");
        return entry.has("materials")?entry.getAsJsonObject("materials"):SCHEMA.getAsJsonObject("conversion");
    }
    static double value(String id,String key){return current.field.get(id).get(key);}
    static int ticks(String id,String key){return current.field.get(id).get(key).intValue();}
    public static int railLead(){return ticks("railgun","lead_ticks");}

    private static void tuneGun(JsonObject gun,JsonObject changes){
        for(String key:changes.keySet()){
            String path=PARAMETERS.getAsJsonObject(key).get("path").getAsString();
            int split=path.lastIndexOf('.');
            var parent=gun;
            if(split>=0)for(String part:path.substring(0,split).split("\\."))parent=parent.getAsJsonObject(part);
            String prop=path.substring(split+1);
            var next=changes.get(key);
            if(key.equals("damage") && parent.has("extra_damage")){
                var extra=parent.getAsJsonObject("extra_damage");
                if(extra.has("damage_adjust")){
                    // TaCZ consults these per-range values as well as bullet.damage.
                    var base=parent.get("damage").getAsBigDecimal();
                    require(base.signum()>0,"cannot scale a zero damage curve");
                    for(var element:extra.getAsJsonArray("damage_adjust")){
                        var range=element.getAsJsonObject();
                        var d=range.get("damage").getAsBigDecimal().multiply(next.getAsBigDecimal());
                        range.addProperty("damage",d.divide(base,6,RoundingMode.HALF_UP).stripTrailingZeros());
                    }
                }
            }
            parent.add(prop,next);
        }
    }
    public static Map<ResourceLocation,JsonElement> guns(Object manager,Map<ResourceLocation,JsonElement> raw){
        if(!(manager instanceof GunDataManager))return raw;
        var overrides=current.guns;
        var result=new LinkedHashMap<>(raw);
        for(String id:overrides.keySet()){
            var key=new ResourceLocation("rf2",id);
            if(!raw.containsKey(key))continue;
            try{
                var gun=raw.get(key).getAsJsonObject().deepCopy();
                tuneGun(gun,overrides.getAsJsonObject(id));
                result.put(key,gun);
            }catch(RuntimeException ex){
                LOG.warn("Skipped incompatible RF2 gun {} in {}. {}",key,NAME,ex.getMessage());
            }
        }
        // The held Lua VM still refers to the outgoing profile until the next
        // tick. Supply the incoming magazine size after both profiles resolve.
        for(var pair:PARTNERS.entrySet()){
            var key=new ResourceLocation("rf2",pair.getKey());
            var to=new ResourceLocation("rf2",pair.getValue());
            if(!result.containsKey(key) || !result.containsKey(to))continue;
            try{
                var target=result.get(to).getAsJsonObject();
                int amount=target.get("ammo_amount").getAsInt();
                if(amount==GUNS.getAsJsonObject(pair.getValue()).get("ammo_amount").getAsInt()
                    && !overrides.has(pair.getValue()))continue;
                var src=result.get(key).getAsJsonObject().deepCopy();
                var params=object(src,"script_param");
                params.addProperty("rf2_other_mag",amount);
                src.add("script_param",params);
                result.put(key,src);
            }catch(RuntimeException ex){LOG.warn("Could not link RF2 magazines for {}. {}",key,ex.getMessage());}
        }
        return result;
    }

    public static JsonObject recipe(ResourceLocation id,JsonObject input){
        if(!"rf2".equals(id.m_135827_()))return input;
        var recipes=current.recipes;
        String path=id.m_135815_();
        if(!recipes.has(path))return input;
        try{
            var result=input.deepCopy();
            var changes=recipes.getAsJsonObject(path);
            if(changes.has("materials")){
                var items=new JsonArray();
                var materials=changes.getAsJsonObject("materials");
                for(String key:materials.keySet()){
                    var material=new JsonObject();
                    var item=new JsonObject();
                    item.addProperty("item",key);
                    material.add("item",item);
                    material.addProperty("count",materials.get(key).getAsInt());
                    items.add(material);
                }
                result.add("materials",items);
            }
            if(changes.has("count")){
                var output=result.getAsJsonObject("result");
                if(output.has("item"))output=output.getAsJsonObject("item");
                output.addProperty("count",changes.get("count").getAsInt());
            }
            return result;
        }catch(RuntimeException ex){
            LOG.warn("Skipped incompatible RF2 recipe {} in {}. {}",id,NAME,ex.getMessage());
            return input;
        }
    }
}
