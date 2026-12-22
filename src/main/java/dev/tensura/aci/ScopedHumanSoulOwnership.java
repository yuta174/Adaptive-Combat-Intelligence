package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import java.lang.reflect.Method;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** Shared native HumanSoul admission; never calls the provider's revoke side effect speculatively. */
final class ScopedHumanSoulOwnership {
    static final String PROVIDER="46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0";
    private static final String PKG="com.github.hvnbael.trnightmare.ability.skill.";
    private static final ResourceLocation PLANT=ResourceLocation.parse("trnightmare:plant");
    private static final ResourceLocation ASRIEL=ResourceLocation.parse("trnightmare:asriel_dreemurr");
    private static final class Native {
        static final Method HAS_PLANT=load();
        private static Method load(){
            try{
                if(!NightmareDiscovery.hasDigest("trnightmare",PROVIDER))return null;
                return Class.forName(PKG+"intrinsic.humansoul.HumanSoulHelper",false,ScopedHumanSoulOwnership.class.getClassLoader())
                    .getMethod("hasPlant",LivingEntity.class);
            }catch(ReflectiveOperationException|java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError unavailable){return null;}
        }
    }
    static boolean genuine(Mob a,ManasSkillInstance i,ResourceLocation soul){
        if(a==null||i==null||!soul.equals(i.getSkillId())||!learned(i)||Native.HAS_PLANT==null)return false;
        var book=SkillAPI.getSkillsFrom(a);
        if(book==null||book.getSkill(soul).orElse(null)!=i)return false;
        var plant=book.getSkill(PLANT).orElse(null);var asriel=book.getSkill(ASRIEL).orElse(null);
        if(!(learned(plant)&&plant.getSkill().getClass().getName().equals(PKG+"unique.PlantSkill"))
            &&!(learned(asriel)&&asriel.getSkill().getClass().getName().equals(PKG+"ultimate.AsrielDreemurrSkill")))return false;
        try{return Boolean.TRUE.equals(Native.HAS_PLANT.invoke(null,a));}
        catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
    }
    private static boolean learned(ManasSkillInstance i){
        return i!=null&&i.getSkill()!=null&&Double.isFinite(i.getMastery())&&i.getMastery()>=0
            &&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove();
    }
    private ScopedHumanSoulOwnership(){}
}
