package localqa;

import static localqa.Probe.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

/** Change only the test client's in-memory language, using the actual resource manager. */
final class Languages {
    static final List<String> locales=List.of("en_us","de_de","es_es","fr_fr","ja_jp","ko_kr","pt_br","ru_ru","zh_tw","zh_cn");
    static final Map<String,Language> texts=new HashMap<>();
    static String series="";
    static int index,age;
    static boolean ready(Minecraft mc,String topic)throws Exception{
        if(!flags.contains("locales"))return true;
        if(!topic.equals(series)){series=topic;index=0;age=0;}
        if(index>=locales.size())return true;
        String iso=locales.get(index);
        if(age++==0){
            var language=texts.computeIfAbsent(iso,key->ClientLanguage.m_264420_(mc.m_91098_(),
                key.equals("en_us")?List.of("en_us"):List.of("en_us",key),false));
            Language.m_128114_(language);
            call(I18n.class,"m_118941_",language);
            var title=Component.m_237115_("itemGroup.rf2_reticles.armory").getString();
            if(title.startsWith("itemGroup."))throw new AssertionError("Missing tab name "+iso);
            log("LOCAL "+topic+" "+iso+" UI="+mc.f_91080_.f_96543_+"x"+mc.f_91080_.f_96544_+" "+title);
        }
        if(age==6){Ward.save(mc,topic+"-"+iso);index++;age=0;}
        return false;
    }
}
