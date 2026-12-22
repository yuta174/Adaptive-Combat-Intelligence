package dev.tensura.aci;

import io.github.manasmods.manascore.race.api.ManasRace;
import io.github.manasmods.manascore.race.api.ManasRaceInstance;
import io.github.manasmods.tensura.race.TensuraRace;
import net.minecraft.world.entity.LivingEntity;
import java.util.Map;

/** All 69 classes were inspected in pinned Ascension 3.0.1. The native setter invokes onRaceSet on evolutions too.
 * Seven root classes call applyStartingEp(rootName), which can reset existing EP even on a descendant. */
final class AscensionNpcLifecycle {
    private static final String P="com.simplygray.tensuraaddon.race.";
    private static final Map<String,String> SETTERS=Map.of(
        P+"angel.AngelRace","angel",P+"bloodfiend.FledglingBloodfiendRace","fledgling_bloodfiend",
        P+"djinn.WhisperDjinnRace","whisper_djinn",P+"frog.FrogRace","frog",P+"gazer.GazerRace","gazer",
        P+"undead.ZombieRace","zombie",P+"wukong.MonkeyRace","monkey");
    static boolean safeTarget(TensuraRace to){
        try{
            Class<?> cfg=Class.forName("com.simplygray.tensuraaddon.AddonRaceConfig",false,to.getClass().getClassLoader());
            if(!Boolean.TRUE.equals(cfg.getMethod("isEnabled",ManasRace.class).invoke(null,to)))return false;
            var declaring=to.getClass().getMethod("onRaceSet",ManasRaceInstance.class,LivingEntity.class).getDeclaringClass().getName();
            if(!declaring.startsWith(P))return true;
            String root=SETTERS.get(declaring);
            if(root==null)return false;
            Object entry=cfg.getMethod("get",String.class).invoke(null,root);
            if(entry==null)return true;
            double lo=value(entry,"startingEpMin"),hi=value(entry,"startingEpMax");
            return Double.isFinite(lo)&&Double.isFinite(hi)&&(hi<=0||hi<lo);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
    private static double value(Object e,String accessor)throws ReflectiveOperationException{
        Object field=e.getClass().getMethod(accessor).invoke(e);
        return ((Number)field.getClass().getMethod("get").invoke(field)).doubleValue();
    }
    private AscensionNpcLifecycle(){}
}
